package com.nqt.nutelyt_be.service.implement;

import com.google.genai.errors.ApiException;
import com.nqt.nutelyt_be.config.AiNutritionProperties;
import com.nqt.nutelyt_be.model.response.AiDraft;
import com.nqt.nutelyt_be.model.response.EatingOutDraftLocalization;
import com.nqt.nutelyt_be.service.interfaces.IAiProvider;
import com.nqt.nutelyt_be.utils.AiDraftValidator;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class GeminiAiProvider implements IAiProvider {
    private static final int MAX_OUTPUT_BYTES = 100_000;
    private final AiNutritionProperties properties;
    private final ObjectMapper mapper;
    private final ObjectProvider<ChatModel> chatModels;
    private final String aiDraftSchema;
    private final String eatingOutDraftSchema;
    private final AtomicInteger failures = new AtomicInteger();
    private final AtomicLong openUntil = new AtomicLong();

    public GeminiAiProvider(AiNutritionProperties properties, ObjectMapper mapper,
                            ObjectProvider<ChatModel> chatModels) {
        this.properties = properties;
        this.mapper = mapper;
        this.chatModels = chatModels;
        // Large nested bounds can exceed Gemini's schema constraint limit; enforce them in AiDraftValidator.
        this.aiDraftSchema = mapper.writeValueAsString(Map.of("type", "object", "additionalProperties", false,
                "required", List.of("summary", "suggestions", "followUp", "changes"),
                "properties", Map.of(
                        "summary", Map.of("type", "string"),
                        "suggestions", Map.of("type", "array", "maxItems", AiDraftValidator.MAX_SUGGESTIONS,
                                "items", Map.of("type", "string")),
                        "followUp", Map.of("type", "string"),
                        "changes", Map.of("type", "array", "items", Map.of(
                                "type", "object", "additionalProperties", false,
                                "required", List.of("ingredientId", "quantity"),
                                "properties", Map.of("ingredientId", Map.of("type", "string"),
                                        "quantity", Map.of("type", "number")))))));
        this.eatingOutDraftSchema = mapper.writeValueAsString(Map.of(
                "type", "object", "additionalProperties", false,
                "required", List.of("dishName", "ingredients"),
                "properties", Map.of(
                        "dishName", Map.of("type", "string"),
                        "ingredients", Map.of("type", "array", "maxItems", 100,
                                "items", Map.of(
                                        "type", "object", "additionalProperties", false,
                                        "required", List.of("key", "name"),
                                        "properties", Map.of(
                                                "key", Map.of("type", "string"),
                                                "name", Map.of("type", "string")))))));
    }

    @Override public String model() { return properties.getModel(); }

    @Override
    public AiDraft generate(String systemPrompt, String contextJson) {
        Generated<AiDraft> generated = execute(systemPrompt, contextJson, aiDraftSchema, this::parseDraft);
        AiDraft draft = generated.value();
        return new AiDraft(draft.summary(), draft.suggestions(), draft.followUp(), draft.changes(), generated.tokens());
    }

    @Override
    public EatingOutDraftLocalization localizeEatingOutDraft(String systemPrompt, String contextJson) {
        Generated<EatingOutDraftLocalization> generated = execute(systemPrompt, contextJson, eatingOutDraftSchema,
                this::parseEatingOutDraft);
        return new EatingOutDraftLocalization(generated.value().dishName(), generated.value().ingredients(),
                generated.tokens());
    }

    private <T> Generated<T> execute(String systemPrompt, String contextJson, String schema, OutputParser<T> parser) {
        if (!properties.isEnabled() || properties.getApiKey().isBlank() || model().isBlank())
            throw new AiUnavailable("NOT_CONFIGURED");
        if (System.currentTimeMillis() < openUntil.get()) throw new AiUnavailable("CIRCUIT_OPEN");
        if (!model().matches("[A-Za-z0-9._-]+")) throw new AiUnavailable("INVALID_MODEL");

        var options = GoogleGenAiChatOptions.builder().model(model()).temperature(0.2)
                .candidateCount(1).includeThoughts(false)
                .responseMimeType("application/json").responseSchema(schema)
                .maxOutputTokens(properties.getMaxOutputTokens()).build();
        var prompt = new Prompt(List.of(new SystemMessage(systemPrompt), new UserMessage(contextJson)), options);
        String failure = "PROVIDER_ERROR";
        for (int attempt = 0; attempt <= properties.getRetries(); attempt++) {
            try {
                ChatModel chatModel = chatModels.getIfAvailable();
                if (chatModel == null) throw new AiUnavailable("NOT_CONFIGURED");
                ChatResponse response = chatModel.call(prompt);
                T value = parser.parse(outputText(response));
                failures.set(0);
                openUntil.set(0);
                Integer tokens = response.getMetadata().getUsage() == null ? null
                        : response.getMetadata().getUsage().getTotalTokens();
                return new Generated<>(value, tokens);
            } catch (AiUnavailable invalid) {
                failure = invalid.getMessage();
                break;
            } catch (JacksonException invalid) {
                failure = "INVALID_OUTPUT";
                break;
            } catch (RuntimeException error) {
                if (Thread.currentThread().isInterrupted() || cause(error, InterruptedException.class) != null) {
                    Thread.currentThread().interrupt();
                    throw new AiUnavailable("INTERRUPTED");
                }
                ApiException apiError = cause(error, ApiException.class);
                if (apiError != null) {
                    failure = "HTTP_" + apiError.code();
                    if (apiError.code() != 429 && apiError.code() < 500) break;
                } else if (cause(error, IOException.class) != null) {
                    failure = "TRANSPORT_ERROR";
                } else {
                    failure = "PROVIDER_ERROR";
                    break;
                }
            }
        }
        if (failures.incrementAndGet() >= properties.getCircuitFailureThreshold())
            openUntil.set(System.currentTimeMillis() + properties.getCircuitOpenSeconds() * 1000L);
        throw new AiUnavailable(failure);
    }

    private AiDraft parseDraft(String output) {
        JsonNode draft = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
                DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).readTree(output);
        // Do not let Jackson coerce invented facts or quoted quantities into the structured contract.
        if (draft == null || !draft.isObject() || draft.size() != 4
                || !draft.path("summary").isString() || !draft.path("followUp").isString()
                || !draft.path("suggestions").isArray() || !draft.path("changes").isArray())
            throw new AiUnavailable("INVALID_OUTPUT");
        for (JsonNode suggestion : draft.path("suggestions"))
            if (!suggestion.isString()) throw new AiUnavailable("INVALID_OUTPUT");
        for (JsonNode change : draft.path("changes"))
            if (!change.isObject() || change.size() != 2 || !change.path("ingredientId").isString()
                    || !change.path("quantity").isNumber())
                throw new AiUnavailable("INVALID_OUTPUT");
        AiDraft result = mapper.treeToValue(draft, AiDraft.class);
        if (!AiDraftValidator.isValid(result)) throw new AiUnavailable("INVALID_OUTPUT");
        return result;
    }

    private EatingOutDraftLocalization parseEatingOutDraft(String output) {
        JsonNode draft = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(output);
        if (draft == null || !draft.isObject() || draft.size() != 2 || !draft.path("dishName").isString()
                || !draft.path("ingredients").isArray())
            throw new AiUnavailable("INVALID_OUTPUT");
        for (JsonNode ingredient : draft.path("ingredients")) {
            if (!ingredient.isObject() || ingredient.size() != 2 || !ingredient.path("key").isString()
                    || !ingredient.path("name").isString())
                throw new AiUnavailable("INVALID_OUTPUT");
        }
        return mapper.treeToValue(draft, EatingOutDraftLocalization.class);
    }

    private String outputText(ChatResponse response) {
        if (response == null || response.getResults().isEmpty()) throw new AiUnavailable("INCOMPLETE_OUTPUT");
        var json = new StringBuilder();
        int bytes = 0;
        // Spring AI exposes individual Gemini parts as generations, including thoughts.
        for (var generation : response.getResults()) {
            if (!"STOP".equals(generation.getMetadata().getFinishReason()))
                throw new AiUnavailable("INCOMPLETE_OUTPUT");
            var output = generation.getOutput();
            if (Boolean.TRUE.equals(output.getMetadata().get("isThought"))) continue;
            if (output.hasToolCalls()) throw new AiUnavailable("INVALID_OUTPUT");
            String text = output.getText();
            if (text == null) continue;
            bytes += text.getBytes(StandardCharsets.UTF_8).length;
            if (bytes > MAX_OUTPUT_BYTES) throw new AiUnavailable("OVERSIZED_OUTPUT");
            json.append(text);
        }
        if (json.isEmpty()) throw new AiUnavailable("INCOMPLETE_OUTPUT");
        return json.toString();
    }

    private <T extends Throwable> T cause(Throwable error, Class<T> type) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (type.isInstance(current)) return type.cast(current);
            if (current.getCause() == current) break;
        }
        return null;
    }

    private record Generated<T>(T value, Integer tokens) {
    }

    @FunctionalInterface
    private interface OutputParser<T> {
        T parse(String output);
    }

    public static class AiUnavailable extends RuntimeException {
        public AiUnavailable(String code) { super(code); }
    }
}
