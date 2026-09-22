package com.nqt.nutelyt_be.config;

import com.google.genai.Client;
import com.nqt.nutelyt_be.service.implement.GeminiAiProvider;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.model.chat.client.autoconfigure.ChatClientAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiChatAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;

import static org.junit.jupiter.api.Assertions.*;

class SpringAiConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(context -> {
                try {
                    new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"))
                            .forEach(source -> context.getEnvironment().getPropertySources().addLast(source));
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            })
            .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class,
                    ToolCallingAutoConfiguration.class, GoogleGenAiChatAutoConfiguration.class,
                    ChatClientAutoConfiguration.class))
            .withUserConfiguration(AiNutritionProperties.class, SpringAiConfig.class, GeminiAiProvider.class)
            .withBean(ObjectMapper.class, () -> JsonMapper.builder().build())
            .withPropertyValues("GEMINI_ENABLED=false", "GEMINI_API_KEY=", "GEMINI_MODEL=");

    @Test
    void disabledAiStartsWithoutCredentialsAndKeepsFallback() {
        runner.run(context -> {
            assertNull(context.getStartupFailure());
            assertEquals("none", context.getEnvironment().getProperty("spring.ai.model.chat"));
            assertFalse(context.containsBean("geminiClient"));
            assertFalse(context.containsBean("geminiChatModel"));
            assertFalse(context.containsBean("googleGenAiClient"));
            assertFalse(context.containsBean("googleGenAiChatModel"));
            var unavailable = assertThrows(GeminiAiProvider.AiUnavailable.class,
                    () -> context.getBean(GeminiAiProvider.class).generate("system", "{}"));
            assertEquals("NOT_CONFIGURED", unavailable.getMessage());
        });
    }

    @Test
    void enabledAiWithoutKeyStartsLazilyAndKeepsFallback() {
        runner.withPropertyValues("GEMINI_ENABLED=true", "GEMINI_MODEL=test-model").run(context -> {
            assertNull(context.getStartupFailure());
            var beans = context.getSourceApplicationContext().getBeanFactory();
            assertTrue(beans.containsBeanDefinition("geminiClient"));
            assertTrue(beans.containsBeanDefinition("geminiChatModel"));
            assertFalse(beans.containsSingleton("geminiClient"));
            assertFalse(beans.containsSingleton("geminiChatModel"));
            assertFalse(context.containsBean("googleGenAiChatModel"));

            var unavailable = assertThrows(GeminiAiProvider.AiUnavailable.class,
                    () -> context.getBean(GeminiAiProvider.class).generate("system", "{}"));
            assertEquals("NOT_CONFIGURED", unavailable.getMessage());
            assertFalse(beans.containsSingleton("geminiClient"));
            assertFalse(beans.containsSingleton("geminiChatModel"));
        });
    }

    @Test
    void configuredAiCreatesTheModelOnlyWhenRequestedByTheChatClient() {
        runner.withPropertyValues("GEMINI_ENABLED=true", "GEMINI_API_KEY=test-key",
                "GEMINI_MODEL=test-model", "GEMINI_BASE_URL=http://127.0.0.1:1/v1beta/")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var beans = context.getSourceApplicationContext().getBeanFactory();
                    assertFalse(beans.containsSingleton("geminiClient"));
                    assertFalse(beans.containsSingleton("geminiChatModel"));

                    assertNotNull(context.getBean(ChatClient.Builder.class));
                    var model = assertInstanceOf(GoogleGenAiChatModel.class, context.getBean(ChatModel.class));
                    assertEquals("test-model", model.getOptions().getModel());
                    assertEquals("application/json", model.getOptions().getResponseMimeType());
                    assertNotNull(context.getBean(Client.class));
                    assertTrue(beans.containsSingleton("geminiClient"));
                    assertTrue(beans.containsSingleton("geminiChatModel"));
                    assertFalse(context.containsBean("googleGenAiChatModel"));
                });
    }
}
