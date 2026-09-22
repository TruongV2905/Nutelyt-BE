package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.response.NutrientResponse;
import com.nqt.nutelyt_be.model.response.UnitResponse;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminNutritionControllerTest {
    private static final UUID FOOD_ID = UUID.fromString("5ce4e828-e627-4215-b56b-b9da92ee9040");
    private static final UUID NUTRIENT_ID = UUID.fromString("8b5e6bb4-2416-43b4-a0cf-d45e11d0815f");
    private static final UUID UNIT_ID = UUID.fromString("7d96ec17-7a44-41d9-8f1d-bbd212d4bc84");
    private final JsonMapper json = JsonMapper.builder().build();
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private INutrition nutrition;

    @TestConfiguration
    @Import({FoodRecipeControllerTest.Config.class, AdminNutritionController.class})
    static class Config {
        @Bean INutrition nutrition() { return mock(INutrition.class); }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        nutrition = context.getBean(INutrition.class);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach
    void close() { context.close(); }

    @Test
    void referenceDataAndFactWritesRequireAnAdminToken() throws Exception {
        for (MockHttpServletRequestBuilder request : allRoutes()) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        for (MockHttpServletRequestBuilder request : allRoutes()) {
            mvc.perform(request.header("Authorization", "Bearer invalid"))
                    .andExpect(status().isUnauthorized());
        }
        for (String role : List.of("client", "other")) {
            for (MockHttpServletRequestBuilder request : allRoutes()) {
                mvc.perform(request.header("Authorization", "Bearer " + role))
                        .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403))
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
        verifyNoInteractions(nutrition);
    }

    @Test
    void adminCanReadAndCreateReferenceDataWithApiResponse() throws Exception {
        UnitResponse unit = new UnitResponse(UNIT_ID, "GRAM", "Gram", "g");
        NutrientResponse nutrient = new NutrientResponse(NUTRIENT_ID, "PROTEIN", "Protein", "g", null);
        when(nutrition.getUnits()).thenReturn(List.of(unit));
        when(nutrition.getNutrients()).thenReturn(List.of(nutrient));
        when(nutrition.createUnit(any())).thenReturn(unit);
        when(nutrition.createNutrient(any())).thenReturn(nutrient);

        mvc.perform(admin(get("/api/admin/units"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true)).andExpect(jsonPath("$.result[0].id").value(UNIT_ID.toString()));
        mvc.perform(admin(get("/api/admin/nutrients"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true)).andExpect(jsonPath("$.result[0].code").value("PROTEIN"));
        mvc.perform(admin(body(post("/api/admin/units"), unitPayload())))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.result.id").value(UNIT_ID.toString()));
        mvc.perform(admin(body(post("/api/admin/nutrients"), nutrientPayload())))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.result.id").value(NUTRIENT_ID.toString()));
        verify(nutrition).getUnits();
        verify(nutrition).getNutrients();
        verify(nutrition).createUnit(argThat(request -> "GRAM".equals(request.code()) && "g".equals(request.symbol())));
        verify(nutrition).createNutrient(argThat(request -> "PROTEIN".equals(request.code()) && "g".equals(request.unit())));
    }

    @Test
    void invalidReferenceDefinitionsNeverReachServices() throws Exception {
        for (String collection : List.of("units", "nutrients")) {
            Map<String, Object> valid = collection.equals("units") ? unitPayload() : nutrientPayload();
            String route = "/api/admin/" + collection;
            assertBadRequest(admin(body(post(route), Map.of())));
            for (String code : List.of(" ", "lowercase", "9GRAM", "A-B", "X".repeat(51))) {
                assertBadRequest(admin(body(post(route), changed(valid, "code", code))));
            }
            assertBadRequest(admin(body(post(route), changed(valid, "name", " "))));
            assertBadRequest(admin(body(post(route), changed(valid, "name", "x".repeat(101)))));
            String measureField = collection.equals("units") ? "symbol" : "unit";
            int maxLength = collection.equals("units") ? 30 : 20;
            assertBadRequest(admin(body(post(route), changed(valid, measureField, null))));
            assertBadRequest(admin(body(post(route), changed(valid, measureField, " "))));
            assertBadRequest(admin(body(post(route), changed(valid, measureField, "x".repeat(maxLength + 1)))));
        }
        assertBadRequest(admin(body(post("/api/admin/nutrients"), changed(nutrientPayload(), "description", "x".repeat(501)))));
        verifyNoInteractions(nutrition);
    }

    @Test
    void invalidFactListsAndNestedFactsNeverReachServices() throws Exception {
        List<Object> invalidLists = new ArrayList<>();
        invalidLists.add(null);
        invalidLists.add(Collections.singletonList(null));
        invalidLists.add(Collections.nCopies(101, factPayload()));
        invalidLists.add(List.of(Map.of()));
        for (String field : List.of("nutrientId", "amount", "basisQuantity", "basisUnitId")) {
            invalidLists.add(List.of(changed(factPayload(), field, null)));
        }
        invalidLists.add(List.of(changed(factPayload(), "nutrientId", "not-a-uuid")));
        invalidLists.add(List.of(changed(factPayload(), "basisUnitId", "not-a-uuid")));
        for (String amount : List.of("-1", "1000001", "0.00001")) {
            invalidLists.add(List.of(changed(factPayload(), "amount", new BigDecimal(amount))));
        }
        for (String quantity : List.of("0", "-1", "1000001", "0.00001")) {
            invalidLists.add(List.of(changed(factPayload(), "basisQuantity", new BigDecimal(quantity))));
        }
        for (Object facts : invalidLists) {
            assertBadRequest(admin(body(put(factsRoute()), changed(Map.of(), "nutrients", facts))));
        }
        assertBadRequest(admin(body(put("/api/admin/foods/not-a-uuid/nutrients"), Map.of("nutrients", List.of(factPayload())))));
        verifyNoInteractions(nutrition);
    }

    @Test
    void validFactsIncludeZeroAmountsAndAnEmptyListCanClearFacts() throws Exception {
        when(nutrition.replaceFoodNutrients(eq(FOOD_ID), any())).thenReturn(List.of());
        Map<String, Object> zeroFact = changed(factPayload(), "amount", BigDecimal.ZERO);
        zeroFact.put("basisQuantity", new BigDecimal("0.0001"));
        mvc.perform(admin(body(put(factsRoute()), Map.of("nutrients", List.of(zeroFact)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result").isArray());
        verify(nutrition).replaceFoodNutrients(eq(FOOD_ID), argThat(request -> request.nutrients().size() == 1
                && NUTRIENT_ID.equals(request.nutrients().getFirst().nutrientId())
                && UNIT_ID.equals(request.nutrients().getFirst().basisUnitId())
                && request.nutrients().getFirst().amount().signum() == 0
                && new BigDecimal("0.0001").compareTo(request.nutrients().getFirst().basisQuantity()) == 0));
        mvc.perform(admin(body(put(factsRoute()), Map.of("nutrients", List.of()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(nutrition).replaceFoodNutrients(eq(FOOD_ID), argThat(request -> request.nutrients().isEmpty()));
        verify(nutrition, times(2)).replaceFoodNutrients(eq(FOOD_ID), any());
    }

    @Test
    void nutrientBusinessFailuresKeepTheApiErrorContract() throws Exception {
        when(nutrition.createUnit(any())).thenThrow(new GlobalException(ErrorCode.CONFLICT));
        when(nutrition.createNutrient(any())).thenThrow(new GlobalException(ErrorCode.DATA_INVALID));
        when(nutrition.replaceFoodNutrients(eq(FOOD_ID), any())).thenThrow(new GlobalException(ErrorCode.NOT_FOUND));
        mvc.perform(admin(body(post("/api/admin/units"), unitPayload())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.success").value(false));
        assertBadRequest(admin(body(post("/api/admin/nutrients"), nutrientPayload())));
        mvc.perform(admin(body(put(factsRoute()), Map.of("nutrients", List.of(factPayload())))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.success").value(false));
    }

    private List<MockHttpServletRequestBuilder> allRoutes() {
        return List.of(get("/api/admin/units"), body(post("/api/admin/units"), unitPayload()),
                get("/api/admin/nutrients"), body(post("/api/admin/nutrients"), nutrientPayload()),
                body(put(factsRoute()), Map.of("nutrients", List.of(factPayload()))));
    }

    private String factsRoute() { return "/api/admin/foods/" + FOOD_ID + "/nutrients"; }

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

    private Map<String, Object> unitPayload() {
        return Map.of("code", "GRAM", "name", "Gram", "symbol", "g");
    }

    private Map<String, Object> nutrientPayload() {
        return Map.of("code", "PROTEIN", "name", "Protein", "unit", "g");
    }

    private Map<String, Object> factPayload() {
        return Map.of("nutrientId", NUTRIENT_ID, "amount", new BigDecimal("20.25"),
                "basisQuantity", new BigDecimal("100"), "basisUnitId", UNIT_ID);
    }

    private Map<String, Object> changed(Map<String, Object> original, String field, Object value) {
        Map<String, Object> changed = new LinkedHashMap<>(original);
        changed.put(field, value);
        return changed;
    }
}
