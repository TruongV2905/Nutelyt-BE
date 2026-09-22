package com.nqt.nutelyt_be.model.request;
import com.nqt.nutelyt_be.constant.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
public record MealRecommendationRequest(
        UUID conversationId,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) EatingContext eatingContext,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) RecommendationInputMode recommendationInputMode,
        @Size(max = 30, message = ErrorCode.Key.DATA_INVALID) List<@NotNull(message = ErrorCode.Key.DATA_INVALID) @Valid IngredientInput> ingredients,
        MealType mealType,
        @Min(value = 1, message = ErrorCode.Key.DATA_INVALID)
        @Max(value = 10, message = ErrorCode.Key.DATA_INVALID) int limit) {
    public record IngredientInput(UUID foodId,
            @Size(max = 255, message = ErrorCode.Key.DATA_INVALID) String name) {
        @AssertTrue(message = ErrorCode.Key.DATA_INVALID)
        public boolean isSelectionValid() {
            return foodId != null || name != null && !name.isBlank();
        }
    }
}
