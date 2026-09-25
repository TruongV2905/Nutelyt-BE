package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.INutrientRule;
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
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/nutrient-rules")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "api")
@Tag(name = "Nutrient Rules", description = "ADMIN management of persisted nutrition assessment rules")
public class NutrientRuleController {
    private final INutrientRule service;

    @PostMapping
    @Operation(summary = "Create a nutrient rule")
    public ResponseEntity<APIResponse<NutrientRuleResponse>> create(@RequestBody @Valid NutrientRuleRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "create nutrient rule successfully", service.create(request), true));
    }

    @GetMapping
    @Operation(summary = "List nutrient rules", description = "Paginated list; default sort is code. ADMIN only.")
    public ResponseEntity<APIResponse<PageResponse<NutrientRuleResponse>>> getAll(@ParameterObject @ModelAttribute PageRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "get nutrient rules successfully", service.getAll(request), true));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a nutrient rule")
    public ResponseEntity<APIResponse<NutrientRuleResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(APIResponse.response(200, "get nutrient rule successfully", service.getById(id), true));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a nutrient rule")
    public ResponseEntity<APIResponse<NutrientRuleResponse>> update(@PathVariable UUID id, @RequestBody @Valid NutrientRuleRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "update nutrient rule successfully", service.update(id, request), true));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a nutrient rule")
    public ResponseEntity<APIResponse<Object>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(APIResponse.response(200, "delete nutrient rule successfully", null, true));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import nutrient rules from Excel", description = "Creates all rules atomically from .xlsx/.xls. Duplicate codes are rejected. sheetNumber starts at 1, default 1.")
    public ResponseEntity<APIResponse<NutrientRuleImportResponse>> importExcel(
            @RequestPart("file") MultipartFile file, @ParameterObject @ModelAttribute @Valid ExcelImportRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "import nutrient rules successfully",
                service.importExcel(file, request.getSheetNumber()), true));
    }
}
