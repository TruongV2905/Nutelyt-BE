package com.nqt.nutelyt_be.model.response;
import com.nqt.nutelyt_be.constant.EatingContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
public record FoodAnalysisResponse(UUID id, UUID conversationId, EatingContext eatingContext,
        BigDecimal servingAmount, RecipeDetailResponse recipe, Map<String, NutrientValue> nutrition,
        AssessmentResponse assessment, PortionResponse recommendedServing, AiResult ai,
        List<String> actions, Instant createdAt, AnalysisSourceResponse source) {
    public FoodAnalysisResponse(UUID id, UUID conversationId, EatingContext eatingContext,
            BigDecimal servingAmount, RecipeDetailResponse recipe, Map<String, NutrientValue> nutrition,
            AssessmentResponse assessment, PortionResponse recommendedServing, AiResult ai,
            List<String> actions, Instant createdAt) {
        this(id, conversationId, eatingContext, servingAmount, recipe, nutrition, assessment,
                recommendedServing, ai, actions, createdAt, null);
    }
}
