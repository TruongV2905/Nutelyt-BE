package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.model.response.FoodNutrientResponse;
import com.nqt.nutelyt_be.model.response.RecipeNutritionResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface INutrition {
    List<FoodNutrientResponse> getFoodNutrients(UUID foodId);

    RecipeNutritionResponse calculateRecipe(List<RecipeIngredient> ingredients, Integer servings);

    Map<UUID, RecipeNutritionResponse> calculateRecipes(List<Recipe> recipes,
            Map<UUID, List<RecipeIngredient>> ingredientsByRecipe);
}
