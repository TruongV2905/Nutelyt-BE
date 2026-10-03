package com.nqt.nutelyt_be.service.interfaces;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface IEatingOutDraftStore {
    void save(UUID userId, UUID draftId, Draft draft);
    Draft get(UUID userId, UUID draftId);
    void delete(UUID userId, UUID draftId);

    enum Stage { RECOGNIZED, INGREDIENTS_READY }

    record Draft(long imageId, String dishName, List<ILogMeal.FoodItem> items,
            List<ILogMeal.Ingredient> ingredients, Stage stage, Instant expiresAt) {
    }
}
