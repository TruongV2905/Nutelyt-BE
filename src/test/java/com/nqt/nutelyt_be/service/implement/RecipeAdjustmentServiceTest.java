package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.model.response.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RecipeAdjustmentServiceTest {
    private final AnalysisPersistenceService analyses = mock(AnalysisPersistenceService.class);
    private final MealDataService data = mock(MealDataService.class);
    private final AiOrchestrator ai = mock(AiOrchestrator.class);
    private final AdjustmentPersistenceService persistence = mock(AdjustmentPersistenceService.class);
    private final RecipeAdjustmentService service = new RecipeAdjustmentService(analyses, data, ai, persistence);
    private final UUID userId = UUID.randomUUID();
    private Recipe recipe;
    private RecipeIngredient ingredient;
    private MealDataService.Prepared original;
    private FoodAnalysisResponse before;

    @BeforeEach void setup() {
        var food = Food.builder().id(UUID.randomUUID()).name("Đậu").type(FoodType.INGREDIENT).build();
        var unit = Unit.builder().id(UUID.randomUUID()).code("GRAM").symbol("g").build();
        recipe = Recipe.builder().id(UUID.randomUUID()).food(food).name("Đậu hấp").servings(2)
                .sourceType(RecipeSourceType.DATASET).build();
        ingredient = RecipeIngredient.builder().id(UUID.randomUUID()).recipe(recipe).food(food)
                .rawText("100 g đậu").quantity(new BigDecimal("100")).unit(unit)
                .role(IngredientRole.MAIN).displayOrder(1).build();
        recipe.getIngredients().add(ingredient);
        var detail = RecipeDetailResponse.builder().id(recipe.getId()).name(recipe.getName())
                .ingredients(List.of()).steps(List.of(RecipeStepResponse.builder()
                        .stepNumber(1).instruction("Hấp nguyên liệu.").build())).build();
        var user = new UserNutritionContext(null, null, Set.of(), Set.of(), Set.of(), Set.of(), false);
        original = new MealDataService.Prepared(recipe, recipe.getIngredients(), detail, user, Map.of(),
                new AssessmentResponse(null, SuitabilityLevel.UNKNOWN, false, false, List.of()),
                null, List.of("ADJUST_RECIPE"));
        before = new FoodAnalysisResponse(UUID.randomUUID(), null, EatingContext.HOME_CUSTOM,
                BigDecimal.ONE, detail, Map.of(), original.assessment(), null, available(), List.of(), Instant.now());
        when(analyses.get(userId, before.id())).thenReturn(before);
        when(data.prepare(eq(userId), any())).thenReturn(original);
    }

    @Test void sendsOnlyEditableFactsAndRecalculatesBeforePersisting() {
        RecipeIngredient unresolved = RecipeIngredient.builder().id(UUID.randomUUID()).recipe(recipe)
                .rawText("Gia vị chưa xác định").quantity(BigDecimal.ONE).unit(ingredient.getUnit()).build();
        recipe.getIngredients().add(unresolved);
        when(ai.generate(eq(userId), eq("ADJUST_RECIPE"), any())).thenReturn(
                new AiOrchestrator.Generation(available(), List.of(change(ingredient.getId(), "50"))));
        when(data.prepareRecipe(eq(userId), any(), eq(EatingContext.HOME_CUSTOM), eq(BigDecimal.ONE)))
                .thenReturn(original);
        var expected = new RecipeAdjustmentResponse(UUID.randomUUID(), before, before, available());
        when(persistence.save(eq(userId), eq(before), eq(original), any())).thenReturn(expected);

        assertSame(expected, service.adjust(userId, before.id()));

        var context = ArgumentCaptor.forClass(Object.class);
        verify(ai).generate(eq(userId), eq("ADJUST_RECIPE"), context.capture());
        var generatedContext = (Map<?, ?>) context.getValue();
        var allowed = (List<?>) generatedContext.get("adjustableIngredients");
        assertEquals(1, allowed.size());
        assertEquals(ingredient.getId(), ((Map<?, ?>) allowed.getFirst()).get("ingredientId"));
        assertEquals(new BigDecimal("1000"), ((Map<?, ?>) allowed.getFirst()).get("maximumQuantity"));
        assertEquals("HEALTH_PROFILE_AND_NUTRIENT_RULES",
                ((Map<?, ?>) generatedContext.get("adjustmentBasis")).get("source"));
        assertFalse(generatedContext.containsKey("instruction"));
        assertSame(original.assessment(), generatedContext.get("assessment"));
        var candidate = ArgumentCaptor.forClass(Recipe.class);
        verify(data).prepareRecipe(eq(userId), candidate.capture(), eq(EatingContext.HOME_CUSTOM), eq(BigDecimal.ONE));
        assertEquals(new BigDecimal("50"), candidate.getValue().getIngredients().getFirst().getQuantity());
        assertEquals(unresolved.getRawText(), candidate.getValue().getIngredients().get(1).getRawText());
        var order = inOrder(ai, data, persistence);
        order.verify(ai).generate(eq(userId), eq("ADJUST_RECIPE"), any());
        order.verify(data).prepareRecipe(eq(userId), any(), eq(EatingContext.HOME_CUSTOM), eq(BigDecimal.ONE));
        order.verify(persistence).save(eq(userId), eq(before), eq(original), any());
    }

    @Test void noEditableIngredientsSkipsProviderAndPersistence() {
        ingredient.getUnit().setIsActive(false);

        var result = service.adjust(userId, before.id());

        assertSame(before, result.before());
        assertNull(result.after());
        assertEquals(AiStatus.UNAVAILABLE, result.ai().status());
        verifyNoInteractions(ai, persistence);
    }

    @Test void clonesRecipeIngredientsAndStepsWithoutMutatingTheSource() {
        Recipe candidate = service.buildCandidate(original, List.of(change(ingredient.getId(), "50")));

        assertNull(candidate.getId());
        assertEquals(RecipeSourceType.AI, candidate.getSourceType());
        assertSame(recipe.getFood(), candidate.getFood());
        assertNull(candidate.getOwner());
        assertEquals(new BigDecimal("100"), ingredient.getQuantity());
        var clone = candidate.getIngredients().getFirst();
        assertNull(clone.getId());
        assertSame(candidate, clone.getRecipe());
        assertSame(ingredient.getFood(), clone.getFood());
        assertSame(ingredient.getUnit(), clone.getUnit());
        assertEquals("50 g Đậu", clone.getRawText());
        assertEquals("100 g đậu", ingredient.getRawText());
        assertEquals("Hấp nguyên liệu.", candidate.getSteps().getFirst().getInstruction());
        assertSame(candidate, candidate.getSteps().getFirst().getRecipe());
    }

    @Test void rejectsInvalidUnknownDuplicateEmptyAndExcessiveChanges() {
        List<List<AiDraft.IngredientChange>> invalid = Arrays.asList(null, List.of(),
                Arrays.asList((AiDraft.IngredientChange) null),
                List.of(new AiDraft.IngredientChange(null, BigDecimal.ONE)),
                List.of(new AiDraft.IngredientChange(ingredient.getId().toString(), null)),
                List.of(new AiDraft.IngredientChange("invalid", BigDecimal.ONE)),
                List.of(change(UUID.randomUUID(), "50")),
                List.of(change(ingredient.getId(), "50"), change(ingredient.getId(), "25")),
                List.of(change(ingredient.getId(), "-1")), List.of(change(ingredient.getId(), "0.00001")),
                List.of(change(ingredient.getId(), "1000001")), List.of(change(ingredient.getId(), "1001")),
                List.of(change(ingredient.getId(), "100")), List.of(change(ingredient.getId(), "0")));
        for (var proposal : invalid)
            assertThrows(IllegalArgumentException.class, () -> service.buildCandidate(original, proposal));
        assertEquals(new BigDecimal("100"), ingredient.getQuantity());
    }

    @Test void unknownProposalReturnsFallbackWithoutSaving() {
        when(ai.generate(eq(userId), eq("ADJUST_RECIPE"), any())).thenReturn(
                new AiOrchestrator.Generation(available(), List.of(change(UUID.randomUUID(), "50"))));

        var result = service.adjust(userId, before.id());

        assertNull(result.id());
        assertNull(result.after());
        assertEquals(AiStatus.UNAVAILABLE, result.ai().status());
        verifyNoInteractions(persistence);
        verify(data, never()).prepareRecipe(any(), any(), any(), any());
    }

    @Test void rejectsAProposalThatMakesTheRecipeLessSuitableForTheHealthProfile() {
        when(ai.generate(eq(userId), eq("ADJUST_RECIPE"), any())).thenReturn(
                new AiOrchestrator.Generation(available(), List.of(change(ingredient.getId(), "50"))));
        var worseAssessment = new AssessmentResponse(60, SuitabilityLevel.CONSIDER, false, true,
                List.of(new AssessmentResponse.Observation("ENERGY_LIMIT", "CAUTION", "Too high",
                        new BigDecimal("200"), new BigDecimal("100"), "kcal", -40)));
        var worse = new MealDataService.Prepared(recipe, recipe.getIngredients(), original.detail(), original.user(),
                original.nutrients(), worseAssessment, original.portion(), original.actions());
        when(data.prepareRecipe(eq(userId), any(), eq(EatingContext.HOME_CUSTOM), eq(BigDecimal.ONE)))
                .thenReturn(worse);

        var result = service.adjust(userId, before.id());

        assertNull(result.id());
        assertNull(result.after());
        assertEquals(AiStatus.UNAVAILABLE, result.ai().status());
        verifyNoInteractions(persistence);
    }

    @Test void cannotChangeUnresolvedFoodOrInactiveUnitEvenWithAKnownIngredientId() {
        ingredient.setFood(null);
        assertThrows(IllegalArgumentException.class,
                () -> service.buildCandidate(original, List.of(change(ingredient.getId(), "50"))));
        ingredient.setFood(recipe.getFood());
        ingredient.getUnit().setIsActive(false);
        assertThrows(IllegalArgumentException.class,
                () -> service.buildCandidate(original, List.of(change(ingredient.getId(), "50"))));
    }

    private AiDraft.IngredientChange change(UUID id, String amount) {
        return new AiDraft.IngredientChange(id.toString(), new BigDecimal(amount));
    }

    private AiResult available() {
        return new AiResult(AiStatus.AVAILABLE, "Có thể cân nhắc giảm lượng nguyên liệu.", List.of(), "",
                "GEMINI", "test-model", AiOrchestrator.PROMPT_VERSION, Instant.now());
    }
}
