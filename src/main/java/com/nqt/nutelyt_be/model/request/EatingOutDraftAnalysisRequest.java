package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EatingOutDraftAnalysisRequest(
        UUID conversationId,
        @NotEmpty(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
        List<@Valid IngredientAmount> ingredients) {

    public record IngredientAmount(
            @NotBlank(message = ErrorCode.Key.DATA_INVALID)
            @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
            String key,
            @NotNull(message = ErrorCode.Key.DATA_INVALID)
            @DecimalMin(value = "0", message = ErrorCode.Key.DATA_INVALID)
            @DecimalMax(value = "1000000", message = ErrorCode.Key.DATA_INVALID)
            @Digits(integer = 7, fraction = 4, message = ErrorCode.Key.DATA_INVALID)
            BigDecimal amount) {
    }
}
