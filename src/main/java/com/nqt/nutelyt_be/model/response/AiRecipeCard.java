package com.nqt.nutelyt_be.model.response;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.math.BigDecimal;

/** Backend-owned recipe data used by the chat card; Gemini never invents these fields. */
public record AiRecipeCard(
        UUID recipeId,
        String name,
        String imageUrl,
        RecipeDetailResponse recipe,
        Map<String, NutrientValue> nutrition,
        AssessmentResponse assessment,
        PortionResponse recommendedServing,
        List<String> actions,
        boolean requiresConfirmation,
        BigDecimal ingredientCoverage,
        List<String> matchedIngredients,
        List<String> missingIngredients,
        List<String> optionalIngredients
) {
    public AiRecipeCard {
        matchedIngredients = matchedIngredients == null ? List.of() : List.copyOf(matchedIngredients);
        missingIngredients = missingIngredients == null ? List.of() : List.copyOf(missingIngredients);
        optionalIngredients = optionalIngredients == null ? List.of() : List.copyOf(optionalIngredients);
    }

    public AiRecipeCard(UUID recipeId, String name, String imageUrl, RecipeDetailResponse recipe,
            Map<String, NutrientValue> nutrition, AssessmentResponse assessment, PortionResponse recommendedServing,
            List<String> actions, boolean requiresConfirmation) {
        this(recipeId, name, imageUrl, recipe, nutrition, assessment, recommendedServing, actions,
                requiresConfirmation, null, List.of(), List.of(), List.of());
    }

    public AiRecipeCard confirmed() {
        return new AiRecipeCard(recipeId, name, imageUrl, recipe, nutrition, assessment,
                recommendedServing, actions, false, ingredientCoverage, matchedIngredients, missingIngredients, optionalIngredients);
    }
}
