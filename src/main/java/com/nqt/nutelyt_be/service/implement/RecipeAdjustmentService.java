package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IRecipeAdjustment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.*;

@Service @RequiredArgsConstructor
public class RecipeAdjustmentService implements IRecipeAdjustment {
    private static final BigDecimal MAX_QUANTITY = new BigDecimal("1000000");
    private final AnalysisPersistenceService analyses;
    private final MealDataService data;
    private final AiOrchestrator ai;
    private final AdjustmentPersistenceService persistence;

    @Override
    public RecipeAdjustmentResponse adjust(UUID userId, UUID analysisId) {
        var before = analyses.get(userId, analysisId);
        if (before.eatingContext() == EatingContext.EATING_OUT || before.recipe().getId() == null)
            throw new GlobalException(ErrorCode.CONFLICT, "recipe adjustment is only available when cooking at home");
        var original = data.prepare(userId, new FoodAnalysisRequest(before.conversationId(), before.eatingContext(),
                before.recipe().getId(), null, before.servingAmount()));
        var adjustable = original.ingredients().stream().filter(this::isAdjustable).toList();
        if (adjustable.isEmpty())
            return new RecipeAdjustmentResponse(null, before, null,
                    new AiResult(AiStatus.UNAVAILABLE, null, List.of(), null, "GEMINI", null,
                            AiOrchestrator.PROMPT_VERSION, java.time.Instant.now()));
        var context = original.aiContext();
        context.put("adjustmentBasis", Map.of(
                "source", "HEALTH_PROFILE_AND_NUTRIENT_RULES",
                "objective", "REDUCE_PROFILE_CONFLICTS_AND_NUTRIENT_RULE_VIOLATIONS"
        ));
        // These scoped ingredient IDs are necessary to validate structured edits, never account identifiers.
        context.put("adjustableIngredients", adjustable.stream().map(i -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("ingredientId", i.getId());
            item.put("name", i.getFood().getName());
            item.put("quantity", i.getQuantity());
            item.put("unit", i.getUnit().getSymbol());
            item.put("maximumQuantity", i.getQuantity().multiply(BigDecimal.TEN).min(MAX_QUANTITY));
            return item;
        }).toList());
        var generated = ai.generate(userId, "ADJUST_RECIPE", context);
        if (generated.result().status() == AiStatus.UNAVAILABLE)
            return new RecipeAdjustmentResponse(null, before, null, generated.result());
        Recipe candidate;
        try {
            candidate = buildCandidate(original, generated.changes());
        } catch (IllegalArgumentException invalid) {
            var unavailable = new AiResult(AiStatus.UNAVAILABLE, null, List.of(), null, generated.result().provider(),
                    generated.result().model(), generated.result().promptVersion(), generated.result().generatedAt());
            return new RecipeAdjustmentResponse(null, before, null, unavailable);
        }
        var prepared = data.prepareRecipe(userId, candidate, before.eatingContext(), before.servingAmount());
        if (isLessSuitable(original.assessment(), prepared.assessment())) {
            var unavailable = new AiResult(AiStatus.UNAVAILABLE, null, List.of(), null, generated.result().provider(),
                    generated.result().model(), generated.result().promptVersion(), generated.result().generatedAt());
            return new RecipeAdjustmentResponse(null, before, null, unavailable);
        }
        return persistence.save(userId, before, prepared, generated.result());
    }

    @Override public RecipeAdjustmentResponse get(UUID userId, UUID adjustmentId) { return persistence.get(userId, adjustmentId); }

    Recipe buildCandidate(MealDataService.Prepared original, List<AiDraft.IngredientChange> changes) {
        if (changes == null || changes.isEmpty() || changes.size() > 100)
            throw new IllegalArgumentException("invalid changes");
        Map<UUID, BigDecimal> amounts = new HashMap<>();
        Set<UUID> known = original.ingredients().stream().filter(this::isAdjustable)
                .map(RecipeIngredient::getId).collect(java.util.stream.Collectors.toSet());
        for (var change : changes) {
            if (change == null || change.ingredientId() == null || change.quantity() == null)
                throw new IllegalArgumentException("invalid ingredient change");
            UUID id = UUID.fromString(change.ingredientId());
            if (!known.contains(id) || change.quantity().signum() < 0 || change.quantity().scale() > 4
                    || change.quantity().compareTo(MAX_QUANTITY) > 0
                    || amounts.putIfAbsent(id, change.quantity()) != null)
                throw new IllegalArgumentException("invalid ingredient change");
        }
        Recipe candidate = Recipe.builder().food(original.recipe().getFood()).name(original.recipe().getName())
                .description("Phiên bản điều chỉnh lượng nguyên liệu; dùng lượng trong danh sách nguyên liệu khi thực hiện các bước.")
                .servings(original.recipe().getServings()).sourceType(RecipeSourceType.AI).build();
        boolean changed = false;
        for (var ingredient : original.ingredients()) {
            BigDecimal amount = amounts.getOrDefault(ingredient.getId(), ingredient.getQuantity());
            if (amounts.containsKey(ingredient.getId())) {
                if (amount.compareTo(ingredient.getQuantity().multiply(BigDecimal.TEN)) > 0)
                    throw new IllegalArgumentException("excessive change");
                changed |= amount.compareTo(ingredient.getQuantity()) != 0;
            }
            String raw = ingredient.getRawText();
            if (amounts.containsKey(ingredient.getId()) && ingredient.getFood() != null)
                raw = amount.toPlainString() + " " + ingredient.getUnit().getSymbol() + " " + ingredient.getFood().getName();
            candidate.getIngredients().add(RecipeIngredient.builder().recipe(candidate).food(ingredient.getFood())
                    .rawText(raw).quantity(amount).unit(ingredient.getUnit()).role(ingredient.getRole()).note(ingredient.getNote())
                    .optional(ingredient.getOptional()).displayOrder(ingredient.getDisplayOrder()).build());
        }
        if (!changed || candidate.getIngredients().stream().noneMatch(i -> i.getQuantity() != null && i.getQuantity().signum() > 0))
            throw new IllegalArgumentException("empty or unchanged recipe");
        for (var step : original.detail().getSteps())
            candidate.getSteps().add(RecipeStep.builder().recipe(candidate).stepNumber(step.getStepNumber()).instruction(step.getInstruction()).build());
        return candidate;
    }

    private boolean isAdjustable(RecipeIngredient ingredient) {
        return ingredient.getId() != null && ingredient.getFood() != null
                && Boolean.TRUE.equals(ingredient.getFood().getIsActive())
                && ingredient.getQuantity() != null && ingredient.getQuantity().signum() > 0
                && ingredient.getUnit() != null && Boolean.TRUE.equals(ingredient.getUnit().getIsActive());
    }

    private boolean isLessSuitable(AssessmentResponse before, AssessmentResponse after) {
        if (after == null || after.hardConflict()) return true;
        if (before.safetyComplete() && !after.safetyComplete()) return true;
        if (before.score() != null && after.score() != null && after.score() < before.score()) return true;
        return totalPenalty(after) > totalPenalty(before);
    }

    private int totalPenalty(AssessmentResponse assessment) {
        return assessment.observations().stream()
                .mapToInt(observation -> Math.max(0, -observation.scoreDelta()))
                .sum();
    }
}
