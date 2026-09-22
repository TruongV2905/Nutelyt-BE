package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record FoodNutrientsRequest(
        @NotNull(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
        List<@NotNull(message = ErrorCode.Key.DATA_INVALID) @Valid Fact> nutrients
) {
    public record Fact(
            @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID nutrientId,
            @NotNull(message = ErrorCode.Key.DATA_INVALID)
            @DecimalMin(value = "0", message = ErrorCode.Key.DATA_INVALID)
            @DecimalMax(value = "1000000", message = ErrorCode.Key.DATA_INVALID)
            @Digits(integer = 7, fraction = 4, message = ErrorCode.Key.DATA_INVALID) BigDecimal amount,
            @NotNull(message = ErrorCode.Key.DATA_INVALID)
            @DecimalMin(value = "0.0001", message = ErrorCode.Key.DATA_INVALID)
            @DecimalMax(value = "1000000", message = ErrorCode.Key.DATA_INVALID)
            @Digits(integer = 7, fraction = 4, message = ErrorCode.Key.DATA_INVALID) BigDecimal basisQuantity,
            @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID basisUnitId
    ) {}
}
