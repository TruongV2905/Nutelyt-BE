package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.response.NutrientRuleImportResponse;
import com.nqt.nutelyt_be.service.interfaces.INutrientRule;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NutrientRuleControllerTest {
    private static final String BASE = "/api/admin/nutrient-rules";
    private static final UUID ID = UUID.randomUUID();
    private static final String BODY = """
            {"code":"PROTEIN_MIN","nutrientCode":"PROTEIN","unit":"g",
             "referencePerMeal":25,"reference":"Test reference"}
            """;
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private INutrientRule service;

    @TestConfiguration
    @Import({FoodRecipeControllerTest.Config.class, NutrientRuleController.class})
    static class Config {
        @Bean INutrientRule nutrientRules() { return mock(INutrientRule.class); }
    }

    @BeforeEach void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        service = context.getBean(INutrientRule.class);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }
    @AfterEach void close() { context.close(); }

    private List<AbstractMockHttpServletRequestBuilder<?>> routes() {
        return List.of(get(BASE), get(BASE + "/" + ID),
                post(BASE).contentType("application/json").content(BODY),
                put(BASE + "/" + ID).contentType("application/json").content(BODY),
                delete(BASE + "/" + ID),
                multipart(BASE + "/import").file(new MockMultipartFile("file", "rules.xlsx",
                        "application/octet-stream", new byte[]{1})));
    }

    @Test void everyRouteRequiresAdmin() throws Exception {
        for (var route : routes()) mvc.perform(route).andExpect(status().isUnauthorized());
        for (String token : List.of("invalid", "client", "other")) {
            for (var route : routes()) mvc.perform(route.header("Authorization", "Bearer " + token))
                    .andExpect(status().is(token.equals("invalid") ? 401 : 403));
        }
        verifyNoInteractions(service);
        for (var route : routes()) mvc.perform(route.header("Authorization", "Bearer admin"))
                .andExpect(status().is2xxSuccessful()).andExpect(jsonPath("$.success").value(true));
        verify(service).create(any());
        verify(service).getAll(any());
        verify(service).getById(ID);
        verify(service).update(eq(ID), any());
        verify(service).delete(ID);
        verify(service).importExcel(any(), eq(1));
    }

    @Test void invalidBodiesAndSheetAreRejected() throws Exception {
        for (String body : List.of("{}", BODY.replace("25", "-1"), BODY.replace("25", "1.00001"),
                BODY.replace("PROTEIN_MIN", "lowercase"),
                BODY.replace("25", "25,\"penalty\":101"),
                BODY.replace("25", "25,\"comparison\":\"INVALID\""),
                BODY.replace("25", "25,\"goalCodes\":[null]"),
                BODY.replace("25", "25,\"conditionCodes\":null"))) {
            mvc.perform(post(BASE).header("Authorization", "Bearer admin")
                    .contentType("application/json").content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        mvc.perform(multipart(BASE + "/import").file("file", new byte[]{1}).param("sheetNumber", "0")
                .header("Authorization", "Bearer admin")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void errorsAndImportResultUseApiResponse() throws Exception {
        when(service.getById(ID)).thenThrow(new GlobalException(ErrorCode.NOT_FOUND));
        when(service.create(any())).thenThrow(new GlobalException(ErrorCode.CONFLICT));
        when(service.importExcel(any(), eq(2))).thenReturn(new NutrientRuleImportResponse(2, 2));
        mvc.perform(get(BASE + "/" + ID).header("Authorization", "Bearer admin"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(404));
        mvc.perform(post(BASE).contentType("application/json").content(BODY).header("Authorization", "Bearer admin"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(multipart(BASE + "/import").file("file", new byte[]{1}).param("sheetNumber", "2")
                .header("Authorization", "Bearer admin")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.importedCount").value(2));
    }
}
