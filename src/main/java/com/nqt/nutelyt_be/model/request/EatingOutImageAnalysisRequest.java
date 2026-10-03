package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class EatingOutImageAnalysisRequest {
    private UUID conversationId;

    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    private MultipartFile image;

    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    @DecimalMin(value = "0.01", message = ErrorCode.Key.DATA_INVALID)
    @DecimalMax(value = "20", message = ErrorCode.Key.DATA_INVALID)
    @Digits(integer = 2, fraction = 4, message = ErrorCode.Key.DATA_INVALID)
    private BigDecimal servingAmount = BigDecimal.ONE;
}
