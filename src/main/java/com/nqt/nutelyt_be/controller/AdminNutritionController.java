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
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.nqt.nutelyt_be.model.request.ExcelImportRequest;
import io.swagger.v3.oas.annotations.Parameter;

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

    @PostMapping(value = "/units/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import quantity units from Excel", description = "Required headers: code, name, symbol. sheetNumber starts at 1 and defaults to 1")
    public ResponseEntity<APIResponse<NutritionImportResponse>> importUnits(
            @Parameter(description = "Excel file containing unit definitions", required = true)
            @RequestPart("file") MultipartFile file,
            @ParameterObject @ModelAttribute @Valid ExcelImportRequest request) {
        var response = nutrition.importUnits(file, request.getSheetNumber());
        return ResponseEntity.ok(APIResponse.response(200, "import units successfully", response, true));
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

    @PostMapping(value = "/nutrients/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import nutrient definitions from Excel", description = "Required headers: code, name, unit, description. sheetNumber starts at 1 and defaults to 1")
    public ResponseEntity<APIResponse<NutritionImportResponse>> importNutrients(
            @Parameter(description = "Excel file containing nutrient definitions", required = true)
            @RequestPart("file") MultipartFile file,
            @ParameterObject @ModelAttribute @Valid ExcelImportRequest request) {
        var response = nutrition.importNutrients(file, request.getSheetNumber());
        return ResponseEntity.ok(APIResponse.response(200, "import nutrients successfully", response, true));
    }

    @PutMapping("/foods/{foodId}/nutrients")
    @Operation(summary = "Replace food nutrient facts", description = "Replaces all facts atomically, including for inactive foods; an empty list clears the facts")
    public ResponseEntity<APIResponse<List<FoodNutrientResponse>>> replace(
            @PathVariable UUID foodId, @RequestBody @Valid FoodNutrientsRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "update food nutrients successfully", nutrition.replaceFoodNutrients(foodId, request), true));
    }
}
