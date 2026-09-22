package com.nqt.nutelyt_be.model.response;
import java.util.UUID;
public record RecipeAdjustmentResponse(UUID id, FoodAnalysisResponse before, FoodAnalysisResponse after, AiResult ai) {}

