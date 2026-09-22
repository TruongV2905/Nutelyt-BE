package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.config.SecurityConfig;
import com.nqt.nutelyt_be.config.SecurityProperties;
import com.nqt.nutelyt_be.exception.GlobalExceptionHandler;
import com.nqt.nutelyt_be.security.CustomAccessDeniedHandler;
import com.nqt.nutelyt_be.security.CustomAuthenticationEntryPoint;
import com.nqt.nutelyt_be.service.interfaces.IFood;
import com.nqt.nutelyt_be.service.interfaces.IRecipe;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FoodRecipeControllerTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;

    @TestConfiguration
    @EnableWebMvc
    @Import({
            SecurityConfig.class,
            FoodController.class,
            RecipeController.class,
            GlobalExceptionHandler.class,
            CustomAuthenticationEntryPoint.class,
            CustomAccessDeniedHandler.class
    })
    static class Config {
        @Bean
        SecurityProperties securityProperties() {
            SecurityProperties properties = new SecurityProperties();
            properties.setPublicEndpoints(List.of());
            return properties;
        }

        @Bean
        IFood foods() {
            return mock(IFood.class);
        }

        @Bean
        IRecipe recipes() {
            return mock(IRecipe.class);
        }

        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        org.springframework.security.core.userdetails.UserDetailsService userDetailsService() {
            return username -> {
                throw new org.springframework.security.core.userdetails.UsernameNotFoundException(username);
            };
        }

        @Bean
        JwtDecoder jwtDecoder() {
            JwtDecoder decoder = mock(JwtDecoder.class);
            when(decoder.decode("client")).thenReturn(jwt("CLIENT"));
            when(decoder.decode("admin")).thenReturn(jwt("ADMIN"));
            when(decoder.decode("other")).thenReturn(jwt("OTHER"));
            when(decoder.decode("invalid")).thenThrow(new BadJwtException("Invalid token"));
            return decoder;
        }

        private static Jwt jwt(String role) {
            return Jwt.withTokenValue(role)
                    .header("alg", "HS512")
                    .subject(UUID.randomUUID().toString())
                    .claim("role", role)
                    .build();
        }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    @AfterEach
    void close() {
        context.close();
    }

    @Test
    void catalogEndpointsRequireAValidClientOrAdminToken() throws Exception {
        for (String route : List.of("/api/foods", "/api/recipes")) {
            mvc.perform(get(route)).andExpect(status().isUnauthorized());
            mvc.perform(get(route).header("Authorization", "Bearer invalid"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(get(route).header("Authorization", "Bearer client"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
            mvc.perform(get(route).header("Authorization", "Bearer admin"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void queryParametersAreBoundToDedicatedRequestDtos() throws Exception {
        mvc.perform(get("/api/foods?search=muoi&type=INGREDIENT&category=seasonings&page=1&size=25&sortBy=name&direction=ASC")
                        .header("Authorization", "Bearer client"))
                .andExpect(status().isOk());
        verify(context.getBean(IFood.class)).search(argThat(request ->
                request.getPage() == 1
                        && request.getSize() == 25
                        && "muoi".equals(request.getSearch())
                        && "seasonings".equals(request.getCategory())
                        && request.getType().name().equals("INGREDIENT")
        ));

        mvc.perform(get("/api/recipes")
                        .param("search", "rau")
                        .param("category", "mon canh")
                        .param("sortBy", "name")
                        .header("Authorization", "Bearer client"))
                .andExpect(status().isOk());
        verify(context.getBean(IRecipe.class)).search(argThat(request ->
                "rau".equals(request.getSearch())
                        && "mon canh".equals(request.getCategory())
                        && "name".equals(request.getSortBy())
        ));
    }

    @Test
    void invalidEnumsAndIdentifiersReturn400BeforeCallingServices() throws Exception {
        mvc.perform(get("/api/foods?type=UNKNOWN").header("Authorization", "Bearer client"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        mvc.perform(get("/api/foods/not-a-uuid").header("Authorization", "Bearer client"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/recipes/not-a-uuid").header("Authorization", "Bearer client"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(context.getBean(IFood.class), context.getBean(IRecipe.class));
    }

    @Test
    void invalidCatalogQueriesAreRejectedBeforeServices() throws Exception {
        for (String route : List.of("/api/foods", "/api/recipes", "/api/foods/" + UUID.randomUUID() + "/recipes")) {
            for (String query : List.of("page=-1", "size=0", "size=101", "sortBy=owner", "direction=invalid")) {
                mvc.perform(get(route + "?" + query).header("Authorization", "Bearer client"))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.success").value(false));
            }
            mvc.perform(get(route).param("search", "x".repeat(256)).header("Authorization", "Bearer client"))
                    .andExpect(status().isBadRequest());
            mvc.perform(get(route).param("category", "x".repeat(151)).header("Authorization", "Bearer client"))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(context.getBean(IFood.class), context.getBean(IRecipe.class));
    }

    @Test
    void allCatalogRoutesRejectAnUnrelatedRole() throws Exception {
        String id = UUID.randomUUID().toString();
        for (String route : List.of("/api/foods", "/api/foods/" + id, "/api/foods/barcode/8930001",
                "/api/foods/" + id + "/recipes", "/api/recipes", "/api/recipes/" + id)) {
            mvc.perform(get(route).header("Authorization", "Bearer other"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.success").value(false));
        }
        verifyNoInteractions(context.getBean(IFood.class), context.getBean(IRecipe.class));
    }

    @Test
    void barcodeBusinessErrorsUseTheApiResponseContract() throws Exception {
        IFood foods = context.getBean(IFood.class);
        when(foods.getByBarcode("missing")).thenThrow(new GlobalException(ErrorCode.NOT_FOUND));
        when(foods.getByBarcode("duplicate")).thenThrow(new GlobalException(ErrorCode.CONFLICT));
        when(foods.getByBarcode("invalid")).thenThrow(new GlobalException(ErrorCode.DATA_INVALID));
        for (var entry : java.util.Map.of("missing", 404, "duplicate", 409, "invalid", 400).entrySet()) {
            mvc.perform(get("/api/foods/barcode/" + entry.getKey()).header("Authorization", "Bearer client"))
                    .andExpect(status().is(entry.getValue()))
                    .andExpect(jsonPath("$.success").value(false));
        }
    }
}
