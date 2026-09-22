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
@Tag(name = "FoodAnalysis") @SecurityRequirement(name = "api")
@PreAuthorize("hasAnyRole('CLIENT','ADMIN')") @RequiredArgsConstructor
public class FoodAnalysisController {
    private final IFoodAnalysis service;
    private final IMealLog meals;

    @PostMapping("/meal-analysis") @Operation(summary = "Analyze a meal using backend facts and Gemini explanations")
    public ResponseEntity<APIResponse<FoodAnalysisResponse>> analyze(Principal principal, @RequestBody @Valid FoodAnalysisRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "analysis created",
                service.analyze(PrincipalUtil.userId(principal), request), true));
    }
    @GetMapping("/meal-analysis/{id}") @Operation(summary = "Read my analysis snapshot")
    public ResponseEntity<APIResponse<FoodAnalysisResponse>> get(Principal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(APIResponse.response(200, "analysis retrieved", service.get(PrincipalUtil.userId(principal), id), true));
    }
    @GetMapping("/analysis-history") @Operation(summary = "List my analyses, independently of consumed meals")
    public ResponseEntity<APIResponse<PageResponse<FoodAnalysisResponse>>> history(Principal principal,
            @ParameterObject @ModelAttribute @Valid HistoryRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "analysis history", service.history(PrincipalUtil.userId(principal), request), true));
    }
    @PostMapping("/meal-analysis/{id}/eating-out-guidance") @Operation(summary = "Get guidance for an eating-out analysis")
    public ResponseEntity<APIResponse<AiResult>> guidance(Principal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(APIResponse.response(200, "eating-out guidance", service.eatingOutGuidance(PrincipalUtil.userId(principal), id), true));
    }
    @PostMapping("/meal-analysis/{id}/decision") @Operation(summary = "Record NOT_EAT without creating a meal log; use /api/meal-logs for EAT")
    public ResponseEntity<APIResponse<Void>> decide(Principal principal, @PathVariable UUID id,
            @RequestBody @Valid AnalysisDecisionRequest request) {
        meals.decide(PrincipalUtil.userId(principal), id, request);
        return ResponseEntity.ok(APIResponse.response(200, "decision recorded", null, true));
    }
}

