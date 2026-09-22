package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeSearchRequest;
import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.response.AdminRecipeResponse;
import com.nqt.nutelyt_be.model.response.AdminRecipeSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;

import java.util.UUID;

public interface IRecipe {
    PageResponse<RecipeSummaryResponse> search(RecipeSearchRequest request);

    PageResponse<RecipeSummaryResponse> searchByFood(UUID foodId, RecipeSearchRequest request);

    RecipeDetailResponse getById(UUID id);

    PageResponse<AdminRecipeSummaryResponse> searchAdmin(AdminRecipeSearchRequest request);

    AdminRecipeResponse getAdminById(UUID id);

    AdminRecipeResponse create(AdminRecipeRequest request);

    AdminRecipeResponse update(UUID id, AdminRecipeRequest request);

    AdminRecipeResponse updateStatus(UUID id, CatalogStatusRequest request);

    void delete(UUID id);
}
