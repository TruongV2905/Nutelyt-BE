package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.request.RecipeAdjustmentRequest;
import com.nqt.nutelyt_be.model.response.RecipeAdjustmentResponse;
import java.util.UUID;
public interface IRecipeAdjustment {
    RecipeAdjustmentResponse adjust(UUID userId, UUID analysisId, RecipeAdjustmentRequest request);
    RecipeAdjustmentResponse get(UUID userId, UUID adjustmentId);
}

