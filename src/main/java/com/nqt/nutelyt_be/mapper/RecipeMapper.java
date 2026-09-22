package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.RecipeStep;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeIngredientResponse;
import com.nqt.nutelyt_be.model.response.RecipeStepResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;
import com.nqt.nutelyt_be.model.response.UnitResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = FoodMapper.class)
public interface RecipeMapper {
    RecipeSummaryResponse toSummary(Recipe recipe);

    @Mapping(target = "ingredients", ignore = true)
    @Mapping(target = "steps", ignore = true)
    @Mapping(target = "nutrition", ignore = true)
    RecipeDetailResponse toDetail(Recipe recipe);

    RecipeIngredientResponse toIngredient(RecipeIngredient ingredient);

    RecipeStepResponse toStep(RecipeStep step);

    UnitResponse toUnit(Unit unit);
}
