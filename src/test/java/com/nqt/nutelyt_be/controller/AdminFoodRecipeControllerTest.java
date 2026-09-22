package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.AdminFoodRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeRequest;
import com.nqt.nutelyt_be.model.response.AdminFoodResponse;
import com.nqt.nutelyt_be.model.response.AdminFoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.AdminRecipeResponse;
import com.nqt.nutelyt_be.model.response.AdminRecipeSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.service.interfaces.IFood;
import com.nqt.nutelyt_be.service.interfaces.IRecipe;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminFoodRecipeControllerTest {
    private static final UUID ID = UUID.fromString("5ce4e828-e627-4215-b56b-b9da92ee9040");
    private static final UUID INGREDIENT_ID = UUID.fromString("8b5e6bb4-2416-43b4-a0cf-d45e11d0815f");
    private static final UUID UNIT_ID = UUID.fromString("7d96ec17-7a44-41d9-8f1d-bbd212d4bc84");
    private final JsonMapper json = JsonMapper.builder().build();
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private IFood foods;
    private IRecipe recipes;

    @TestConfiguration
    @Import({FoodRecipeControllerTest.Config.class, AdminFoodController.class, AdminRecipeController.class})
    static class Config {}

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        foods = context.getBean(IFood.class);
        recipes = context.getBean(IRecipe.class);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach
    void close() {
        context.close();
    }

    @Test
    void everyAdminRouteRequiresAuthentication() throws Exception {
        for (MockHttpServletRequestBuilder request : allRoutes()) {
            mvc.perform(request).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.success").value(false));
        }
        for (MockHttpServletRequestBuilder request : allRoutes()) {
            mvc.perform(request.header("Authorization", "Bearer invalid"))
                    .andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(foods, recipes);
    }

    @Test
    void clientAndUnrelatedRolesCannotReadOrModifyAdminCatalog() throws Exception {
        for (String role : List.of("client", "other")) {
            for (MockHttpServletRequestBuilder request : allRoutes()) {
                mvc.perform(request.header("Authorization", "Bearer " + role))
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.code").value(403))
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
        verifyNoInteractions(foods, recipes);
    }

    @Test
    void adminCanReadDetailsAndPaginatedResultsThroughApiResponse() throws Exception {
        AdminFoodResponse food = new AdminFoodResponse();
        food.setId(ID);
        food.setName("Cà chua");
        AdminRecipeResponse recipe = new AdminRecipeResponse();
        recipe.setId(ID);
        recipe.setName("Canh cà chua");
        when(foods.getAdminById(ID)).thenReturn(food);
        when(recipes.getAdminById(ID)).thenReturn(recipe);
        when(foods.searchAdmin(any())).thenReturn(PageResponse.fromPage(Page.<AdminFoodSummaryResponse>empty()));
        when(recipes.searchAdmin(any())).thenReturn(PageResponse.fromPage(Page.<AdminRecipeSummaryResponse>empty()));

        for (String route : List.of("/api/admin/foods", "/api/admin/recipes")) {
            mvc.perform(admin(get(route))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.result.data").isArray())
                    .andExpect(jsonPath("$.result.metadata.totalElements").value(0));
            mvc.perform(admin(get(route + "/" + ID))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.id").value(ID.toString()));
        }
        verify(foods).searchAdmin(argThat(request -> request.getIsActive() == null));
        verify(recipes).searchAdmin(argThat(request -> request.getIsActive() == null));
        verify(foods).getAdminById(ID);
        verify(recipes).getAdminById(ID);
    }

    @Test
    void adminSearchBindsStatusAndDomainFiltersToRequestDtos() throws Exception {
        mvc.perform(admin(get("/api/admin/foods").param("isActive", "false")
                        .param("type", "INGREDIENT").param("search", "cà chua")
                        .param("page", "1").param("size", "25").param("sortBy", "name").param("direction", "ASC")))
                .andExpect(status().isOk());
        verify(foods).searchAdmin(argThat(request -> Boolean.FALSE.equals(request.getIsActive())
                && request.getType().name().equals("INGREDIENT") && "cà chua".equals(request.getSearch())
                && request.getPage() == 1 && request.getSize() == 25 && "name".equals(request.getSortBy())));

        mvc.perform(admin(get("/api/admin/recipes").param("isActive", "false")
                        .param("foodId", ID.toString()).param("category", "canh")))
                .andExpect(status().isOk());
        verify(recipes).searchAdmin(argThat(request -> Boolean.FALSE.equals(request.getIsActive())
                && ID.equals(request.getFoodId()) && "canh".equals(request.getCategory())));
    }

    @Test
    void adminCanCreateReplaceChangeStatusAndDeleteFood() throws Exception {
        Map<String, Object> payload = foodPayload();
        payload.put("aliases", List.of("tomato"));
        payload.put("allergyIds", List.of(INGREDIENT_ID));
        payload.put("incompatibleDietCodes", List.of("VEGAN"));
        payload.put("safetyReviewed", true);
        payload.put("isActive", false);
        AdminFoodResponse response = new AdminFoodResponse();
        response.setId(ID);
        when(foods.create(any())).thenReturn(response);
        when(foods.update(eq(ID), any())).thenReturn(response);

        mvc.perform(admin(body(post("/api/admin/foods"), payload)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.success").value(true)).andExpect(jsonPath("$.result.id").value(ID.toString()));
        verify(foods).create(argThat(request -> "Cà chua".equals(request.getName())
                && request.getAliases().equals(List.of("tomato")) && request.getAllergyIds().contains(INGREDIENT_ID)
                && request.getIncompatibleDietCodes().contains("VEGAN") && Boolean.TRUE.equals(request.getSafetyReviewed())
                && Boolean.FALSE.equals(request.getIsActive())));
        mvc.perform(admin(body(put("/api/admin/foods/" + ID), payload)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.id").value(ID.toString()));
        verify(foods).update(eq(ID), argThat(request -> "Cà chua".equals(request.getName())));
        mvc.perform(admin(body(patch("/api/admin/foods/" + ID + "/status"), Map.of("isActive", false))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(foods).updateStatus(ID, false);
        mvc.perform(admin(delete("/api/admin/foods/" + ID)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.success").value(true));
        verify(foods).delete(ID);
    }

    @Test
    void adminCanCreateReplaceChangeStatusAndDeleteRecipe() throws Exception {
        AdminRecipeResponse response = new AdminRecipeResponse();
        response.setId(ID);
        when(recipes.create(any())).thenReturn(response);
        when(recipes.update(eq(ID), any())).thenReturn(response);

        mvc.perform(admin(body(post("/api/admin/recipes"), recipePayload())))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.success").value(true)).andExpect(jsonPath("$.result.id").value(ID.toString()));
        verify(recipes).create(argThat(request -> ID.equals(request.foodId())
                && "Canh cà chua".equals(request.name()) && request.servings() == 2
                && request.ingredients().size() == 1 && INGREDIENT_ID.equals(request.ingredients().getFirst().foodId())
                && UNIT_ID.equals(request.ingredients().getFirst().unitId())
                && new BigDecimal("150.25").compareTo(request.ingredients().getFirst().quantity()) == 0
                && "Nấu chín nguyên liệu.".equals(request.steps().getFirst().instruction())));
        mvc.perform(admin(body(put("/api/admin/recipes/" + ID), recipePayload())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.id").value(ID.toString()));
        verify(recipes).update(eq(ID), argThat(request -> "Canh cà chua".equals(request.name())));
        mvc.perform(admin(body(patch("/api/admin/recipes/" + ID + "/status"), Map.of("isActive", false))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(recipes).updateStatus(eq(ID), argThat(request -> Boolean.FALSE.equals(request.getIsActive())));
        mvc.perform(admin(delete("/api/admin/recipes/" + ID)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.success").value(true));
        verify(recipes).delete(ID);
    }

    @Test
    void invalidFoodFieldsAndCollectionElementsNeverReachServices() throws Exception {
        List<Map<String, Object>> invalid = new ArrayList<>();
        invalid.add(Map.of());
        invalid.add(changed(foodPayload(), "name", "   "));
        invalid.add(changed(foodPayload(), "type", null));
        invalid.add(changed(foodPayload(), "type", "UNKNOWN"));
        for (var limit : Map.of("name", 255, "category", 150, "description", 2000,
                "imageUrl", 1000, "barcode", 100, "brand", 255).entrySet()) {
            invalid.add(changed(foodPayload(), limit.getKey(), "x".repeat(limit.getValue() + 1)));
        }
        invalid.add(changed(foodPayload(), "aliases", List.of(" ")));
        invalid.add(changed(foodPayload(), "aliases", List.of("x".repeat(256))));
        invalid.add(changed(foodPayload(), "aliases", Collections.singletonList(null)));
        invalid.add(changed(foodPayload(), "allergyIds", List.of("not-a-uuid")));
        invalid.add(changed(foodPayload(), "allergyIds", Collections.singletonList(null)));
        invalid.add(changed(foodPayload(), "incompatibleDietCodes", List.of(" ")));
        invalid.add(changed(foodPayload(), "incompatibleDietCodes", List.of("x".repeat(51))));
        for (Map<String, Object> payload : invalid) assertInvalidCreateAndUpdate("foods", payload);
        verifyNoInteractions(foods, recipes);
    }

    @Test
    void invalidRecipeMetadataNeverReachesServices() throws Exception {
        List<Map<String, Object>> invalid = new ArrayList<>();
        invalid.add(Map.of());
        invalid.add(changed(recipePayload(), "foodId", null));
        invalid.add(changed(recipePayload(), "foodId", "not-a-uuid"));
        invalid.add(changed(recipePayload(), "name", " "));
        invalid.add(changed(recipePayload(), "name", "x".repeat(256)));
        invalid.add(changed(recipePayload(), "description", "x".repeat(4001)));
        invalid.add(changed(recipePayload(), "sourceUrl", "x".repeat(1001)));
        invalid.add(changed(recipePayload(), "servings", null));
        invalid.add(changed(recipePayload(), "servings", 0));
        invalid.add(changed(recipePayload(), "servings", 1001));
        for (Map<String, Object> payload : invalid) assertInvalidCreateAndUpdate("recipes", payload);
        verifyNoInteractions(foods, recipes);
    }

    @Test
    void ingredientsRequireResolvedIdsAndBoundedQuantities() throws Exception {
        List<Object> invalidIngredients = new ArrayList<>();
        invalidIngredients.add(null);
        invalidIngredients.add(List.of());
        invalidIngredients.add(Collections.singletonList(null));
        invalidIngredients.add(Collections.nCopies(101, ingredientPayload()));
        invalidIngredients.add(List.of(Map.of()));
        invalidIngredients.add(List.of(changed(ingredientPayload(), "foodId", null)));
        invalidIngredients.add(List.of(changed(ingredientPayload(), "unitId", null)));
        invalidIngredients.add(List.of(changed(ingredientPayload(), "quantity", null)));
        for (String amount : List.of("-1", "1000001", "0.00001")) {
            invalidIngredients.add(List.of(changed(ingredientPayload(), "quantity", new BigDecimal(amount))));
        }
        invalidIngredients.add(List.of(changed(ingredientPayload(), "rawText", "x".repeat(1001))));
        invalidIngredients.add(List.of(changed(ingredientPayload(), "note", "x".repeat(1001))));
        invalidIngredients.add(List.of(changed(ingredientPayload(), "role", "UNKNOWN")));
        for (Object ingredients : invalidIngredients) {
            assertInvalidCreateAndUpdate("recipes", changed(recipePayload(), "ingredients", ingredients));
        }
        verifyNoInteractions(foods, recipes);
    }

    @Test
    void cookingStepsValidateEveryEntryAndLimitTheList() throws Exception {
        for (Object steps : List.of(Collections.singletonList(null), List.of(Map.of()),
                List.of(Map.of("instruction", " ")), List.of(Map.of("instruction", "x".repeat(5001))),
                Collections.nCopies(101, Map.of("instruction", "Nấu chín.")))) {
            assertInvalidCreateAndUpdate("recipes", changed(recipePayload(), "steps", steps));
        }
        verifyNoInteractions(foods, recipes);
    }

    @Test
    void zeroQuantityAndEmptyOptionalStepsAreAccepted() throws Exception {
        Map<String, Object> payload = changed(recipePayload(), "steps", List.of());
        payload.put("ingredients", List.of(changed(ingredientPayload(), "quantity", BigDecimal.ZERO)));
        mvc.perform(admin(body(post("/api/admin/recipes"), payload)))
                .andExpect(status().isCreated());
        verify(recipes).create(argThat(request -> request.ingredients().getFirst().quantity().signum() == 0
                && request.steps().isEmpty()));
    }

    @Test
    void sourceAndOwnershipFieldsCannotBePassedThroughWriteDtos() throws Exception {
        Map<String, Object> food = foodPayload();
        Map<String, Object> recipe = recipePayload();
        for (Map<String, Object> payload : List.of(food, recipe)) {
            payload.put("id", UUID.randomUUID());
            payload.put("owner", Map.of("id", UUID.randomUUID()));
            payload.put("ownerId", UUID.randomUUID());
            payload.put("sourceType", "USER");
            payload.put("sourceName", "forged-source");
            payload.put("sourceExternalId", "forged-external-id");
        }
        mvc.perform(admin(body(post("/api/admin/foods"), food))).andExpect(status().isCreated());
        mvc.perform(admin(body(post("/api/admin/recipes"), recipe))).andExpect(status().isCreated());
        var foodRequest = ArgumentCaptor.forClass(AdminFoodRequest.class);
        var recipeRequest = ArgumentCaptor.forClass(AdminRecipeRequest.class);
        verify(foods).create(foodRequest.capture());
        verify(recipes).create(recipeRequest.capture());
        for (Object request : List.of(foodRequest.getValue(), recipeRequest.getValue())) {
            var submitted = json.readTree(json.writeValueAsString(request));
            for (String field : List.of("id", "owner", "ownerId", "sourceType", "sourceName", "sourceExternalId")) {
                assertFalse(submitted.has(field), field + " must remain controlled by the service");
            }
        }
    }

    @Test
    void invalidPaginationIdentifiersAndStatusBodiesNeverReachServices() throws Exception {
        for (String route : List.of("/api/admin/foods", "/api/admin/recipes")) {
            for (String query : List.of("page=-1", "size=0", "size=101", "sortBy=owner", "direction=invalid", "isActive=invalid")) {
                assertBadRequest(admin(get(route + "?" + query)));
            }
            assertBadRequest(admin(get(route).param("search", "x".repeat(256))));
            assertBadRequest(admin(get(route).param("category", "x".repeat(151))));
            assertBadRequest(admin(get(route + "/not-a-uuid")));
            assertBadRequest(admin(delete(route + "/not-a-uuid")));
            assertBadRequest(admin(body(patch(route + "/" + ID + "/status"), Map.of())));
            assertBadRequest(admin(body(patch(route + "/" + ID + "/status"), changed(Map.of(), "isActive", null))));
        }
        assertBadRequest(admin(get("/api/admin/foods").param("type", "UNKNOWN")));
        assertBadRequest(admin(get("/api/admin/recipes").param("foodId", "not-a-uuid")));
        verifyNoInteractions(foods, recipes);
    }

    @Test
    void businessErrorsUseNumericApiResponseCodes() throws Exception {
        when(foods.getAdminById(ID)).thenThrow(new GlobalException(ErrorCode.NOT_FOUND));
        when(recipes.getAdminById(ID)).thenThrow(new GlobalException(ErrorCode.NOT_FOUND));
        when(foods.create(any())).thenThrow(new GlobalException(ErrorCode.CONFLICT));
        when(recipes.create(any())).thenThrow(new GlobalException(ErrorCode.DATA_INVALID));
        doThrow(new GlobalException(ErrorCode.NOT_FOUND)).when(foods).delete(ID);
        doThrow(new GlobalException(ErrorCode.NOT_FOUND)).when(recipes).delete(ID);
        for (String route : List.of("/api/admin/foods", "/api/admin/recipes")) {
            mvc.perform(admin(get(route + "/" + ID))).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(404)).andExpect(jsonPath("$.success").value(false));
            mvc.perform(admin(delete(route + "/" + ID))).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(404)).andExpect(jsonPath("$.success").value(false));
        }
        mvc.perform(admin(body(post("/api/admin/foods"), foodPayload())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.success").value(false));
        assertBadRequest(admin(body(post("/api/admin/recipes"), recipePayload())));
    }

    private List<MockHttpServletRequestBuilder> allRoutes() {
        List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
        for (String catalog : List.of("foods", "recipes")) {
            String route = "/api/admin/" + catalog;
            Map<String, Object> payload = catalog.equals("foods") ? foodPayload() : recipePayload();
            requests.add(get(route));
            requests.add(get(route + "/" + ID));
            requests.add(body(post(route), payload));
            requests.add(body(put(route + "/" + ID), payload));
            requests.add(body(patch(route + "/" + ID + "/status"), Map.of("isActive", false)));
            requests.add(delete(route + "/" + ID));
        }
        return requests;
    }

    private void assertInvalidCreateAndUpdate(String catalog, Map<String, Object> payload) throws Exception {
        assertBadRequest(admin(body(post("/api/admin/" + catalog), payload)));
        assertBadRequest(admin(body(put("/api/admin/" + catalog + "/" + ID), payload)));
    }

    private void assertBadRequest(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.success").value(false));
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer admin");
    }

    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Object payload) {
        return request.contentType("application/json").content(json.writeValueAsString(payload));
    }

    private Map<String, Object> foodPayload() {
        return new LinkedHashMap<>(Map.of("name", "Cà chua", "type", "INGREDIENT"));
    }

    private Map<String, Object> recipePayload() {
        return new LinkedHashMap<>(Map.of("foodId", ID, "name", "Canh cà chua", "servings", 2,
                "ingredients", List.of(ingredientPayload()), "steps", List.of(Map.of("instruction", "Nấu chín nguyên liệu."))));
    }

    private Map<String, Object> ingredientPayload() {
        return new LinkedHashMap<>(Map.of("foodId", INGREDIENT_ID, "quantity", new BigDecimal("150.25"), "unitId", UNIT_ID));
    }

    private Map<String, Object> changed(Map<String, Object> original, String field, Object value) {
        Map<String, Object> changed = new LinkedHashMap<>(original);
        changed.put(field, value);
        return changed;
    }
}
