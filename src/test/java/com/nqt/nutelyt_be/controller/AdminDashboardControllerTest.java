package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.config.SecurityConfig;
import com.nqt.nutelyt_be.config.SecurityProperties;
import com.nqt.nutelyt_be.exception.GlobalExceptionHandler;
import com.nqt.nutelyt_be.security.CustomAccessDeniedHandler;
import com.nqt.nutelyt_be.security.CustomAuthenticationEntryPoint;
import com.nqt.nutelyt_be.service.interfaces.*;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import jakarta.servlet.Filter;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminDashboardControllerTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;

    @org.springframework.boot.test.context.TestConfiguration
    @EnableWebMvc
    @Import({SecurityConfig.class, UserController.class, AdminRevenueController.class,
            GlobalExceptionHandler.class, CustomAuthenticationEntryPoint.class, CustomAccessDeniedHandler.class})
    static class Config {
        @Bean SecurityProperties securityProperties() {
            var properties = new SecurityProperties();
            properties.setPublicEndpoints(List.of());
            return properties;
        }
        @Bean IUser users() { return mock(IUser.class); }
        @Bean IMembershipOrder membership() { return mock(IMembershipOrder.class); }
        @Bean JsonMapper jsonMapper() { return JsonMapper.builder().build(); }
        @Bean org.springframework.security.core.userdetails.UserDetailsService userDetailsService() {
            return username -> { throw new org.springframework.security.core.userdetails.UsernameNotFoundException(username); };
        }
        @Bean JwtDecoder jwtDecoder() {
            var decoder = mock(JwtDecoder.class);
            when(decoder.decode("admin")).thenReturn(jwt("ADMIN"));
            when(decoder.decode("client")).thenReturn(jwt("CLIENT"));
            when(decoder.decode("invalid")).thenThrow(new BadJwtException("Invalid token"));
            return decoder;
        }
        private static Jwt jwt(String role) {
            return Jwt.withTokenValue(role).header("alg", "HS512").subject(UUID.randomUUID().toString()).claim("role", role).build();
        }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach
    void close() { context.close(); }

    @Test
    void missingInvalidAndClientTokensCannotAccessAnyAdminOperation() throws Exception {
        for (String route : List.of("/api/admin/users", "/api/admin/revenue")) {
            mvc.perform(get(route)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(401));
            mvc.perform(get(route).header("Authorization", "Bearer invalid")).andExpect(status().isUnauthorized());
            mvc.perform(get(route).header("Authorization", "Bearer client"))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));
        }
        String route = "/api/admin/users/" + UUID.randomUUID() + "/status";
        mvc.perform(patch(route).contentType("application/json").content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(route).header("Authorization", "Bearer client").contentType("application/json")
                .content("{\"status\":\"BANNED\"}")).andExpect(status().isForbidden());
        verifyNoInteractions(context.getBean(IUser.class), context.getBean(IMembershipOrder.class));
    }

    @Test
    void adminCanCallAllThreeEndpointsAndInputsAreBound() throws Exception {
        mvc.perform(get("/api/admin/users?role=CLIENT&status=ACTIVE&search=alice&page=1&size=20")
                .header("Authorization", "Bearer admin")).andExpect(status().isOk());
        verify(context.getBean(IUser.class)).getAll(argThat(r -> r.getPage() == 1 && r.getSize() == 20
                && "alice".equals(r.getSearch()) && r.getRole().name().equals("CLIENT") && r.getStatus().name().equals("ACTIVE")));
        mvc.perform(get("/api/admin/revenue?period=MONTH&date=2024-02-15").header("Authorization", "Bearer admin"))
                .andExpect(status().isOk());
        verify(context.getBean(IMembershipOrder.class)).revenue(argThat(r -> r.getPeriod().name().equals("MONTH")
                && r.getDate().toString().equals("2024-02-15")));
        UUID id = UUID.randomUUID();
        mvc.perform(patch("/api/admin/users/" + id + "/status").header("Authorization", "Bearer admin")
                .contentType("application/json").content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(context.getBean(IUser.class)).updateStatus(eq(id), argThat(r -> r.status().name().equals("BANNED")));
    }

    @Test
    void invalidQueryDateEnumUuidAndStatusBodiesReturn400() throws Exception {
        for (String route : List.of("/api/admin/users?status=UNKNOWN", "/api/admin/users?role=UNKNOWN",
                "/api/admin/users?page=abc", "/api/admin/revenue?period=WEEK", "/api/admin/revenue?date=2026-02-30")) {
            mvc.perform(get(route).header("Authorization", "Bearer admin"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        for (String body : List.of("{}", "{\"status\":null}", "{\"status\":\"UNKNOWN\"}")) {
            mvc.perform(patch("/api/admin/users/" + UUID.randomUUID() + "/status").header("Authorization", "Bearer admin")
                    .contentType("application/json").content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(patch("/api/admin/users/not-a-uuid/status").header("Authorization", "Bearer admin")
                .contentType("application/json").content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(context.getBean(IUser.class), context.getBean(IMembershipOrder.class));
    }
}
