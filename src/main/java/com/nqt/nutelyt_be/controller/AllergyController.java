package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.request.ExcelImportRequest;
import com.nqt.nutelyt_be.model.request.AllergyRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.AllergyImportResponse;
import com.nqt.nutelyt_be.model.response.AllergyResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.service.interfaces.IAllergy;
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
@RequestMapping("/api/allergies")
@Tag(
        name = "Allergies",
        description = "APIs for browsing and administering the allergy catalog"
)
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AllergyController {
    IAllergy allergyService;

    @Operation(
            summary = "Create an allergy",
            description = "Creates an allergy catalog entry. ADMIN role is required"
    )
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<AllergyResponse>> create(
            @RequestBody @Valid AllergyRequest request
    ) {
        AllergyResponse response = allergyService.create(request);
        return ResponseEntity.status(201)
                .body(APIResponse.response(201, "create allergy successfully", response, true));
    }

    @Operation(
            summary = "Get an allergy",
            description = "Returns one allergy catalog entry by its identifier"
    )
    @GetMapping("/{id}")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<AllergyResponse>> getById(
            @Parameter(description = "Allergy identifier", required = true) @PathVariable UUID id
    ) {
        AllergyResponse response = allergyService.getById(id);
        return ResponseEntity.ok(APIResponse.response(200, "get allergy successfully", response, true));
    }

    @Operation(
            summary = "List allergies",
            description = "Returns a paginated and sorted list of allergy catalog entries"
    )
    @GetMapping
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<PageResponse<AllergyResponse>>> getAll(
            @ParameterObject @ModelAttribute PageRequest request
    ) {
        PageResponse<AllergyResponse> response = allergyService.getAll(request);
        return ResponseEntity.ok(APIResponse.response(200, "get allergies successfully", response, true));
    }

    @Operation(
            summary = "List active allergies",
            description = "Returns active allergies that can be selected during public registration"
    )
    @GetMapping("/active")
    public ResponseEntity<APIResponse<List<AllergyResponse>>> getActive() {
        List<AllergyResponse> response = allergyService.getActive();
        return ResponseEntity.ok(
                APIResponse.response(200, "get active allergies successfully", response, true)
        );
    }

    @Operation(
            summary = "Update an allergy",
            description = "Updates an allergy catalog entry. ADMIN role is required"
    )
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<AllergyResponse>> update(
            @Parameter(description = "Allergy identifier", required = true) @PathVariable UUID id,
            @RequestBody @Valid AllergyRequest request
    ) {
        AllergyResponse response = allergyService.update(id, request);
        return ResponseEntity.ok(APIResponse.response(200, "update allergy successfully", response, true));
    }

    @Operation(
            summary = "Change allergy status",
            description = "Activates or deactivates an allergy entry. ADMIN role is required"
    )
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<AllergyResponse>> updateStatus(
            @Parameter(description = "Allergy identifier", required = true) @PathVariable UUID id,
            @RequestBody @Valid CatalogStatusRequest request
    ) {
        AllergyResponse response = allergyService.updateStatus(id, request.getIsActive());
        return ResponseEntity.ok(
                APIResponse.response(200, "update allergy status successfully", response, true)
        );
    }

    @Operation(
            summary = "Delete an allergy",
            description = "Deletes an unused allergy entry. ADMIN role is required"
    )
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<Object>> delete(
            @Parameter(description = "Allergy identifier", required = true) @PathVariable UUID id
    ) {
        allergyService.delete(id);
        return ResponseEntity.ok(APIResponse.response(200, "delete allergy successfully", null, true));
    }

    @Operation(
            summary = "Import allergies from Excel",
            description = "Validates and imports entries from the selected sheet of an .xlsx or .xls file. sheetNumber starts at 1 and defaults to 1. ADMIN role is required"
    )
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<AllergyImportResponse>> importExcel(
            @Parameter(description = "Excel file containing allergy headers and data rows", required = true)
            @RequestPart("file") MultipartFile file,
            @ParameterObject @ModelAttribute @Valid ExcelImportRequest request
    ) {
        AllergyImportResponse response = allergyService.importExcel(file, request.getSheetNumber());
        return ResponseEntity.ok(
                APIResponse.response(200, "import allergies successfully", response, true)
        );
    }
}
