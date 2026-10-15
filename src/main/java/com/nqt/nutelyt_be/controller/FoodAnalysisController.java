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
import org.springframework.http.MediaType;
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
    @PostMapping(value = "/meal-analysis/eating-out/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Analyze an eating-out meal image with LogMeal and the current health profile")
    public ResponseEntity<APIResponse<FoodAnalysisResponse>> analyzeEatingOutImage(Principal principal,
            @ModelAttribute @Valid EatingOutImageAnalysisRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "eating-out image analysis created",
                service.analyzeEatingOutImage(PrincipalUtil.userId(principal), request), true));
    }
    @PostMapping(value = "/meal-analysis/eating-out/recognitions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Recognize an eating-out image and create a temporary confirmation draft")
    public ResponseEntity<APIResponse<EatingOutRecognitionResponse>> recognizeEatingOutImage(Principal principal,
            @ModelAttribute @Valid EatingOutRecognitionRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "eating-out image recognized",
                service.recognizeEatingOutImage(PrincipalUtil.userId(principal), request), true));
    }
    @PostMapping("/meal-analysis/eating-out/recognitions/{draftId}/confirm")
    @Operation(summary = "Confirm recognized dishes and retrieve an AI-localized editable dish and ingredient draft")
    public ResponseEntity<APIResponse<EatingOutIngredientDraftResponse>> confirmEatingOutDish(Principal principal,
            @PathVariable UUID draftId) {
        return ResponseEntity.ok(APIResponse.response(200, "eating-out dish confirmed",
                service.confirmEatingOutDish(PrincipalUtil.userId(principal), draftId), true));
    }
    @PostMapping("/meal-analysis/eating-out/recognitions/{draftId}/analysis")
    @Operation(summary = "Analyze confirmed eating-out ingredients using the amounts the user will eat")
    public ResponseEntity<APIResponse<FoodAnalysisResponse>> analyzeEatingOutDraft(Principal principal,
            @PathVariable UUID draftId, @RequestBody @Valid EatingOutDraftAnalysisRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "eating-out analysis created",
                service.analyzeEatingOutDraft(PrincipalUtil.userId(principal), draftId, request), true));
    }
    @PostMapping("/meal-analysis/eating-out/recognitions/{draftId}/consume")
    @Operation(summary = "Confirm the edited eating-out meal, create its analysis, and record EAT")
    public ResponseEntity<APIResponse<EatingOutMealConfirmationResponse>> confirmEatingOutMeal(Principal principal,
            @PathVariable UUID draftId, @RequestBody @Valid EatingOutMealConfirmationRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "eating-out meal confirmed",
                service.confirmEatingOutMeal(PrincipalUtil.userId(principal), draftId, request), true));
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
