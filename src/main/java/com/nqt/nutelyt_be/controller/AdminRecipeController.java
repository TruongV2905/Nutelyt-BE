package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.AdminRecipeRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeSearchRequest;
import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.AdminRecipeResponse;
import com.nqt.nutelyt_be.model.response.AdminRecipeSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.service.interfaces.IRecipe;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/recipes")
@Tag(name = "Admin Recipes", description = "Manage ownerless DATASET and ADMIN catalog recipes")
@SecurityRequirement(name = "api")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminRecipeController {
    private final IRecipe service;

    @GetMapping
    @Operation(summary = "Search catalog recipes including inactive recipes")
    public ResponseEntity<APIResponse<PageResponse<AdminRecipeSummaryResponse>>> search(
            @ParameterObject @ModelAttribute @Valid AdminRecipeSearchRequest request
    ) {
        return ResponseEntity.ok(APIResponse.response(200, "get recipes successfully", service.searchAdmin(request), true));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an active or inactive catalog recipe")
    public ResponseEntity<APIResponse<AdminRecipeResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(APIResponse.response(200, "get recipe successfully", service.getAdminById(id), true));
    }

    @PostMapping
    @Operation(summary = "Create an ADMIN recipe for an active dish")
    public ResponseEntity<APIResponse<AdminRecipeResponse>> create(@RequestBody @Valid AdminRecipeRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "recipe created successfully", service.create(request), true));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace catalog recipe fields, ingredients and steps", description = "Preserves source identity and historical analysis snapshots")
    public ResponseEntity<APIResponse<AdminRecipeResponse>> update(
            @PathVariable UUID id, @RequestBody @Valid AdminRecipeRequest request
    ) {
        return ResponseEntity.ok(APIResponse.response(200, "recipe updated successfully", service.update(id, request), true));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or deactivate a catalog recipe")
    public ResponseEntity<APIResponse<AdminRecipeResponse>> updateStatus(
            @PathVariable UUID id, @RequestBody @Valid CatalogStatusRequest request
    ) {
        return ResponseEntity.ok(APIResponse.response(200, "recipe status updated successfully", service.updateStatus(id, request), true));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete a catalog recipe", description = "Sets isActive=false and preserves ingredients, steps and historical references")
    public ResponseEntity<APIResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(APIResponse.response(200, "recipe deleted successfully", null, true));
    }
}
