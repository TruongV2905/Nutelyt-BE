package com.nqt.nutelyt_be.model.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EatingOutIngredientDraftResponse(UUID draftId, String dishName,
        List<Ingredient> ingredients, Instant expiresAt) {

    public record Ingredient(String key, String foodItemPosition, Long ingredientId,
            String name, BigDecimal amount, String unit) {
    }
}
