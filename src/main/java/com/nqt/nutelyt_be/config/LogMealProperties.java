package com.nqt.nutelyt_be.config;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.util.Set;

@Component
@ConfigurationProperties(prefix = "app.logmeal")
@Validated
@Getter
@Setter
public class LogMealProperties {
    private static final Set<String> SUPPORTED_LANGUAGES = Set.of(
            "spa", "cat", "eng", "ita", "nld", "fre", "ger", "tur", "gre", "heb");

    private boolean enabled;
    private String apiToken = "";
    private String baseUrl = "https://api.logmeal.com/v2";
    private String language = "eng";
    @Min(1) @Max(60) private int timeoutSeconds = 20;
    @Min(1) @Max(60) private int draftTtlMinutes = 15;

    public void requireConfigured() {
        if (!enabled || apiToken.isBlank() || baseUrl.isBlank())
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "LogMeal is not configured");
        if (!SUPPORTED_LANGUAGES.contains(language))
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "LogMeal language must be an ISO 639-2/T code");
    }
}
