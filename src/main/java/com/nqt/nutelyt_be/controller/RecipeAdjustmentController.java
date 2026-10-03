package com.nqt.nutelyt_be.controller;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.*;
import com.nqt.nutelyt_be.utils.PrincipalUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.UUID;
@RestController @RequestMapping("/api")
@Tag(name = "RecipeAdjustment") @SecurityRequirement(name = "api")
@PreAuthorize("hasAnyRole('CLIENT','ADMIN')") @RequiredArgsConstructor
public class RecipeAdjustmentController {
    private final IRecipeAdjustment service;


    @PostMapping("/meal-analysis/{id}/adjust-recipe")
    @Operation(
            summary = "Automatically adjust a recipe for my health profile",
            description = "Uses the authenticated user's HealthProfile and configured NutrientRules; no request body is required"
    )
    public ResponseEntity<APIResponse<RecipeAdjustmentResponse>> adjust(
            Principal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(APIResponse.response(
                200,
                "recipe adjustment",
                service.adjust(PrincipalUtil.userId(principal), id),
                true
        ));
    }
    @GetMapping("/recipe-adjustments/{id}") @Operation(summary = "Read my before/after recipe adjustment snapshots")
    public ResponseEntity<APIResponse<RecipeAdjustmentResponse>> get(Principal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(APIResponse.response(200, "recipe adjustment", service.get(PrincipalUtil.userId(principal), id), true));
    }
}
