package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;

public record FoodAnalysisRequest(
        UUID conversationId,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) EatingContext eatingContext,
        UUID recipeId,
        @Size(max = 255, message = ErrorCode.Key.DATA_INVALID) String dishName,
        @NotNull(message = ErrorCode.Key.DATA_INVALID)
        @DecimalMin(value = "0.01", message = ErrorCode.Key.DATA_INVALID)
        @DecimalMax(value = "20", message = ErrorCode.Key.DATA_INVALID)
        @Digits(integer = 2, fraction = 4, message = ErrorCode.Key.DATA_INVALID) BigDecimal servingAmount,
        UUID foodId,
        @DecimalMin(value = "0.0001", message = ErrorCode.Key.DATA_INVALID)
        @DecimalMax(value = "1000000", message = ErrorCode.Key.DATA_INVALID)
        @Digits(integer = 7, fraction = 4, message = ErrorCode.Key.DATA_INVALID) BigDecimal quantity,
        UUID unitId
) {
    public FoodAnalysisRequest(UUID conversationId, EatingContext eatingContext, UUID recipeId,
            String dishName, BigDecimal servingAmount) {
        this(conversationId, eatingContext, recipeId, dishName, servingAmount, null, null, null);
    }
    @AssertTrue(message = ErrorCode.Key.DATA_INVALID)
    public boolean isSelectionValid() {
        int selectors = (recipeId == null ? 0 : 1) + (dishName == null || dishName.isBlank() ? 0 : 1)
                + (foodId == null ? 0 : 1);
        return selectors == 1 && (foodId == null ? quantity == null && unitId == null : quantity != null && unitId != null);
    }
}
