package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.HealthGoalRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.request.ExcelImportRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.HealthGoalImportResponse;
import com.nqt.nutelyt_be.model.response.HealthGoalResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.service.interfaces.IHealthGoal;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/health-goals")
@Tag(
        name = "Health Goals",
        description = "APIs for browsing and administering the health-goal catalog"
)
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HealthGoalController {
    IHealthGoal healthGoalService;

    @Operation(
            summary = "Create a health goal",
            description = "Creates a health-goal catalog entry. ADMIN role is required"
    )
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<HealthGoalResponse>> create(@RequestBody @Valid HealthGoalRequest request) {
        HealthGoalResponse response = healthGoalService.create(request);
        return ResponseEntity.status(201)
                .body(APIResponse.response(201, "create health goal successfully", response, true));
    }

    @Operation(
            summary = "Get a health goal",
            description = "Returns one health-goal catalog entry by its identifier"
    )
    @GetMapping("/{id}")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<HealthGoalResponse>> getById(
            @Parameter(description = "Health-goal identifier", required = true)
            @PathVariable UUID id
    ) {
        HealthGoalResponse response = healthGoalService.getById(id);
        return ResponseEntity.ok(APIResponse.response(200, "get health goal successfully", response, true));
    }

    @Operation(
            summary = "List health goals",
            description = "Returns a paginated and sorted list of health-goal catalog entries"
    )
    @GetMapping
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<PageResponse<HealthGoalResponse>>> getAll(
            @ParameterObject @ModelAttribute PageRequest request
    ) {
        PageResponse<HealthGoalResponse> response = healthGoalService.getAll(request);
        return ResponseEntity.ok(APIResponse.response(200, "get health goals successfully", response, true));
    }

    @Operation(
            summary = "List active health goals",
            description = "Returns active health goals that can be selected during public registration"
    )
    @GetMapping("/active")
    public ResponseEntity<APIResponse<List<HealthGoalResponse>>> getActive() {
        List<HealthGoalResponse> response = healthGoalService.getActive();
        return ResponseEntity.ok(APIResponse.response(200, "get active health goals successfully", response, true));
    }

    @Operation(
            summary = "Update a health goal",
            description = "Updates an existing health-goal catalog entry. ADMIN role is required"
    )
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<HealthGoalResponse>> update(
            @Parameter(description = "Health-goal identifier", required = true)
            @PathVariable UUID id,
            @RequestBody @Valid HealthGoalRequest request
    ) {
        HealthGoalResponse response = healthGoalService.update(id, request);
        return ResponseEntity.ok(APIResponse.response(200, "update health goal successfully", response, true));
    }

    @Operation(
            summary = "Change health-goal status",
            description = "Activates or deactivates a health-goal catalog entry. ADMIN role is required"
    )
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<HealthGoalResponse>> updateStatus(
            @Parameter(description = "Health-goal identifier", required = true)
            @PathVariable UUID id,
            @RequestBody @Valid CatalogStatusRequest request
    ) {
        HealthGoalResponse response = healthGoalService.updateStatus(id, request.getIsActive());
        return ResponseEntity.ok(APIResponse.response(200, "update health-goal status successfully", response, true));
    }

    @Operation(
            summary = "Delete a health goal",
            description = "Deletes a health-goal catalog entry. ADMIN role is required"
    )
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<Object>> delete(
            @Parameter(description = "Health-goal identifier", required = true)
            @PathVariable UUID id
    ) {
        healthGoalService.delete(id);
        return ResponseEntity.ok(APIResponse.response(200, "delete health goal successfully", null, true));
    }

    @Operation(
            summary = "Import health goals from Excel",
            description = "Validates and imports health-goal entries from the selected sheet of an .xlsx or .xls file. sheetNumber starts at 1 and defaults to 1. ADMIN role is required"
    )
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "api")
    public ResponseEntity<APIResponse<HealthGoalImportResponse>> importExcel(
            @Parameter(
                    description = "Excel file containing the required health-goal headers and data rows",
                    required = true
            )
            @RequestPart("file") MultipartFile file,
            @ParameterObject @ModelAttribute @Valid ExcelImportRequest request
    ) {
        HealthGoalImportResponse response = healthGoalService.importExcel(file, request.getSheetNumber());
        return ResponseEntity.ok(APIResponse.response(200, "import health goals successfully", response, true));
    }
}
