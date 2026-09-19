package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.request.ExcelImportRequest;
import com.nqt.nutelyt_be.model.request.DietRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.DietImportResponse;
import com.nqt.nutelyt_be.model.response.DietResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.service.interfaces.IDiet;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/diets")
@Tag(name = "Diets", description = "APIs for browsing and administering the diet catalog")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class DietController {
    IDiet dietService;

    @Operation(summary = "Create a diet", description = "Creates a diet catalog entry. ADMIN role is required")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<DietResponse>> create(@RequestBody @Valid DietRequest request) {
        DietResponse response = dietService.create(request);
        return ResponseEntity.status(201)
                .body(APIResponse.response(201, "create diet successfully", response, true));
    }

    @Operation(summary = "Get a diet", description = "Returns one diet catalog entry by its identifier")
    @GetMapping("/{id}")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<DietResponse>> getById(
            @Parameter(description = "Diet identifier", required = true) @PathVariable UUID id
    ) {
        DietResponse response = dietService.getById(id);
        return ResponseEntity.ok(APIResponse.response(200, "get diet successfully", response, true));
    }

    @Operation(summary = "List diets", description = "Returns a paginated and sorted list of diet catalog entries")
    @GetMapping
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<PageResponse<DietResponse>>> getAll(
            @ParameterObject @ModelAttribute PageRequest request
    ) {
        PageResponse<DietResponse> response = dietService.getAll(request);
        return ResponseEntity.ok(APIResponse.response(200, "get diets successfully", response, true));
    }

    @Operation(
            summary = "List active diets",
            description = "Returns active diets that can be selected during public registration"
    )
    @GetMapping("/active")
    public ResponseEntity<APIResponse<List<DietResponse>>> getActive() {
        List<DietResponse> response = dietService.getActive();
        return ResponseEntity.ok(APIResponse.response(200, "get active diets successfully", response, true));
    }

    @Operation(summary = "Update a diet", description = "Updates a diet catalog entry. ADMIN role is required")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<DietResponse>> update(
            @Parameter(description = "Diet identifier", required = true) @PathVariable UUID id,
            @RequestBody @Valid DietRequest request
    ) {
        DietResponse response = dietService.update(id, request);
        return ResponseEntity.ok(APIResponse.response(200, "update diet successfully", response, true));
    }

    @Operation(
            summary = "Change diet status",
            description = "Activates or deactivates a diet catalog entry. ADMIN role is required"
    )
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<DietResponse>> updateStatus(
            @Parameter(description = "Diet identifier", required = true) @PathVariable UUID id,
            @RequestBody @Valid CatalogStatusRequest request
    ) {
        DietResponse response = dietService.updateStatus(id, request.getIsActive());
        return ResponseEntity.ok(APIResponse.response(200, "update diet status successfully", response, true));
    }

    @Operation(summary = "Delete a diet", description = "Deletes an unused diet. ADMIN role is required")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<Object>> delete(
            @Parameter(description = "Diet identifier", required = true) @PathVariable UUID id
    ) {
        dietService.delete(id);
        return ResponseEntity.ok(APIResponse.response(200, "delete diet successfully", null, true));
    }

    @Operation(
            summary = "Import diets from Excel",
            description = "Validates and imports diet entries from the selected sheet of an .xlsx or .xls file. sheetNumber starts at 1 and defaults to 1. ADMIN role is required"
    )
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<DietImportResponse>> importExcel(
            @Parameter(description = "Excel file containing diet headers and data rows", required = true)
            @RequestPart("file") MultipartFile file,
            @ParameterObject @ModelAttribute @Valid ExcelImportRequest request
    ) {
        DietImportResponse response = dietService.importExcel(file, request.getSheetNumber());
        return ResponseEntity.ok(APIResponse.response(200, "import diets successfully", response, true));
    }
}
