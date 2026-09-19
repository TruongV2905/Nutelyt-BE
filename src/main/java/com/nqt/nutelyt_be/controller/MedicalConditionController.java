package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.request.ExcelImportRequest;
import com.nqt.nutelyt_be.model.request.MedicalConditionRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.MedicalConditionImportResponse;
import com.nqt.nutelyt_be.model.response.MedicalConditionResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.service.interfaces.IMedicalCondition;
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
@RequestMapping("/api/medical-conditions")
@Tag(
        name = "Medical Conditions",
        description = "APIs for browsing and administering the medical-condition catalog"
)
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MedicalConditionController {
    IMedicalCondition medicalConditionService;

    @Operation(
            summary = "Create a medical condition",
            description = "Creates a medical-condition catalog entry. ADMIN role is required"
    )
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<MedicalConditionResponse>> create(
            @RequestBody @Valid MedicalConditionRequest request
    ) {
        MedicalConditionResponse response = medicalConditionService.create(request);
        return ResponseEntity.status(201)
                .body(APIResponse.response(201, "create medical condition successfully", response, true));
    }

    @Operation(
            summary = "Get a medical condition",
            description = "Returns one medical-condition catalog entry by its identifier"
    )
    @GetMapping("/{id}")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<MedicalConditionResponse>> getById(
            @Parameter(description = "Medical-condition identifier", required = true) @PathVariable UUID id
    ) {
        MedicalConditionResponse response = medicalConditionService.getById(id);
        return ResponseEntity.ok(APIResponse.response(200, "get medical condition successfully", response, true));
    }

    @Operation(
            summary = "List medical conditions",
            description = "Returns a paginated and sorted list of medical-condition catalog entries"
    )
    @GetMapping
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<PageResponse<MedicalConditionResponse>>> getAll(
            @ParameterObject @ModelAttribute PageRequest request
    ) {
        PageResponse<MedicalConditionResponse> response = medicalConditionService.getAll(request);
        return ResponseEntity.ok(APIResponse.response(200, "get medical conditions successfully", response, true));
    }

    @Operation(
            summary = "List active medical conditions",
            description = "Returns active medical conditions that can be selected during public registration"
    )
    @GetMapping("/active")
    public ResponseEntity<APIResponse<List<MedicalConditionResponse>>> getActive() {
        List<MedicalConditionResponse> response = medicalConditionService.getActive();
        return ResponseEntity.ok(
                APIResponse.response(200, "get active medical conditions successfully", response, true)
        );
    }

    @Operation(
            summary = "Update a medical condition",
            description = "Updates a medical-condition catalog entry. ADMIN role is required"
    )
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<MedicalConditionResponse>> update(
            @Parameter(description = "Medical-condition identifier", required = true) @PathVariable UUID id,
            @RequestBody @Valid MedicalConditionRequest request
    ) {
        MedicalConditionResponse response = medicalConditionService.update(id, request);
        return ResponseEntity.ok(APIResponse.response(200, "update medical condition successfully", response, true));
    }

    @Operation(
            summary = "Change medical-condition status",
            description = "Activates or deactivates a medical-condition entry. ADMIN role is required"
    )
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<MedicalConditionResponse>> updateStatus(
            @Parameter(description = "Medical-condition identifier", required = true) @PathVariable UUID id,
            @RequestBody @Valid CatalogStatusRequest request
    ) {
        MedicalConditionResponse response = medicalConditionService.updateStatus(id, request.getIsActive());
        return ResponseEntity.ok(
                APIResponse.response(200, "update medical-condition status successfully", response, true)
        );
    }

    @Operation(
            summary = "Delete a medical condition",
            description = "Deletes an unused medical-condition entry. ADMIN role is required"
    )
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<Object>> delete(
            @Parameter(description = "Medical-condition identifier", required = true) @PathVariable UUID id
    ) {
        medicalConditionService.delete(id);
        return ResponseEntity.ok(APIResponse.response(200, "delete medical condition successfully", null, true));
    }

    @Operation(
            summary = "Import medical conditions from Excel",
            description = "Validates and imports entries from the selected sheet of an .xlsx or .xls file. sheetNumber starts at 1 and defaults to 1. ADMIN role is required"
    )
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<MedicalConditionImportResponse>> importExcel(
            @Parameter(description = "Excel file containing medical-condition headers and data rows", required = true)
            @RequestPart("file") MultipartFile file,
            @ParameterObject @ModelAttribute @Valid ExcelImportRequest request
    ) {
        MedicalConditionImportResponse response = medicalConditionService.importExcel(file, request.getSheetNumber());
        return ResponseEntity.ok(
                APIResponse.response(200, "import medical conditions successfully", response, true)
        );
    }
}
