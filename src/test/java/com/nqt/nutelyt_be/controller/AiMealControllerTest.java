package com.nqt.nutelyt_be.controller;
import com.nqt.nutelyt_be.service.interfaces.*;
import com.nqt.nutelyt_be.constant.AiStatus;
import com.nqt.nutelyt_be.model.response.WeeklyInsightResponse;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import java.time.Instant;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AiMealControllerTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    @TestConfiguration
    @Import({FoodRecipeControllerTest.Config.class, AiConversationController.class, FoodAnalysisController.class,
            MealLogController.class, MealRecommendationController.class, RecipeAdjustmentController.class})
    static class Config {
        @Bean IFoodAnalysis analyses() { return mock(IFoodAnalysis.class); }
        @Bean IMealLog meals() { return mock(IMealLog.class); }
        @Bean IAiConversation conversations() { return mock(IAiConversation.class); }
        @Bean IMealRecommendation recommendations() { return mock(IMealRecommendation.class); }
        @Bean IRecipeAdjustment adjustments() { return mock(IRecipeAdjustment.class); }
    }
    @BeforeEach void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext()); context.register(Config.class); context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }
    @AfterEach void close() { context.close(); }

    @Test void routesRequireAuthenticationAndTheCorrectRole() throws Exception {
        String id = UUID.randomUUID().toString();
        for (String route : List.of("/api/ai/conversations", "/api/meal-analysis", "/api/meal-logs", "/api/meal-recommendations",
                "/api/meal-analysis/eating-out/image", "/api/meal-analysis/eating-out/recognitions",
                "/api/meal-analysis/eating-out/recognitions/" + id + "/confirm",
                "/api/meal-analysis/eating-out/recognitions/" + id + "/analysis",
                "/api/meal-analysis/eating-out/recognitions/" + id + "/consume",
                "/api/ai/conversations/" + id + "/messages", "/api/meal-analysis/" + id + "/adjust-recipe",
                "/api/meal-analysis/" + id + "/eating-out-guidance", "/api/meal-analysis/" + id + "/decision")) {
            mvc.perform(post(route).contentType("application/json").content("{}")).andExpect(status().isUnauthorized());
        }
        for (String route : List.of("/api/dashboard", "/api/analysis-history", "/api/meal-logs", "/api/meal-analysis/" + id,
                "/api/ai/conversations", "/api/ai/conversations/" + id + "/messages", "/api/recipe-adjustments/" + id)) {
            mvc.perform(get(route).header("Authorization", "Bearer other")).andExpect(status().isForbidden());
            mvc.perform(get(route).header("Authorization", "Bearer client")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }

    @Test void invalidInputsAreRejectedBeforeCallingServices() throws Exception {
        for (String route : List.of("/api/meal-analysis", "/api/meal-logs", "/api/meal-recommendations",
                "/api/ai/conversations/" + UUID.randomUUID() + "/messages")) {
            mvc.perform(post(route).header("Authorization", "Bearer client").contentType("application/json").content("{}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        mvc.perform(get("/api/dashboard?days=32").header("Authorization", "Bearer client")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/analysis-history?size=101").header("Authorization", "Bearer client")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/meal-analysis").header("Authorization", "Bearer client").contentType("application/json")
                .content("{\"eatingContext\":\"HOME_CUSTOM\",\"servingAmount\":1}")).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/meal-analysis/eating-out/image").header("Authorization", "Bearer client"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(multipart("/api/meal-analysis/eating-out/recognitions").header("Authorization", "Bearer client"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + UUID.randomUUID() + "/analysis")
                        .header("Authorization", "Bearer client").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + UUID.randomUUID() + "/consume")
                        .header("Authorization", "Bearer client").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(context.getBean(IFoodAnalysis.class), context.getBean(IMealLog.class),
                context.getBean(IMealRecommendation.class), context.getBean(IRecipeAdjustment.class), context.getBean(IAiConversation.class));
    }

    @Test void dashboardAcceptsAValidatedDayRangeAndPassesItToTheService() throws Exception {
        mvc.perform(get("/api/dashboard?days=14").header("Authorization", "Bearer client"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        UUID userId = UUID.fromString(context.getBean(JwtDecoder.class).decode("client").getSubject());
        verify(context.getBean(IMealLog.class)).dashboard(userId, 14);

        when(context.getBean(IMealLog.class).weeklyInsight(userId, 7)).thenReturn(
                new WeeklyInsightResponse(AiStatus.UNAVAILABLE, null, List.of(),
                        "weekly-dashboard-v1", java.time.Instant.now()));
        mvc.perform(get("/api/dashboard/weekly-insight").header("Authorization", "Bearer client"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("weekly insight unavailable"))
                .andExpect(jsonPath("$.result.status").value("UNAVAILABLE"));
    }

    @Test void writeRoutesRejectAnUnrelatedRoleBeforeCallingServices() throws Exception {
        String id = UUID.randomUUID().toString();
        Map<String, String> requests = Map.of(
                "/api/ai/conversations", "{}",
                "/api/meal-analysis", "{\"eatingContext\":\"HOME_CUSTOM\",\"recipeId\":\"" + id + "\",\"servingAmount\":1}",
                "/api/meal-logs", "{\"analysisId\":\"" + id + "\",\"clientRequestId\":\"" + id
                        + "\",\"servingAmount\":1,\"mealType\":\"DINNER\",\"consumedAt\":\"2026-01-01T00:00:00Z\"}",
                "/api/meal-recommendations", "{\"eatingContext\":\"HOME_RECOMMENDATION\",\"recommendationInputMode\":\"AI_AUTO\",\"limit\":3}",
                "/api/ai/conversations/" + id + "/messages", "{\"content\":\"Dinner ideas\"}",
                "/api/meal-analysis/" + id + "/adjust-recipe", "{}",
                "/api/meal-analysis/" + id + "/eating-out-guidance", "{}",
                "/api/meal-analysis/" + id + "/decision", "{\"decision\":\"NOT_EAT\"}");
        for (var request : requests.entrySet()) {
            mvc.perform(post(request.getKey()).header("Authorization", "Bearer other")
                            .contentType("application/json").content(request.getValue()))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        }
        mvc.perform(multipart("/api/meal-analysis/eating-out/image")
                        .file(new MockMultipartFile("image", "meal.jpg", "image/jpeg", new byte[]{1}))
                        .header("Authorization", "Bearer other"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(multipart("/api/meal-analysis/eating-out/recognitions")
                        .file(new MockMultipartFile("image", "meal.jpg", "image/jpeg", new byte[]{1}))
                        .header("Authorization", "Bearer other"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + id + "/confirm")
                        .header("Authorization", "Bearer other"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + id + "/analysis")
                        .header("Authorization", "Bearer other").contentType("application/json")
                        .content("{\"ingredients\":[{\"key\":\"1:1\",\"amount\":100}]}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + id + "/consume")
                        .header("Authorization", "Bearer other").contentType("application/json")
                        .content("{\"ingredients\":[{\"key\":\"1:1\",\"amount\":100}],\"clientRequestId\":\""
                                + id + "\",\"mealType\":\"DINNER\",\"consumedAt\":\"2026-01-01T00:00:00Z\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(context.getBean(IFoodAnalysis.class), context.getBean(IMealLog.class),
                context.getBean(IMealRecommendation.class), context.getBean(IRecipeAdjustment.class), context.getBean(IAiConversation.class));
    }

    @Test void measuredFoodRequiresOneSelectorAndACompleteValidPortion() throws Exception {
        String foodId = UUID.randomUUID().toString();
        String unitId = UUID.randomUUID().toString();
        String base = "{\"eatingContext\":\"HOME_CUSTOM\",\"servingAmount\":1,";
        for (String selection : List.of(
                "\"foodId\":\"" + foodId + "\"",
                "\"foodId\":\"" + foodId + "\",\"quantity\":100",
                "\"foodId\":\"" + foodId + "\",\"unitId\":\"" + unitId + "\"",
                "\"foodId\":\"" + foodId + "\",\"quantity\":0,\"unitId\":\"" + unitId + "\"",
                "\"foodId\":\"" + foodId + "\",\"quantity\":1000001,\"unitId\":\"" + unitId + "\"",
                "\"foodId\":\"" + foodId + "\",\"quantity\":0.00001,\"unitId\":\"" + unitId + "\"",
                "\"recipeId\":\"" + foodId + "\",\"quantity\":100,\"unitId\":\"" + unitId + "\"",
                "\"recipeId\":\"" + foodId + "\",\"dishName\":\"Soup\"",
                "\"recipeId\":\"" + foodId + "\",\"foodId\":\"" + foodId + "\",\"quantity\":100,\"unitId\":\"" + unitId + "\"")) {
            mvc.perform(post("/api/meal-analysis").header("Authorization", "Bearer client")
                            .contentType("application/json").content(base + selection + "}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        verifyNoInteractions(context.getBean(IFoodAnalysis.class));
        mvc.perform(post("/api/meal-analysis").header("Authorization", "Bearer client")
                        .contentType("application/json").content(base + "\"foodId\":\"" + foodId
                                + "\",\"quantity\":100,\"unitId\":\"" + unitId + "\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));
        UUID userId = UUID.fromString(context.getBean(JwtDecoder.class).decode("client").getSubject());
        verify(context.getBean(IFoodAnalysis.class)).analyze(eq(userId), argThat(request ->
                UUID.fromString(foodId).equals(request.foodId()) && UUID.fromString(unitId).equals(request.unitId())
                        && request.quantity().compareTo(new java.math.BigDecimal("100")) == 0));
    }

    @Test void recommendationIngredientsMustIdentifyAFoodOrProvideAName() throws Exception {
        String base = "{\"eatingContext\":\"HOME_RECOMMENDATION\",\"recommendationInputMode\":\"BY_INGREDIENTS\",\"limit\":3,\"ingredients\":[";
        for (String ingredient : List.of("null", "{}", "{\"name\":\"   \"}")) {
            mvc.perform(post("/api/meal-recommendations").header("Authorization", "Bearer client")
                            .contentType("application/json").content(base + ingredient + "]}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        verifyNoInteractions(context.getBean(IMealRecommendation.class));
        for (String ingredient : List.of("{\"foodId\":\"" + UUID.randomUUID() + "\"}", "{\"name\":\"beans\"}")) {
            mvc.perform(post("/api/meal-recommendations").header("Authorization", "Bearer client")
                            .contentType("application/json").content(base + ingredient + "]}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        }
        UUID userId = UUID.fromString(context.getBean(JwtDecoder.class).decode("client").getSubject());
        verify(context.getBean(IMealRecommendation.class), times(2)).recommend(eq(userId), any());
    }

    @Test void malformedAuthenticatedSubjectReturnsUnauthorizedBeforeServices() throws Exception {
        when(context.getBean(JwtDecoder.class).decode("malformed-subject")).thenReturn(
                Jwt.withTokenValue("malformed-subject").header("alg", "HS512").subject("not-a-uuid").claim("role", "CLIENT").build());
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer malformed-subject"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(context.getBean(IMealLog.class));
    }

    @Test void validAnalysisAndConversationRequestsUseApiWrapper() throws Exception {
        mvc.perform(post("/api/meal-analysis").header("Authorization", "Bearer client").contentType("application/json")
                .content("{\"eatingContext\":\"HOME_CUSTOM\",\"recipeId\":\"" + UUID.randomUUID() + "\",\"servingAmount\":1}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));
        mvc.perform(post("/api/ai/conversations").header("Authorization", "Bearer admin").contentType("application/json")
                .content("{\"title\":\"Bữa tối\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));
    }

    @Test void eatingOutImageUsesMultipartDtoAndAuthenticatedUser() throws Exception {
        var image = new MockMultipartFile("image", "meal.jpg", "image/jpeg", new byte[]{1, 2});

        mvc.perform(multipart("/api/meal-analysis/eating-out/image").file(image)
                        .param("servingAmount", "1.5").header("Authorization", "Bearer client"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));

        UUID userId = UUID.fromString(context.getBean(JwtDecoder.class).decode("client").getSubject());
        verify(context.getBean(IFoodAnalysis.class)).analyzeEatingOutImage(eq(userId), argThat(request ->
                request.getImage() != null && request.getServingAmount().compareTo(new java.math.BigDecimal("1.5")) == 0));
    }

    @Test void eatingOutConfirmationFlowRoutesThroughAuthenticatedUser() throws Exception {
        UUID draftId = UUID.randomUUID();
        var image = new MockMultipartFile("image", "meal.jpg", "image/jpeg", new byte[]{1, 2});

        mvc.perform(multipart("/api/meal-analysis/eating-out/recognitions").file(image)
                        .header("Authorization", "Bearer client"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + draftId + "/confirm")
                        .header("Authorization", "Bearer client"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + draftId + "/analysis")
                        .header("Authorization", "Bearer client").contentType("application/json")
                        .content("{\"ingredients\":[{\"key\":\"1:1\",\"amount\":150}]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));

        UUID consumedDraftId = UUID.randomUUID();
        UUID clientRequestId = UUID.randomUUID();
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + consumedDraftId + "/consume")
                        .header("Authorization", "Bearer client").contentType("application/json")
                        .content("{\"dishName\":\"Chicken rice\",\"ingredients\":[{\"key\":\"1:1\","
                                + "\"name\":\"brown rice\",\"amount\":150}],\"clientRequestId\":\""
                                + clientRequestId + "\",\"mealType\":\"DINNER\","
                                + "\"consumedAt\":\"2026-01-01T00:00:00Z\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));

        UUID userId = UUID.fromString(context.getBean(JwtDecoder.class).decode("client").getSubject());
        IFoodAnalysis service = context.getBean(IFoodAnalysis.class);
        verify(service).recognizeEatingOutImage(eq(userId), argThat(request -> request.getImage() != null));
        verify(service).confirmEatingOutDish(userId, draftId);
        verify(service).analyzeEatingOutDraft(eq(userId), eq(draftId), argThat(request ->
                request.ingredients().size() == 1
                        && request.ingredients().getFirst().amount().compareTo(new java.math.BigDecimal("150")) == 0));
        verify(service).confirmEatingOutMeal(eq(userId), eq(consumedDraftId), argThat(request ->
                clientRequestId.equals(request.clientRequestId()) && request.mealType() == com.nqt.nutelyt_be.constant.MealType.DINNER
                        && "Chicken rice".equals(request.dishName())
                        && "brown rice".equals(request.ingredients().getFirst().name())
                        && request.ingredients().getFirst().amount().compareTo(new java.math.BigDecimal("150")) == 0));
    }

    @Test void eatingOutConsumptionAllowsSmallClientClockSkewButRejectsFutureMeals() throws Exception {
        UUID draftId = UUID.randomUUID();
        UUID clientRequestId = UUID.randomUUID();
        String requestPrefix = "{\"ingredients\":[{\"key\":\"1:1\",\"amount\":150}],\"clientRequestId\":\""
                + clientRequestId + "\",\"mealType\":\"DINNER\",\"consumedAt\":\"";

        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + draftId + "/consume")
                        .header("Authorization", "Bearer client").contentType("application/json")
                        .content(requestPrefix + Instant.now().plusSeconds(10) + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/meal-analysis/eating-out/recognitions/" + draftId + "/consume")
                        .header("Authorization", "Bearer client").contentType("application/json")
                        .content(requestPrefix + Instant.now().plusSeconds(120) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test void recipeAdjustmentUsesTheAuthenticatedUserWithoutARequestBody() throws Exception {
        UUID analysisId = UUID.randomUUID();

        mvc.perform(post("/api/meal-analysis/" + analysisId + "/adjust-recipe")
                        .header("Authorization", "Bearer client"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        UUID userId = UUID.fromString(context.getBean(JwtDecoder.class).decode("client").getSubject());
        verify(context.getBean(IRecipeAdjustment.class)).adjust(userId, analysisId);
    }
}
