package com.nqt.nutelyt_be.controller;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.*;
import com.nqt.nutelyt_be.utils.PrincipalUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.UUID;
@RestController @RequestMapping("/api")
@Tag(name = "MealLog") @SecurityRequirement(name = "api")
@PreAuthorize("hasAnyRole('CLIENT','ADMIN')") @RequiredArgsConstructor
public class MealLogController {
    private final IMealLog service;


    @PostMapping("/meal-logs") @Operation(summary = "Confirm EAT and create an idempotent nutrition snapshot")
    public ResponseEntity<APIResponse<MealLogResponse>> eat(Principal principal, @RequestBody @Valid MealLogRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "meal confirmed", service.eat(PrincipalUtil.userId(principal), request), true));
    }
    @GetMapping("/meal-logs") @Operation(summary = "List my confirmed meals")
    public ResponseEntity<APIResponse<PageResponse<MealLogResponse>>> history(Principal principal,
            @ParameterObject @ModelAttribute @Valid HistoryRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "meal history", service.history(PrincipalUtil.userId(principal), request), true));
    }
    @GetMapping("/dashboard") @Operation(summary = "Nutrition dashboard; days=7 uses the current Monday-to-Sunday week")
    public ResponseEntity<APIResponse<DashboardResponse>> dashboard(Principal principal,
            @ParameterObject @ModelAttribute @Valid DashboardRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "dashboard retrieved",
                service.dashboard(PrincipalUtil.userId(principal), request.getDays()), true));
    }

    @GetMapping("/dashboard/weekly-insight") @Operation(summary = "AI interpretation of approved dashboard facts")
    public ResponseEntity<APIResponse<WeeklyInsightResponse>> weeklyInsight(Principal principal,
            @ParameterObject @ModelAttribute @Valid DashboardRequest request) {
        WeeklyInsightResponse result = service.weeklyInsight(PrincipalUtil.userId(principal), request.getDays());
        String message = result.status() == com.nqt.nutelyt_be.constant.AiStatus.AVAILABLE
                ? "weekly insight retrieved" : "weekly insight unavailable";
        return ResponseEntity.ok(APIResponse.response(200, message, result, true));
    }
}

