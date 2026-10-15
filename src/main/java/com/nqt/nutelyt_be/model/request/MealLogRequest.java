package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.validator.PastOrPresentWithTolerance;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MealLogRequest(
        @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID analysisId,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID clientRequestId,
        @NotNull(message = ErrorCode.Key.DATA_INVALID)
        @DecimalMin(value = "0.01", message = ErrorCode.Key.DATA_INVALID)
        @DecimalMax(value = "20", message = ErrorCode.Key.DATA_INVALID)
        @Digits(integer = 2, fraction = 4, message = ErrorCode.Key.DATA_INVALID) BigDecimal servingAmount,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) MealType mealType,
        @NotNull(message = ErrorCode.Key.DATA_INVALID)
        @PastOrPresentWithTolerance Instant consumedAt
) {}

