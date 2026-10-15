package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.config.AiNutritionProperties;
import com.nqt.nutelyt_be.config.SpringAiConfig;
import com.google.genai.Client;
import com.nqt.nutelyt_be.model.response.EatingOutDraftLocalization;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import tools.jackson.databind.json.JsonMapper;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class GeminiAiProviderTest {
    private HttpServer server;
    private AiNutritionProperties properties;
    private final JsonMapper json = JsonMapper.builder().build();
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> apiKey = new AtomicReference<>();
    private int status = 200;
    private String response;
    private long responseDelayMillis;
    private final List<Client> clients = new ArrayList<>();
    @BeforeEach void setup() throws Exception {
        properties = new AiNutritionProperties();
        properties.setEnabled(true); properties.setApiKey("test-secret"); properties.setModel("test-model");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1beta");
        response = json.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", "STOP",
                "content", Map.of("parts", List.of(Map.of("text", json.writeValueAsString(Map.of(
                        "summary", "Bạn có thể cân nhắc.", "suggestions", List.of(), "followUp", "", "changes", List.of()))))))),
                "modelVersion", "test-model", "usageMetadata", Map.of("totalTokenCount", 12)));
        server.createContext("/v1beta/models/test-model:generateContent", exchange -> {
            calls.incrementAndGet();
            apiKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (responseDelayMillis > 0) {
                try { Thread.sleep(responseDelayMillis); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes); exchange.close();
        });
        server.start();
    }
    @AfterEach void close() {
        clients.forEach(Client::close);
        server.stop(0);
    }

    private GeminiAiProvider provider() {
        var beans = new DefaultListableBeanFactory();
        if (!properties.getApiKey().isBlank()) {
            var config = new SpringAiConfig();
            var client = config.geminiClient(properties);
            clients.add(client);
            beans.registerSingleton("chatModel", config.geminiChatModel(client, properties));
        }
        return new GeminiAiProvider(properties, json, beans.getBeanProvider(ChatModel.class));
    }

    private String completed(String text) {
        return json.writeValueAsString(Map.of("modelVersion", "test-model", "candidates", List.of(Map.of(
                "finishReason", "STOP", "content", Map.of("parts", List.of(Map.of("text", text)))))));
    }
    @Test void sendsGeminiStructuredSchemaAndParsesValidatedJson() {
        var draft = provider().generate("system", "{\"nutrition\":{}}");
        assertEquals("Bạn có thể cân nhắc.", draft.summary());
        assertEquals(12, draft.tokenCount());
        assertEquals("test-secret", apiKey.get());
        var body = json.readTree(requestBody.get());
        assertEquals("application/json", body.path("generationConfig").path("responseMimeType").asText());
        var schema = body.path("generationConfig").path("responseJsonSchema");
        assertTrue(schema.has("required"));
        var schemaProperties = schema.path("properties");
        assertFalse(schemaProperties.path("summary").has("maxLength"));
        assertFalse(schemaProperties.path("suggestions").path("items").has("maxLength"));
        assertFalse(schemaProperties.path("followUp").has("maxLength"));
        assertFalse(schemaProperties.path("changes").has("maxItems"));
        var changeProperties = schemaProperties.path("changes").path("items").path("properties");
        assertFalse(changeProperties.path("ingredientId").has("maxLength"));
        assertFalse(changeProperties.path("quantity").has("minimum"));
        assertFalse(changeProperties.path("quantity").has("maximum"));
        assertEquals(3, schemaProperties.path("suggestions").path("maxItems").asInt());
        assertEquals("system", body.path("systemInstruction").path("parts").path(0).path("text").asText());
        assertEquals("{\"nutrition\":{}}", body.path("contents").path(0).path("parts").path(0).path("text").asText());
        assertFalse(requestBody.get().contains("test-secret"));
    }

    @Test void localizesEatingOutDraftWithItsDedicatedStrictSchema() {
        response = completed(json.writeValueAsString(Map.of(
                "dishName", "Cơm gà",
                "ingredients", List.of(
                        Map.of("key", "1:1", "name", "Cơm"),
                        Map.of("key", "1:2", "name", "Thịt gà")))));

        EatingOutDraftLocalization localized = provider().localizeEatingOutDraft("localizer", "{}");

        assertEquals("Cơm gà", localized.dishName());
        assertEquals("Thịt gà", localized.ingredients().get(1).name());
        var schema = json.readTree(requestBody.get()).path("generationConfig").path("responseJsonSchema");
        assertTrue(schema.path("required").toString().contains("dishName"));
        assertTrue(schema.path("required").toString().contains("ingredients"));
        assertEquals(100, schema.path("properties").path("ingredients").path("maxItems").asInt());
        assertEquals("localizer", json.readTree(requestBody.get()).path("systemInstruction")
                .path("parts").path(0).path("text").asText());
    }
    @Test void transientFailuresRetryBoundedlyAndOpenCircuit() {
        status = 503; response = "{}";
        properties.setRetries(1); properties.setCircuitFailureThreshold(1);
        var provider = provider();
        assertThrows(GeminiAiProvider.AiUnavailable.class, () -> provider.generate("system", "{}"));
        assertEquals(2, calls.get());
        assertEquals("CIRCUIT_OPEN", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider.generate("system", "{}")).getMessage());
        assertEquals(2, calls.get());
    }
    @Test void invalidJsonOrTruncatedOutputIsNeverAccepted() {
        response = completed("{}").replace("STOP", "MAX_TOKENS");
        assertEquals("INCOMPLETE_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
        response = completed("not json");
        assertEquals("INVALID_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
    }
    @Test void missingConfigurationDoesNotCallTheNetwork() {
        properties.setApiKey("");
        assertEquals("NOT_CONFIGURED", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
        assertEquals(0, calls.get());
    }
    @Test void oversizedResponsesAreRejectedWithoutRetrying() {
        response = completed("x".repeat(100_001));
        assertEquals("OVERSIZED_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
        assertEquals(1, calls.get());
    }
    @Test void clientErrorsDoNotRetry() {
        status = 401;
        response = "{}";
        assertEquals("HTTP_401", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
        assertEquals(1, calls.get());
    }
    @Test void invalidStructuredChangesAreRejected() {
        for (String draft : List.of("null",
                "{\"summary\":\"Có thể cân nhắc.\",\"suggestions\":[],\"followUp\":\"\",\"changes\":[{\"ingredientId\":\"known\",\"quantity\":-1}]}",
                "{\"summary\":\"Có thể cân nhắc.\",\"suggestions\":[],\"followUp\":\"\",\"changes\":[{\"ingredientId\":\" \",\"quantity\":1}]}")) {
            response = completed(draft);
            assertEquals("INVALID_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                    () -> provider().generate("system", "{}")).getMessage());
        }
        assertEquals(3, calls.get());
    }

    @Test void tooManyStructuredChangesAreRejectedAfterParsing() {
        List<Map<String, Object>> changes = new ArrayList<>();
        for (int index = 0; index <= 100; index++) {
            changes.add(Map.of("ingredientId", "ingredient-" + index, "quantity", 1));
        }
        response = completed(json.writeValueAsString(Map.of(
                "summary", "Có thể cân nhắc.",
                "suggestions", List.of(),
                "followUp", "",
                "changes", changes)));

        assertEquals("INVALID_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
        assertEquals(1, calls.get());
    }

    @Test void textLengthLimitsAreEnforcedLocallyWithoutProviderSchemaBounds() {
        for (String field : List.of("summary", "suggestions", "followUp")) {
            int limit = field.equals("summary") ? 3000 : 1000;
            Map<String, Object> draft = new HashMap<>(Map.of(
                    "summary", "Có thể cân nhắc.", "suggestions", List.of(),
                    "followUp", "", "changes", List.of()));
            String text = "a".repeat(limit);
            draft.put(field, field.equals("suggestions") ? List.of(text) : text);
            response = completed(json.writeValueAsString(draft));
            var provider = provider();
            assertNotNull(provider.generate("system", "{}"));

            draft.put(field, field.equals("suggestions") ? List.of(text + "a") : text + "a");
            response = completed(json.writeValueAsString(draft));
            assertEquals("INVALID_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                    () -> provider.generate("system", "{}")).getMessage());
        }
        assertEquals(6, calls.get());
    }

    @Test void rateLimitRetriesOnceThroughAllSdkLayers() {
        status = 429; response = "{}";
        assertEquals("HTTP_429", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
        assertEquals(2, calls.get());
    }

    @Test void joinsOutputPartsAndIgnoresThoughts() {
        String draft = "{\"summary\":\"Có thể cân nhắc.\",\"suggestions\":[],\"followUp\":\"\",\"changes\":[]}";
        response = json.writeValueAsString(Map.of("modelVersion", "test-model", "candidates", List.of(Map.of(
                "finishReason", "STOP", "content", Map.of("parts", List.of(
                        Map.of("thought", true, "text", "private reasoning"),
                        Map.of("text", draft.substring(0, 30)), Map.of("text", draft.substring(30))))))));
        assertEquals("Có thể cân nhắc.", provider().generate("system", "{}").summary());
    }

    @Test void sdkHonorsConfiguredTimeoutWithoutRetryingWhenDisabled() {
        properties.setTimeoutSeconds(1);
        properties.setRetries(0);
        responseDelayMillis = 2000;
        assertEquals("TRANSPORT_ERROR", assertThrows(GeminiAiProvider.AiUnavailable.class,
                () -> provider().generate("system", "{}")).getMessage());
        assertEquals(1, calls.get());
    }

    @Test void rejectsCoercedTypesExtraFieldsDuplicateKeysAndTrailingJson() {
        String valid = "{\"summary\":\"Có thể cân nhắc.\",\"suggestions\":[],\"followUp\":\"\",\"changes\":[]}";
        for (String invalid : List.of(
                valid.replace("\"Có thể cân nhắc.\"", "true"),
                valid.replace("\"suggestions\":[]", "\"suggestions\":[true]"),
                valid.replace("\"changes\":[]", "\"changes\":[{\"ingredientId\":\"known\",\"quantity\":\"1\"}]"),
                valid.replace("\"changes\":[]", "\"changes\":[],\"calories\":123"),
                valid.replace("\"changes\":[]", "\"changes\":[],\"summary\":\"Khác\""),
                valid + " {}")) {
            response = completed(invalid);
            assertEquals("INVALID_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                    () -> provider().generate("system", "{}")).getMessage());
        }
        assertEquals(6, calls.get());
    }

    @Test void rejectsUnboundedAndOverPreciseQuantitiesBeforeReturningDraft() {
        for (String quantity : List.of("1000001", "0.00001", "1.00000000000000001")) {
            response = completed("{\"summary\":\"Có thể cân nhắc.\",\"suggestions\":[],\"followUp\":\"\","
                    + "\"changes\":[{\"ingredientId\":\"" + UUID.randomUUID() + "\",\"quantity\":" + quantity + "}]}");
            assertEquals("INVALID_OUTPUT", assertThrows(GeminiAiProvider.AiUnavailable.class,
                    () -> provider().generate("system", "{}")).getMessage());
        }
        assertEquals(3, calls.get());
    }
}
