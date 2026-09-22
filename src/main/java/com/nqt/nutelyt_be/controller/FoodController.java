package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.model.response.FoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;
import com.nqt.nutelyt_be.service.interfaces.IFood;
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
@RequestMapping("/api/foods")
@Tag(name = "Foods", description = "APIs for searching the active food knowledge catalog")
@SecurityRequirement(name = "api")
@PreAuthorize("hasAnyRole('CLIENT','ADMIN')")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FoodController {
    IFood foodService;
    IRecipe recipeService;

    @Operation(
            summary = "Search foods",
            description = "Searches active foods by name, normalized name, alias, brand or barcode with optional type and category filters"
    )
    @GetMapping
    public ResponseEntity<APIResponse<PageResponse<FoodSummaryResponse>>> search(
            @ParameterObject @ModelAttribute @Valid FoodSearchRequest request
    ) {
        PageResponse<FoodSummaryResponse> response = foodService.search(request);
        return ResponseEntity.ok(APIResponse.response(200, "get foods successfully", response, true));
    }

    @Operation(
            summary = "Get food by barcode",
            description = "Returns the single active food with the exact barcode"
    )
    @GetMapping("/barcode/{barcode}")
    public ResponseEntity<APIResponse<FoodDetailResponse>> getByBarcode(
            @Parameter(description = "Exact barcode, 1-100 characters", required = true)
            @PathVariable String barcode
    ) {
        FoodDetailResponse response = foodService.getByBarcode(barcode);
        return ResponseEntity.ok(APIResponse.response(200, "get food by barcode successfully", response, true));
    }

    @Operation(summary = "Get food details", description = "Returns one active food, its aliases and nutrient facts with their original quantity/unit basis")
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<FoodDetailResponse>> getById(
            @Parameter(description = "Food identifier", required = true) @PathVariable UUID id
    ) {
        FoodDetailResponse response = foodService.getById(id);
        return ResponseEntity.ok(APIResponse.response(200, "get food successfully", response, true));
    }

    @Operation(
            summary = "List recipes for a food",
            description = "Returns active ownerless DATASET or ADMIN recipes for one active food"
    )
    @GetMapping("/{foodId}/recipes")
    public ResponseEntity<APIResponse<PageResponse<RecipeSummaryResponse>>> getRecipes(
            @Parameter(description = "Food identifier", required = true) @PathVariable UUID foodId,
            @ParameterObject @ModelAttribute @Valid RecipeSearchRequest request
    ) {
        PageResponse<RecipeSummaryResponse> response = recipeService.searchByFood(foodId, request);
        return ResponseEntity.ok(APIResponse.response(200, "get food recipes successfully", response, true));
    }
}
