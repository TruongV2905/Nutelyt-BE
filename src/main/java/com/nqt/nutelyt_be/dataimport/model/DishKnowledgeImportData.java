package com.nqt.nutelyt_be.dataimport.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DishKnowledgeImportData(

        String id,

        @JsonProperty("name_vi")
        String nameVi,

        @JsonProperty("name_normalized")
        String nameNormalized,

        String category,

        List<DishKnowledgeIngredientImportData> ingredients,

        String type
) {
}
