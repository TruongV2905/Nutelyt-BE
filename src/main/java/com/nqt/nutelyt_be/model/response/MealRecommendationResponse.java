package com.nqt.nutelyt_be.model.response;
import java.math.BigDecimal;
import java.util.*;
public record MealRecommendationResponse(List<Candidate> candidates, List<String> unresolvedIngredients,
        boolean candidatePoolTruncated, AiResult ai) {
    public record Candidate(UUID recipeId, RecipeSummaryResponse recipe, BigDecimal ingredientCoverage,
            List<String> matchedIngredients, List<String> missingIngredients, List<String> optionalIngredients,
            Map<String, NutrientValue> nutrition, AssessmentResponse assessment) {}
}
