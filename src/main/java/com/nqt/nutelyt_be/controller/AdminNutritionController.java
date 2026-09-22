package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.FoodNutrientsRequest;
import com.nqt.nutelyt_be.model.request.NutrientRequest;
import com.nqt.nutelyt_be.model.request.UnitRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "api")
@Tag(name = "Admin nutrition", description = "Food nutrient facts and reference data for catalog editing")
public class AdminNutritionController {
    private final INutrition nutrition;

    @GetMapping("/units")
    @Operation(summary = "List active units for recipe quantities and nutrient bases")
    public ResponseEntity<APIResponse<List<UnitResponse>>> units() {
        return ResponseEntity.ok(APIResponse.response(200, "get units successfully", nutrition.getUnits(), true));
    }

    @PostMapping("/units")
    @Operation(summary = "Create a quantity unit", description = "New units do not add automatic conversion rules")
    public ResponseEntity<APIResponse<UnitResponse>> createUnit(@RequestBody @Valid UnitRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "create unit successfully", nutrition.createUnit(request), true));
    }

    @GetMapping("/nutrients")
    @Operation(summary = "List active nutrient definitions")
    public ResponseEntity<APIResponse<List<NutrientResponse>>> nutrients() {
        return ResponseEntity.ok(APIResponse.response(200, "get nutrients successfully", nutrition.getNutrients(), true));
    }

    @PostMapping("/nutrients")
    @Operation(summary = "Create a nutrient definition", description = "Core nutrient codes require their canonical units")
    public ResponseEntity<APIResponse<NutrientResponse>> createNutrient(@RequestBody @Valid NutrientRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "create nutrient successfully", nutrition.createNutrient(request), true));
    }

    @PutMapping("/foods/{foodId}/nutrients")
    @Operation(summary = "Replace food nutrient facts", description = "Replaces all facts atomically, including for inactive foods; an empty list clears the facts")
    public ResponseEntity<APIResponse<List<FoodNutrientResponse>>> replace(
            @PathVariable UUID foodId, @RequestBody @Valid FoodNutrientsRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "update food nutrients successfully", nutrition.replaceFoodNutrients(foodId, request), true));
    }
}
