package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EatingOutDraftAnalysisRequest(
        UUID conversationId,
        @Size(max = 200, message = ErrorCode.Key.DATA_INVALID)
        @Pattern(regexp = ".*\\S.*", message = ErrorCode.Key.DATA_INVALID)
        String dishName,
        @NotEmpty(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
        List<@Valid IngredientAmount> ingredients) {

    public EatingOutDraftAnalysisRequest(UUID conversationId, List<IngredientAmount> ingredients) {
        this(conversationId, null, ingredients);
    }

    public record IngredientAmount(
            @NotBlank(message = ErrorCode.Key.DATA_INVALID)
            @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
            String key,
            @Size(max = 200, message = ErrorCode.Key.DATA_INVALID)
            @Pattern(regexp = ".*\\S.*", message = ErrorCode.Key.DATA_INVALID)
            String name,
            @NotNull(message = ErrorCode.Key.DATA_INVALID)
            @DecimalMin(value = "0", message = ErrorCode.Key.DATA_INVALID)
            @DecimalMax(value = "1000000", message = ErrorCode.Key.DATA_INVALID)
            @Digits(integer = 7, fraction = 4, message = ErrorCode.Key.DATA_INVALID)
            BigDecimal amount) {

        public IngredientAmount(String key, BigDecimal amount) {
            this(key, null, amount);
        }
    }
}
