package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.DataConfidence;
import lombok.Builder;
import lombok.Getter;
import java.util.List;

@Getter
@Builder
@lombok.Setter
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
public class RecipeNutritionResponse {
    private DataConfidence confidence;
    private Integer servings;
    private List<RecipeNutrientResponse> nutrients;
}
