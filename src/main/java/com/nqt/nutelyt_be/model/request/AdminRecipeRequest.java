package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.IngredientRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AdminRecipeRequest(
        @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID foodId,
        @NotBlank(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 255, message = ErrorCode.Key.DATA_INVALID) String name,
        @Size(max = 4000, message = ErrorCode.Key.DATA_INVALID) String description,
        @NotNull(message = ErrorCode.Key.DATA_INVALID)
        @Min(value = 1, message = ErrorCode.Key.DATA_INVALID)
        @Max(value = 1000, message = ErrorCode.Key.DATA_INVALID) Integer servings,
        @Size(max = 1000, message = ErrorCode.Key.DATA_INVALID) String sourceUrl,
        Boolean isActive,
        @NotNull(message = ErrorCode.Key.DATA_INVALID)
        @Size(min = 1, max = 100, message = ErrorCode.Key.DATA_INVALID)
        List<@NotNull(message = ErrorCode.Key.DATA_INVALID) @Valid IngredientInput> ingredients,
        @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
        List<@NotNull(message = ErrorCode.Key.DATA_INVALID) @Valid StepInput> steps
) {
    public record IngredientInput(
            @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID foodId,
            @NotNull(message = ErrorCode.Key.DATA_INVALID)
            @DecimalMin(value = "0", message = ErrorCode.Key.DATA_INVALID)
            @DecimalMax(value = "1000000", message = ErrorCode.Key.DATA_INVALID)
            @Digits(integer = 7, fraction = 4, message = ErrorCode.Key.DATA_INVALID) BigDecimal quantity,
            @NotNull(message = ErrorCode.Key.DATA_INVALID) UUID unitId,
            @Size(max = 1000, message = ErrorCode.Key.DATA_INVALID) String rawText,
            IngredientRole role,
            @Size(max = 1000, message = ErrorCode.Key.DATA_INVALID) String note,
            Boolean optional
    ) {}

    public record StepInput(
            @NotBlank(message = ErrorCode.Key.DATA_INVALID)
            @Size(max = 5000, message = ErrorCode.Key.DATA_INVALID) String instruction
    ) {}
}
