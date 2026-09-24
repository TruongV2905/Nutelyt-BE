package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.DataConfidence;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.FoodNutrient;
import com.nqt.nutelyt_be.entity.Nutrient;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.mapper.NutritionMapper;
import com.nqt.nutelyt_be.repository.FoodNutrientRepository;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NutritionServiceTest {
    private final FoodNutrientRepository repository = mock(FoodNutrientRepository.class);
    private final NutritionService service = new NutritionService(repository, Mappers.getMapper(NutritionMapper.class),
            mock(com.nqt.nutelyt_be.repository.FoodRepository.class),
            mock(com.nqt.nutelyt_be.repository.UnitRepository.class),
            mock(com.nqt.nutelyt_be.repository.NutrientRepository.class), mock(jakarta.persistence.EntityManager.class),
            mock(org.springframework.beans.factory.ObjectProvider.class));
    private final Food food = Food.builder().id(UUID.randomUUID()).build();
    private final Unit gram = unit("GRAM");
    private final Nutrient protein = Nutrient.builder().id(UUID.randomUUID()).code("PROTEIN")
            .name("Protein").unit("g").build();

    @Test
    void calculatesTotalsAndServingsUsingExactMetricConversionAndRepeatedIngredients() {
        facts(fact(food, protein, "20", "100", gram));
        var result = service.calculateRecipe(List.of(
                ingredient(food, "0.2", unit("KILOGRAM")), ingredient(food, "50", gram)), 2);

        assertEquals(DataConfidence.KNOWN, result.getConfidence());
        assertEquals(new BigDecimal("50.0000"), result.getNutrients().getFirst().getTotalAmount());
        assertEquals(new BigDecimal("25.0000"), result.getNutrients().getFirst().getPerServingAmount());
        verify(repository, times(1))
                .findAllByFoodIdInAndFoodIsActiveTrueAndNutrientIsActiveTrueOrderByNutrientCodeAsc(List.of(food.getId()));
    }

    @Test
    void missingNutrientOnOneIngredientDoesNotProducePartialTotal() {
        Food other = Food.builder().id(UUID.randomUUID()).build();
        Nutrient sodium = Nutrient.builder().id(UUID.randomUUID()).code("SODIUM").name("Sodium").unit("mg").build();
        facts(fact(food, protein, "20", "100", gram), fact(other, protein, "5", "100", gram),
                fact(food, sodium, "10", "100", gram));
        var result = service.calculateRecipe(List.of(ingredient(food, "100", gram), ingredient(other, "100", gram)), 1);

        assertEquals(DataConfidence.UNKNOWN, result.getConfidence());
        var proteinResult = result.getNutrients().stream().filter(n -> n.getCode().equals("PROTEIN")).findFirst().orElseThrow();
        assertEquals(new BigDecimal("25.0000"), proteinResult.getTotalAmount());
        var sodiumResult = result.getNutrients().stream().filter(n -> n.getCode().equals("SODIUM")).findFirst().orElseThrow();
        assertEquals(DataConfidence.UNKNOWN, sodiumResult.getConfidence());
        assertNull(sodiumResult.getTotalAmount());
        assertNull(sodiumResult.getPerServingAmount());
    }

    @Test
    void refusesVolumeToMassAndUnresolvedOrMissingQuantities() {
        facts(fact(food, protein, "20", "100", gram));
        for (RecipeIngredient incomplete : List.of(ingredient(food, "1", unit("TABLESPOON")),
                ingredient(food, "100", unit("MILLILITER")), ingredient(null, "100", gram),
                ingredient(food, null, gram), ingredient(food, "-1", gram))) {
            var result = service.calculateRecipe(List.of(ingredient(food, "100", gram), incomplete), 1);
            assertEquals(DataConfidence.UNKNOWN, result.getConfidence());
            assertNull(result.getNutrients().getFirst().getTotalAmount());
        }
    }

    @Test
    void unknownServingsPreserveRecipeTotalWithoutInventingPerServingAmount() {
        facts(fact(food, protein, "20", "100", gram));
        for (Integer servings : java.util.Arrays.asList(null, 0, -1)) {
            var result = service.calculateRecipe(List.of(ingredient(food, "100", gram)), servings);
            assertEquals(DataConfidence.UNKNOWN, result.getConfidence());
            assertEquals(new BigDecimal("20.0000"), result.getNutrients().getFirst().getTotalAmount());
            assertNull(result.getNutrients().getFirst().getPerServingAmount());
        }
    }

    @Test
    void invalidStoredBasisIsUnknownButExplicitZeroNutrientIsKnown() {
        facts(fact(food, protein, "20", "0", gram));
        assertTrue(service.getFoodNutrients(food.getId()).isEmpty());
        assertNull(service.calculateRecipe(List.of(ingredient(food, "100", gram)), 1)
                .getNutrients().getFirst().getTotalAmount());
        facts(fact(food, protein, "0", "100", gram));
        var result = service.calculateRecipe(List.of(ingredient(food, "100", gram)), 1);
        assertEquals(DataConfidence.KNOWN, result.getConfidence());
        assertEquals(new BigDecimal("0.0000"), result.getNutrients().getFirst().getTotalAmount());
    }

    @Test
    void emptyRecipeHasUnknownNutritionAndDoesNotQueryDatabase() {
        var result = service.calculateRecipe(List.of(), 1);
        assertEquals(DataConfidence.UNKNOWN, result.getConfidence());
        assertTrue(result.getNutrients().isEmpty());
        verifyNoInteractions(repository);
    }

    @Test
    void foodFactsKeepTheirOriginalBasisAndUnits() {
        facts(fact(food, protein, "20", "100", gram));
        var result = service.getFoodNutrients(food.getId()).getFirst();
        assertEquals(protein.getId(), result.getNutrientId());
        assertEquals("PROTEIN", result.getCode());
        assertEquals("g", result.getUnit());
        assertEquals(new BigDecimal("100"), result.getBasisQuantity());
        assertEquals("GRAM", result.getBasisUnit().getCode());
    }

    @Test
    void supportsMetricConversionsInBothDirectionsWithoutIntermediateRounding() {
        facts(fact(food, protein, "200", "1", unit("KILOGRAM")));
        assertEquals(new BigDecimal("20.0000"), service.calculateRecipe(List.of(ingredient(food, "100", gram)), 1)
                .getNutrients().getFirst().getTotalAmount());
        facts(fact(food, protein, "10", "100", unit("MILLILITER")));
        assertEquals(new BigDecimal("50.0000"), service.calculateRecipe(List.of(ingredient(food, "0.5", unit("LITER"))), 1)
                .getNutrients().getFirst().getTotalAmount());
        facts(fact(food, protein, "100", "1", unit("LITER")));
        assertEquals(new BigDecimal("50.0000"), service.calculateRecipe(List.of(ingredient(food, "500", unit("MILLILITER"))), 1)
                .getNutrients().getFirst().getTotalAmount());
        facts(fact(food, protein, "1", "3", gram));
        var oneGram = ingredient(food, "1", gram);
        assertEquals(new BigDecimal("1.0000"), service.calculateRecipe(List.of(oneGram, oneGram, oneGram), 1)
                .getNutrients().getFirst().getTotalAmount());
    }

    @Test
    void inactiveUnitsCannotBeUsedForCalculations() {
        facts(fact(food, protein, "20", "100", gram));
        Unit inactive = unit("GRAM");
        inactive.setIsActive(false);
        assertNull(service.calculateRecipe(List.of(ingredient(food, "100", inactive)), 1)
                .getNutrients().getFirst().getTotalAmount());
        gram.setIsActive(false);
        assertTrue(service.getFoodNutrients(food.getId()).isEmpty());
    }

    @Test
    void recipeWithIngredientsButNoFactsIsUnknown() {
        facts();
        var result = service.calculateRecipe(List.of(ingredient(food, "100", gram)), 1);
        assertEquals(DataConfidence.UNKNOWN, result.getConfidence());
        assertTrue(result.getNutrients().isEmpty());
    }

    @Test
    void batchLoadsFactsOnceAndKeepsMissingNutrientsLocalToEachRecipe() {
        Food other = Food.builder().id(UUID.randomUUID()).build();
        Nutrient sodium = Nutrient.builder().id(UUID.randomUUID()).code("SODIUM").name("Sodium").unit("mg").build();
        Recipe proteinRecipe = Recipe.builder().id(UUID.randomUUID()).servings(2).build();
        Recipe sodiumRecipe = Recipe.builder().id(UUID.randomUUID()).servings(1).build();
        Recipe mixedRecipe = Recipe.builder().id(UUID.randomUUID()).servings(1).build();
        Recipe emptyRecipe = Recipe.builder().id(UUID.randomUUID()).servings(1).build();
        facts(fact(food, protein, "20", "100", gram), fact(other, sodium, "10", "100", gram));

        var result = service.calculateRecipes(List.of(proteinRecipe, sodiumRecipe, mixedRecipe, emptyRecipe), Map.of(
                proteinRecipe.getId(), List.of(ingredient(food, "100", gram)),
                sodiumRecipe.getId(), List.of(ingredient(other, "100", gram)),
                mixedRecipe.getId(), List.of(ingredient(food, "100", gram), ingredient(other, "100", gram))));

        assertEquals(DataConfidence.KNOWN, result.get(proteinRecipe.getId()).getConfidence());
        assertEquals(1, result.get(proteinRecipe.getId()).getNutrients().size());
        assertEquals(new BigDecimal("10.0000"), result.get(proteinRecipe.getId()).getNutrients().getFirst().getPerServingAmount());
        assertEquals("SODIUM", result.get(sodiumRecipe.getId()).getNutrients().getFirst().getCode());
        assertEquals(DataConfidence.KNOWN, result.get(sodiumRecipe.getId()).getConfidence());
        assertEquals(DataConfidence.UNKNOWN, result.get(mixedRecipe.getId()).getConfidence());
        assertTrue(result.get(mixedRecipe.getId()).getNutrients().stream().allMatch(value -> value.getTotalAmount() == null));
        assertTrue(result.get(emptyRecipe.getId()).getNutrients().isEmpty());
        assertEquals(DataConfidence.UNKNOWN, result.get(emptyRecipe.getId()).getConfidence());
        verify(repository, times(1))
                .findAllByFoodIdInAndFoodIsActiveTrueAndNutrientIsActiveTrueOrderByNutrientCodeAsc(List.of(food.getId(), other.getId()));
    }

    @Test
    void emptyRecipeBatchDoesNotLoadFacts() {
        assertTrue(service.calculateRecipes(List.of(), Map.of()).isEmpty());
        verifyNoInteractions(repository);
    }

    private void facts(FoodNutrient... facts) {
        when(repository.findAllByFoodIdInAndFoodIsActiveTrueAndNutrientIsActiveTrueOrderByNutrientCodeAsc(any()))
                .thenReturn(List.of(facts));
    }

    private FoodNutrient fact(Food food, Nutrient nutrient, String amount, String basis, Unit unit) {
        return FoodNutrient.builder().food(food).nutrient(nutrient).amount(new BigDecimal(amount))
                .basisQuantity(new BigDecimal(basis)).basisUnit(unit).build();
    }

    private RecipeIngredient ingredient(Food food, String quantity, Unit unit) {
        return RecipeIngredient.builder().food(food).quantity(quantity == null ? null : new BigDecimal(quantity))
                .unit(unit).build();
    }

    private Unit unit(String code) {
        return Unit.builder().id(UUID.randomUUID()).code(code).name(code).symbol(code).build();
    }
}
