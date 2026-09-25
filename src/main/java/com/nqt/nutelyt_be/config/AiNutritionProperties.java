package com.nqt.nutelyt_be.config;

import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component @ConfigurationProperties(prefix = "app.ai") @Validated
@Getter @Setter
public class AiNutritionProperties {
    private boolean enabled = false;
    private String apiKey = "";
    private String model = "";
    private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
    @Min(1) @Max(60) private int timeoutSeconds = 15;
    @Min(0) @Max(2) private int retries = 1;
    @Min(1) private int circuitFailureThreshold = 3;
    @Min(1) private int circuitOpenSeconds = 60;
    @Min(256) @Max(8192) private int maxOutputTokens = 2048;
    @Min(1) @Max(500) private int candidateLimit = 100;
    private String timezone = "Asia/Ho_Chi_Minh";
}
