package com.nqt.nutelyt_be.config;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "app.ai", name = "enabled", havingValue = "true")
public class SpringAiConfig {

    @Bean(destroyMethod = "close")
    @Lazy
    public Client geminiClient(AiNutritionProperties properties) {
        String baseUrl = properties.getBaseUrl().replaceAll("/+$", "");
        String apiVersion = "v1beta";
        int lastSlash = baseUrl.lastIndexOf('/');
        String lastSegment = baseUrl.substring(lastSlash + 1);
        if (lastSegment.matches("v\\d+(?:(?:alpha|beta)\\d*)?")) {
            apiVersion = lastSegment;
            baseUrl = baseUrl.substring(0, lastSlash);
        }

        return Client.builder()
                .apiKey(properties.getApiKey())
                .vertexAI(false)
                .httpOptions(HttpOptions.builder()
                        .baseUrl(baseUrl)
                        .apiVersion(apiVersion)
                        .timeout(properties.getTimeoutSeconds() * 1000)
                        // An empty status list also avoids SDK backoff after its last attempt.
                        .retryOptions(HttpRetryOptions.builder().attempts(1).httpStatusCodes(List.of()).build())
                        .build())
                .build();
    }

    @Bean
    @Lazy
    public GoogleGenAiChatModel geminiChatModel(Client geminiClient, AiNutritionProperties properties) {
        // GeminiAiProvider owns retries and the circuit state for the entire request.
        return GoogleGenAiChatModel.builder()
                .genAiClient(geminiClient)
                .options(GoogleGenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(0.2)
                        .maxOutputTokens(properties.getMaxOutputTokens())
                        .responseMimeType("application/json")
                        .build())
                .retryTemplate(new RetryTemplate(RetryPolicy.withMaxRetries(0)))
                .build();
    }
}
