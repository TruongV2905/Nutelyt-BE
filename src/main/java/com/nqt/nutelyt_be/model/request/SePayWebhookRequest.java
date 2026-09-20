package com.nqt.nutelyt_be.model.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SePayWebhookRequest(
        @NotNull(message = ErrorCode.Key.DATA_INVALID) @Positive(message = ErrorCode.Key.DATA_INVALID) Long id,
        @NotBlank(message = ErrorCode.Key.DATA_INVALID) @Size(max = 50, message = ErrorCode.Key.DATA_INVALID) String gateway,
        @NotBlank(message = ErrorCode.Key.DATA_INVALID) String transactionDate,
        @NotBlank(message = ErrorCode.Key.DATA_INVALID) String accountNumber,
        String subAccount,
        @Size(max = 50, message = ErrorCode.Key.DATA_INVALID) String code,
        @Size(max = 500, message = ErrorCode.Key.DATA_INVALID) String content,
        @NotBlank(message = ErrorCode.Key.DATA_INVALID) @Size(max = 20, message = ErrorCode.Key.DATA_INVALID) String transferType,
        @NotNull(message = ErrorCode.Key.DATA_INVALID) @DecimalMin(value = "0", message = ErrorCode.Key.DATA_INVALID)
        @Digits(integer = 18, fraction = 0, message = ErrorCode.Key.DATA_INVALID) BigDecimal transferAmount,
        @Size(max = 150, message = ErrorCode.Key.DATA_INVALID) String referenceCode) { }
