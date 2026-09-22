package com.nqt.nutelyt_be.dataimport.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RecipeDetailIngredientImportData(
        String name,
        BigDecimal quantity,
        String unit
) {
}
