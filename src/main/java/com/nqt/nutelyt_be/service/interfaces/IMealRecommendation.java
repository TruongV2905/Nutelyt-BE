package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.request.MealRecommendationRequest;
import com.nqt.nutelyt_be.model.response.MealRecommendationResponse;
import java.util.UUID;
public interface IMealRecommendation {
    MealRecommendationResponse recommend(UUID userId, MealRecommendationRequest request);
}

