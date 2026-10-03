package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.LogMealConfig;
import com.nqt.nutelyt_be.config.LogMealProperties;
import com.nqt.nutelyt_be.constant.DataConfidence;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class LogMealServiceTest {
    private HttpServer server;

    @AfterEach
    void close() {
        if (server != null) server.stop(0);
    }

    @Test
    void analyzesImageAndMapsProviderNutrientsToInternalCodes() throws Exception {
        List<String> authorizations = new ArrayList<>();
        List<String> contentTypes = new ArrayList<>();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v2/image/segmentation/complete", exchange -> respond(exchange, authorizations, contentTypes, """
                {"imageId":77,"segmentation_results":[{"recognition_results":[{"name":"Grilled chicken"}]}]}
                """));
        server.createContext("/v2/nutrition/recipe/ingredients", exchange -> respond(exchange, authorizations, contentTypes, """
                {"foodName":["Grilled chicken"],"recipe_per_item":[{"recipe":[
                  {"name":"Chicken breast","weight":150},{"name":"Salt","weight":1.5}
                ]}]}
                """));
        server.createContext("/v2/nutrition/recipe/nutritionalInfo", exchange -> respond(exchange, authorizations, contentTypes, """
                {"nutritional_info":{"totalNutrients":{
                  "ENERC_KCAL":{"quantity":320,"unit":"kcal"},
                  "PROCNT":{"quantity":42,"unit":"g"},
                  "CHOCDF":{"quantity":10,"unit":"g"},
                  "FAT":{"quantity":12,"unit":"g"},
                  "SUGAR":{"quantity":2,"unit":"g"},
                  "NA":{"quantity":750,"unit":"mg"},
                  "FIBTG":{"quantity":3,"unit":"g"}
                }}}
                """));
        server.start();

        LogMealProperties properties = properties();
        var service = service(properties);
        var result = service.analyze(new MockMultipartFile("image", "meal.png", "image/png", new byte[]{1, 2, 3}));

        assertEquals(77, result.imageId());
        assertEquals("Grilled chicken", result.dishName());
        assertEquals(2, result.ingredients().size());
        assertEquals("g", result.ingredients().getFirst().unit());
        assertEquals("320", result.nutrients().get("ENERGY").amount().toPlainString());
        assertEquals("750", result.nutrients().get("SODIUM").amount().toPlainString());
        assertEquals(DataConfidence.ESTIMATED, result.nutrients().get("PROTEIN").confidence());
        assertEquals(List.of("Bearer test-token", "Bearer test-token", "Bearer test-token"), authorizations);
        assertTrue(contentTypes.getFirst().startsWith("multipart/form-data"));
        assertEquals("application/json", contentTypes.get(1));
        assertEquals("application/json", contentTypes.get(2));
    }

    @Test
    void confirmsRecognizedDishAndUserEditedIngredientAmountsBeforeReadingNutrition() throws Exception {
        List<String> authorizations = new ArrayList<>();
        List<String> contentTypes = new ArrayList<>();
        Map<String, String> requestBodies = new LinkedHashMap<>();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v2/image/segmentation/complete", exchange -> respond(exchange, authorizations,
                contentTypes, requestBodies, """
                        {"imageId":88,"segmentation_results":[{"food_item_position":1,
                          "recognition_results":[{"id":41,"name":"Chicken rice","prob":0.94}]}]}
                        """));
        server.createContext("/v2/image/confirm/dish", exchange -> respond(exchange, authorizations,
                contentTypes, requestBodies, "{}"));
        server.createContext("/v2/nutrition/recipe/ingredients", exchange -> respond(exchange, authorizations,
                contentTypes, requestBodies, """
                        {"foodName":["Chicken rice"],"recipe_per_item":[{"food_item_position":1,"recipe":[
                          {"id":71,"name":"Rice","weight":250,"unit":"g"},
                          {"id":72,"name":"Chicken","weight":100,"unit":"g"}
                        ]}]}
                        """));
        server.createContext("/v2/nutrition/confirm/ingredients", exchange -> respond(exchange, authorizations,
                contentTypes, requestBodies, "{}"));
        server.createContext("/v2/nutrition/recipe/nutritionalInfo", exchange -> respond(exchange, authorizations,
                contentTypes, requestBodies, """
                        {"nutritional_info":{"totalNutrients":{
                          "ENERC_KCAL":{"quantity":540,"unit":"kcal"},
                          "PROCNT":{"quantity":38,"unit":"g"}
                        }}}
                        """));
        server.start();

        var service = service(properties());
        var recognition = service.recognize(
                new MockMultipartFile("image", "meal.jpg", "image/jpeg", new byte[]{1, 2, 3}));
        var confirmed = service.confirmRecognizedDishes(recognition);
        var edited = List.of(
                new com.nqt.nutelyt_be.service.interfaces.ILogMeal.Ingredient(
                        "1:1", "1", 71L, null, "Rice", new BigDecimal("150"), "g"),
                new com.nqt.nutelyt_be.service.interfaces.ILogMeal.Ingredient(
                        "1:2", "1", 72L, null, "Chicken", new BigDecimal("120"), "g"));
        var result = service.analyzeConfirmedIngredients(confirmed, edited);

        assertEquals(88, recognition.imageId());
        assertEquals("Chicken rice", recognition.dishName());
        assertEquals(41, recognition.items().getFirst().candidates().getFirst().classId());
        assertEquals(2, confirmed.ingredients().size());
        assertEquals(71, confirmed.ingredients().getFirst().providerId());
        assertEquals(new BigDecimal("540"), result.nutrients().get("ENERGY").amount());
        var mapper = JsonMapper.builder().build();
        var dishConfirmation = mapper.readTree(requestBodies.get("/v2/image/confirm/dish"));
        assertEquals(41, dishConfirmation.path("confirmedClass").get(0).longValue());
        assertEquals(1, dishConfirmation.path("food_item_position").get(0).intValue());
        var ingredientConfirmation = mapper.readTree(requestBodies.get("/v2/nutrition/confirm/ingredients"));
        assertEquals(new BigDecimal("150"), ingredientConfirmation.path("ingredients_per_item")
                .path("1").get(0).path("ingredientAmount").decimalValue());
        assertEquals(71, ingredientConfirmation.path("ingredients_per_item")
                .path("1").get(0).path("ingredientId").longValue());
        assertEquals(5, authorizations.size());
        assertTrue(contentTypes.getFirst().startsWith("multipart/form-data"));
        assertTrue(contentTypes.stream().skip(1).allMatch("application/json"::equals));
    }

    @Test
    void rejectsMissingConfigurationAndUnsupportedImagesBeforeCallingProvider() {
        LogMealProperties properties = properties();
        properties.setEnabled(false);
        var service = service(properties);
        var image = new MockMultipartFile("image", "meal.gif", "image/gif", new byte[]{1});

        GlobalException notConfigured = assertThrows(GlobalException.class, () -> service.analyze(image));
        assertEquals(ErrorCode.SERVICE_UNAVAILABLE, notConfigured.getErrorCode());

        properties.setEnabled(true);
        GlobalException invalidImage = assertThrows(GlobalException.class, () -> service.analyze(image));
        assertEquals(ErrorCode.DATA_INVALID, invalidImage.getErrorCode());
    }

    private LogMealProperties properties() {
        LogMealProperties properties = new LogMealProperties();
        properties.setEnabled(true);
        properties.setApiToken("test-token");
        properties.setBaseUrl("http://localhost:" + (server == null ? 1 : server.getAddress().getPort()) + "/v2");
        properties.setTimeoutSeconds(2);
        return properties;
    }

    private LogMealService service(LogMealProperties properties) {
        return new LogMealService(properties, new LogMealConfig().logMealRestClient(properties));
    }

    private void respond(HttpExchange exchange, List<String> authorizations, List<String> contentTypes, String json)
            throws IOException {
        respond(exchange, authorizations, contentTypes, null, json);
    }

    private void respond(HttpExchange exchange, List<String> authorizations, List<String> contentTypes,
            Map<String, String> requestBodies, String json) throws IOException {
        authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
        contentTypes.add(exchange.getRequestHeaders().getFirst("Content-Type"));
        String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (requestBodies != null) requestBodies.put(exchange.getRequestURI().getPath(), requestBody);
        byte[] response = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }
}
