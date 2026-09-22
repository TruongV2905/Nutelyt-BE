package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.RecipeStep;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.model.request.AdminRecipeRequest;
import com.nqt.nutelyt_be.model.response.AdminRecipeResponse;
import com.nqt.nutelyt_be.model.response.AdminRecipeSummaryResponse;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeIngredientResponse;
import com.nqt.nutelyt_be.model.response.RecipeStepResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;
import com.nqt.nutelyt_be.model.response.UnitResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.BeanMapping;
import org.mapstruct.Builder;
import org.mapstruct.InheritConfiguration;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring", uses = FoodMapper.class)
public interface RecipeMapper {
    RecipeSummaryResponse toSummary(Recipe recipe);

    @Mapping(target = "ingredients", ignore = true)
    @Mapping(target = "steps", ignore = true)
    @Mapping(target = "nutrition", ignore = true)
    RecipeDetailResponse toDetail(Recipe recipe);

    @BeanMapping(builder = @Builder(disableBuilder = true))
    AdminRecipeSummaryResponse toAdminSummary(Recipe recipe);

    @BeanMapping(builder = @Builder(disableBuilder = true))
    @Mapping(target = "ingredients", ignore = true)
    @Mapping(target = "steps", ignore = true)
    @Mapping(target = "nutrition", ignore = true)
    AdminRecipeResponse toAdminDetail(Recipe recipe);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "name", source = "name")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "servings", source = "servings")
    @Mapping(target = "sourceUrl", source = "sourceUrl")
    Recipe toEntity(AdminRecipeRequest request);

    @InheritConfiguration(name = "toEntity")
    void update(AdminRecipeRequest request, @MappingTarget Recipe recipe);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "quantity", source = "quantity")
    @Mapping(target = "rawText", source = "rawText")
    @Mapping(target = "role", source = "role")
    @Mapping(target = "note", source = "note")
    @Mapping(target = "optional", source = "optional", defaultValue = "false")
    RecipeIngredient toIngredientEntity(AdminRecipeRequest.IngredientInput request);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "instruction", source = "instruction")
    RecipeStep toStepEntity(AdminRecipeRequest.StepInput request);

    RecipeIngredientResponse toIngredient(RecipeIngredient ingredient);

    RecipeStepResponse toStep(RecipeStep step);

    UnitResponse toUnit(Unit unit);
}
