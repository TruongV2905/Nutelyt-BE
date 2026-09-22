package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;

import java.util.UUID;

public interface IRecipe {
    PageResponse<RecipeSummaryResponse> search(RecipeSearchRequest request);

    PageResponse<RecipeSummaryResponse> searchByFood(UUID foodId, RecipeSearchRequest request);

    RecipeDetailResponse getById(UUID id);
}
