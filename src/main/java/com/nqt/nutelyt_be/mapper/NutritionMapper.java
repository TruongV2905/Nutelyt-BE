package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.FoodNutrient;
import com.nqt.nutelyt_be.entity.Nutrient;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.model.request.NutrientRequest;
import com.nqt.nutelyt_be.model.request.UnitRequest;
import com.nqt.nutelyt_be.model.response.NutrientResponse;
import com.nqt.nutelyt_be.model.response.UnitResponse;
import com.nqt.nutelyt_be.model.response.FoodNutrientResponse;
import com.nqt.nutelyt_be.model.response.RecipeNutrientResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface NutritionMapper {
    UnitResponse toUnit(Unit unit);

    NutrientResponse toNutrient(Nutrient nutrient);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "isActive", constant = "true")
    @Mapping(target = "name", expression = "java(request.name().strip())")
    @Mapping(target = "symbol", expression = "java(request.symbol().strip())")
    Unit toUnitEntity(UnitRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "isActive", constant = "true")
    @Mapping(target = "name", expression = "java(request.name().strip())")
    @Mapping(target = "unit", expression = "java(request.unit().strip())")
    Nutrient toNutrientEntity(NutrientRequest request);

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
