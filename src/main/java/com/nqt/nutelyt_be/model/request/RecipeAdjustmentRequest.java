package com.nqt.nutelyt_be.model.request;
import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.*;
public record RecipeAdjustmentRequest(
        @NotBlank(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 1000, message = ErrorCode.Key.DATA_INVALID) String instruction) {}

