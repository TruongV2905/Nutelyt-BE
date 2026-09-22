package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record NutrientRequest(
        @NotBlank(message = ErrorCode.Key.DATA_INVALID)
        @Pattern(regexp = "[A-Z][A-Z0-9_]{0,49}", message = ErrorCode.Key.DATA_INVALID) String code,
        @NotBlank(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 100, message = ErrorCode.Key.DATA_INVALID) String name,
        @NotBlank(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 20, message = ErrorCode.Key.DATA_INVALID) String unit,
        @Size(max = 500, message = ErrorCode.Key.DATA_INVALID) String description
) {}
