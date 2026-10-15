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
import java.math.RoundingMode;
import java.util.*;

@Service @RequiredArgsConstructor
public class RecipeAdjustmentService implements IRecipeAdjustment {
    private static final BigDecimal MAX_QUANTITY = new BigDecimal("1000000");
    private static final BigDecimal UPPER_LIMIT_MARGIN = new BigDecimal("0.98");
    private static final int MAX_RULE_REFINEMENTS = 4;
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
                "objective", "ELIMINATE_PROFILE_CONFLICTS_AND_NUTRIENT_RULE_VIOLATIONS",
                "acceptanceCriteria", List.of("SAFETY_COMPLETE", "ALL_APPLICABLE_RULES_KNOWN",
                        "NO_HARD_CONFLICT", "NO_NEGATIVE_OBSERVATIONS")
        ));
        context.put("healthRuleViolations", original.assessment().observations().stream()
                .filter(observation -> observation.scoreDelta() < 0).toList());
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
        prepared = refineUpperLimitViolations(userId, original, prepared,
                before.eatingContext(), before.servingAmount());
        if (!isCompliantWithProfile(prepared.assessment())) {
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

    private MealDataService.Prepared refineUpperLimitViolations(UUID userId, MealDataService.Prepared original,
            MealDataService.Prepared proposed, EatingContext context, BigDecimal servings) {
        var current = proposed;
        for (int attempt = 0; attempt < MAX_RULE_REFINEMENTS && !isCompliantWithProfile(current.assessment()); attempt++) {
            Optional<BigDecimal> scale = upperLimitScale(current.assessment());
            if (scale.isEmpty()) break;
            try {
                Recipe refined = scaleAdjustableIngredients(original, current.recipe(), scale.get());
                current = data.prepareRecipe(userId, refined, context, servings);
            } catch (IllegalArgumentException invalid) {
                break;
            }
        }
        return current;
    }

    private Optional<BigDecimal> upperLimitScale(AssessmentResponse assessment) {
        if (assessment == null || assessment.observations() == null) return Optional.empty();
        List<AssessmentResponse.Observation> violations = assessment.observations().stream()
                .filter(observation -> observation.scoreDelta() < 0).toList();
        if (violations.isEmpty()) return Optional.empty();

        BigDecimal scale = BigDecimal.ONE;
        for (var violation : violations) {
            if (violation.actual() == null || violation.referenceValue() == null
                    || violation.actual().signum() <= 0 || violation.referenceValue().signum() <= 0
                    || violation.actual().compareTo(violation.referenceValue()) <= 0) {
                return Optional.empty();
            }
            BigDecimal required = violation.referenceValue()
                    .divide(violation.actual(), 8, RoundingMode.DOWN)
                    .multiply(UPPER_LIMIT_MARGIN);
            scale = scale.min(required);
        }
        return scale.signum() > 0 && scale.compareTo(BigDecimal.ONE) < 0
                ? Optional.of(scale) : Optional.empty();
    }

    private Recipe scaleAdjustableIngredients(MealDataService.Prepared original, Recipe current, BigDecimal scale) {
        if (current.getIngredients().size() != original.ingredients().size())
            throw new IllegalArgumentException("ingredient order changed");
        List<AiDraft.IngredientChange> changes = new ArrayList<>();
        for (int index = 0; index < original.ingredients().size(); index++) {
            RecipeIngredient source = original.ingredients().get(index);
            if (!isAdjustable(source)) continue;
            BigDecimal currentQuantity = current.getIngredients().get(index).getQuantity();
            if (currentQuantity == null || currentQuantity.signum() < 0)
                throw new IllegalArgumentException("invalid current quantity");
            BigDecimal quantity = currentQuantity.multiply(scale).setScale(4, RoundingMode.DOWN);
            changes.add(new AiDraft.IngredientChange(source.getId().toString(), quantity));
        }
        return buildCandidate(original, changes);
    }

    private boolean isCompliantWithProfile(AssessmentResponse assessment) {
        return assessment != null
                && !assessment.hardConflict()
                && assessment.safetyComplete()
                && assessment.score() != null
                && assessment.observations().stream().noneMatch(observation ->
                        observation.scoreDelta() < 0 || "HIGH".equalsIgnoreCase(observation.severity()));
    }
}
