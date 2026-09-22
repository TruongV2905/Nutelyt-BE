package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.AdminFoodRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodSearchRequest;
import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.AdminFoodResponse;
import com.nqt.nutelyt_be.model.response.AdminFoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.service.interfaces.IFood;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/foods")
@Tag(name = "Admin Foods", description = "Manage food metadata, aliases and catalog safety data")
@SecurityRequirement(name = "api")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminFoodController {
    private final IFood foodService;

    @Operation(summary = "Search all foods", description = "Includes inactive foods unless isActive is supplied")
    @GetMapping
    public ResponseEntity<APIResponse<PageResponse<AdminFoodSummaryResponse>>> search(
            @ParameterObject @ModelAttribute @Valid AdminFoodSearchRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "get foods successfully", foodService.searchAdmin(request), true));
    }

    @Operation(summary = "Get a food for administration", description = "Includes inactive foods and safety metadata")
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<AdminFoodResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(APIResponse.response(200, "get food successfully", foodService.getAdminById(id), true));
    }

    @Operation(summary = "Create a food", description = "Creates an ADMIN food; nutrient facts are managed separately")
    @PostMapping
    public ResponseEntity<APIResponse<AdminFoodResponse>> create(@RequestBody @Valid AdminFoodRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "create food successfully", foodService.create(request), true));
    }

    @Operation(summary = "Update a food", description = "Replaces metadata, aliases and safety references while preserving source identity")
    @PutMapping("/{id}")
    public ResponseEntity<APIResponse<AdminFoodResponse>> update(@PathVariable UUID id,
            @RequestBody @Valid AdminFoodRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "update food successfully", foodService.update(id, request), true));
    }

    @Operation(summary = "Change food status", description = "Activates or deactivates an existing food")
    @PatchMapping("/{id}/status")
    public ResponseEntity<APIResponse<AdminFoodResponse>> updateStatus(@PathVariable UUID id,
            @RequestBody @Valid CatalogStatusRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "update food status successfully",
                foodService.updateStatus(id, request.getIsActive()), true));
    }

    @Operation(summary = "Deactivate a food", description = "Soft deletes the food and retains recipes, facts and historical references")
    @DeleteMapping("/{id}")
    public ResponseEntity<APIResponse<Object>> delete(@PathVariable UUID id) {
        foodService.delete(id);
        return ResponseEntity.ok(APIResponse.response(200, "delete food successfully", null, true));
    }
}
