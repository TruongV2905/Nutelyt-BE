package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.MealType;
import com.nqt.nutelyt_be.validator.PastOrPresentWithTolerance;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.nqt.nutelyt_be.model.request.EatingOutDraftAnalysisRequest.IngredientAmount;

public record EatingOutMealConfirmationRequest(
        UUID conversationId,
        @Size(max = 200, message = ErrorCode.Key.DATA_INVALID)
        @Pattern(regexp = ".*\\S.*", message = ErrorCode.Key.DATA_INVALID)
        String dishName,
        @NotEmpty(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
        List<@Valid IngredientAmount> ingredients,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID clientRequestId,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) MealType mealType,
        @NotNull(message = ErrorCode.Key.DATA_INVALID)
        @PastOrPresentWithTolerance Instant consumedAt) {

    public EatingOutMealConfirmationRequest(UUID conversationId, List<IngredientAmount> ingredients,
            UUID clientRequestId, MealType mealType, Instant consumedAt) {
        this(conversationId, null, ingredients, clientRequestId, mealType, consumedAt);
    }
}
