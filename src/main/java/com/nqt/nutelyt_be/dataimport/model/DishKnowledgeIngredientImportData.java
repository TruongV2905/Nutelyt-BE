package com.nqt.nutelyt_be.dataimport.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DishKnowledgeIngredientImportData(

        @JsonProperty("ingredient_id")
        String ingredientId,

        @JsonProperty("name_vi")
        String nameVi,

        @JsonProperty("name_en")
        String nameEn,

        BigDecimal quantity,

        String unit,

        String category,

        Integer importance,

        @JsonProperty("name_normalized")
        String nameNormalized
) {
}
