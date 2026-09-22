package com.nqt.nutelyt_be.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nqt.nutelyt_be.constant.RecipeSourceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecipeDetailResponse {
    private UUID id;
    private FoodSummaryResponse food;
    private String name;
    private String description;
    private Integer servings;
    private RecipeSourceType sourceType;
    private String sourceUrl;
    private List<RecipeIngredientResponse> ingredients;
    private List<RecipeStepResponse> steps;
    private RecipeNutritionResponse nutrition;
    private Instant createdAt;
    private Instant updatedAt;
}
