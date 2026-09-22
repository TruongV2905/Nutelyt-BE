package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;
import com.nqt.nutelyt_be.service.interfaces.IRecipe;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/recipes")
@Tag(name = "Recipes", description = "APIs for searching public food recipes")
@SecurityRequirement(name = "api")
@PreAuthorize("hasAnyRole('CLIENT','ADMIN')")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RecipeController {
    IRecipe recipeService;

    @Operation(
            summary = "Search recipes",
            description = "Searches active ownerless DATASET or ADMIN recipes by recipe, dish or ingredient name"
    )
    @GetMapping
    public ResponseEntity<APIResponse<PageResponse<RecipeSummaryResponse>>> search(
            @ParameterObject @ModelAttribute @Valid RecipeSearchRequest request
    ) {
        PageResponse<RecipeSummaryResponse> response = recipeService.search(request);
        return ResponseEntity.ok(APIResponse.response(200, "get recipes successfully", response, true));
    }

    @Operation(
            summary = "Get recipe details",
            description = "Returns a public recipe for an active food, ordered ingredients, available steps and backend-calculated nutrition; unavailable values remain unknown"
    )
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<RecipeDetailResponse>> getById(
            @Parameter(description = "Recipe identifier", required = true) @PathVariable UUID id
    ) {
        RecipeDetailResponse response = recipeService.getById(id);
        return ResponseEntity.ok(APIResponse.response(200, "get recipe successfully", response, true));
    }
}
