package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.FoodNutrient;
import com.nqt.nutelyt_be.entity.Nutrient;
import com.nqt.nutelyt_be.model.response.FoodNutrientResponse;
import com.nqt.nutelyt_be.model.response.RecipeNutrientResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface NutritionMapper {
    @Mapping(target = "nutrientId", source = "nutrient.id")
    @Mapping(target = "code", source = "nutrient.code")
    @Mapping(target = "name", source = "nutrient.name")
    @Mapping(target = "unit", source = "nutrient.unit")
    FoodNutrientResponse toFoodNutrient(FoodNutrient nutrient);

    @Mapping(target = "nutrientId", source = "id")
    @Mapping(target = "totalAmount", ignore = true)
    @Mapping(target = "perServingAmount", ignore = true)
    @Mapping(target = "confidence", ignore = true)
    RecipeNutrientResponse toRecipeNutrient(Nutrient nutrient);
}
