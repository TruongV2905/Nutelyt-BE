package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.RecipeStep;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.RecipeMapper;
import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeIngredientResponse;
import com.nqt.nutelyt_be.model.response.RecipeStepResponse;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.RecipeIngredientRepository;
import com.nqt.nutelyt_be.repository.RecipeRepository;
import com.nqt.nutelyt_be.repository.RecipeStepRepository;
import com.nqt.nutelyt_be.repository.UnitRepository;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import com.nqt.nutelyt_be.model.response.RecipeNutritionResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecipeServiceTest {
    private final RecipeRepository recipes = mock(RecipeRepository.class);
    private final RecipeIngredientRepository ingredients = mock(RecipeIngredientRepository.class);
    private final RecipeStepRepository steps = mock(RecipeStepRepository.class);
    private final FoodRepository foods = mock(FoodRepository.class);
    private final RecipeMapper mapper = mock(RecipeMapper.class);
    private final INutrition nutrition = mock(INutrition.class);
    private final RecipeService service = new RecipeService(
            recipes,
            ingredients,
            steps,
            foods,
            mapper,
            new FoodNameNormalizer(),
            nutrition,
            mock(UnitRepository.class)
    );

    @Test
    void detailMapsOrderedIngredientsAndSteps() {
        UUID id = UUID.randomUUID();
        Recipe recipe = Recipe.builder().id(id).build();
        RecipeIngredient ingredient = RecipeIngredient.builder().build();
        RecipeStep step = RecipeStep.builder().build();
        RecipeDetailResponse detail = new RecipeDetailResponse();
        RecipeIngredientResponse ingredientResponse = new RecipeIngredientResponse();
        RecipeStepResponse stepResponse = new RecipeStepResponse();
        when(recipes.findByIdAndIsActiveTrueAndFoodIsActiveTrueAndOwnerIsNullAndSourceTypeIn(any(), any()))
                .thenReturn(Optional.of(recipe));
        when(mapper.toDetail(recipe)).thenReturn(detail);
        when(ingredients.findAllByRecipeIdOrderByDisplayOrderAsc(id)).thenReturn(List.of(ingredient));
        when(steps.findAllByRecipeIdOrderByStepNumberAsc(id)).thenReturn(List.of(step));
        when(mapper.toIngredient(ingredient)).thenReturn(ingredientResponse);
        when(mapper.toStep(step)).thenReturn(stepResponse);
        RecipeNutritionResponse nutritionResponse = RecipeNutritionResponse.builder().build();
        when(nutrition.calculateRecipe(List.of(ingredient), null)).thenReturn(nutritionResponse);

        RecipeDetailResponse result = service.getById(id);

        assertEquals(List.of(ingredientResponse), result.getIngredients());
        assertEquals(List.of(stepResponse), result.getSteps());
        assertEquals(nutritionResponse, result.getNutrition());
    }

    @Test
    void privateOrUnsupportedRecipeLooksNotFound() {
        UUID id = UUID.randomUUID();
        when(recipes.findByIdAndIsActiveTrueAndFoodIsActiveTrueAndOwnerIsNullAndSourceTypeIn(any(), any()))
                .thenReturn(Optional.empty());

        assertThrows(GlobalException.class, () -> service.getById(id));
        verifyNoInteractions(mapper, ingredients, steps);
    }

    @Test
    void foodRecipeListingRequiresAnActiveFoodAndSafePaging() {
        UUID foodId = UUID.randomUUID();
        RecipeSearchRequest request = new RecipeSearchRequest();
        when(foods.existsByIdAndIsActiveTrue(foodId)).thenReturn(false);
        assertThrows(GlobalException.class, () -> service.searchByFood(foodId, request));

        request.setSize(101);
        assertThrows(GlobalException.class, () -> service.search(request));
        verifyNoInteractions(mapper, ingredients, steps);
    }
}
