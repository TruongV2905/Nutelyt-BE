package com.nqt.nutelyt_be.dataimport.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RecipeDetailImportData(

        @JsonProperty("dish_name")
        String dishName,

        String url,

        Integer servings,

        List<RecipeDetailIngredientImportData> ingredients,

        String category
) {
}
