package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.model.response.FoodNutrientResponse;
import com.nqt.nutelyt_be.model.response.RecipeNutritionResponse;
import com.nqt.nutelyt_be.model.response.NutrientResponse;
import com.nqt.nutelyt_be.model.response.UnitResponse;
import com.nqt.nutelyt_be.model.response.NutritionImportResponse;
import org.springframework.web.multipart.MultipartFile;
import com.nqt.nutelyt_be.model.request.FoodNutrientsRequest;
import com.nqt.nutelyt_be.model.request.NutrientRequest;
import com.nqt.nutelyt_be.model.request.UnitRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface INutrition {
    List<FoodNutrientResponse> getFoodNutrients(UUID foodId);

    List<FoodNutrientResponse> getAdminFoodNutrients(UUID foodId);

    List<FoodNutrientResponse> replaceFoodNutrients(UUID foodId, FoodNutrientsRequest request);

    List<UnitResponse> getUnits();

    UnitResponse createUnit(UnitRequest request);

    NutritionImportResponse importUnits(MultipartFile file, int sheetNumber);

    List<NutrientResponse> getNutrients();

    NutrientResponse createNutrient(NutrientRequest request);

    NutritionImportResponse importNutrients(MultipartFile file, int sheetNumber);

    RecipeNutritionResponse calculateRecipe(List<RecipeIngredient> ingredients, Integer servings);

    Map<UUID, RecipeNutritionResponse> calculateRecipes(List<Recipe> recipes,
            Map<UUID, List<RecipeIngredient>> ingredientsByRecipe);
}
