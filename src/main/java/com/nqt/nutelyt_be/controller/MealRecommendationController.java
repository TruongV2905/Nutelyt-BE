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
@RestController @RequestMapping("/api/meal-recommendations")
@Tag(name = "MealRecommendation") @SecurityRequirement(name = "api")
@PreAuthorize("hasAnyRole('CLIENT','ADMIN')") @RequiredArgsConstructor
public class MealRecommendationController {
    private final IMealRecommendation service;


    @PostMapping @Operation(summary = "Rank catalog recipes automatically or by available ingredients, then explain using Gemini")
    public ResponseEntity<APIResponse<MealRecommendationResponse>> recommend(Principal principal,
            @RequestBody @Valid MealRecommendationRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "meal recommendations", service.recommend(PrincipalUtil.userId(principal), request), true));
    }
}

