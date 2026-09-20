package com.nqt.nutelyt_be.config;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@ConfigurationProperties(prefix = "app.sepay")
@Validated
@Getter
@Setter
public class SePayProperties {
    private boolean enabled;
    private String webhookSecret = "";
    private String bankAccountNumber = "";
    private String bankCode = "";
    private String bankAccountName = "";
    private String bankGateway = "";
    private String bankSubAccount = "";
    @Min(1) private int orderExpirationMinutes = 15;
    @Min(1) private int timestampToleranceSeconds = 300;

    public void requireConfigured() {
        if (!enabled || webhookSecret.isBlank() || bankAccountNumber.isBlank()
                || bankCode.isBlank() || bankAccountName.isBlank() || bankGateway.isBlank()) {
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "SePay payment is not configured");
        }
    }
}
