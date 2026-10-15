package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import java.util.UUID;
public interface IFoodAnalysis {
    FoodAnalysisResponse analyze(UUID userId, FoodAnalysisRequest request);
    FoodAnalysisResponse analyzeEatingOutImage(UUID userId, EatingOutImageAnalysisRequest request);
    EatingOutRecognitionResponse recognizeEatingOutImage(UUID userId, EatingOutRecognitionRequest request);
    EatingOutIngredientDraftResponse confirmEatingOutDish(UUID userId, UUID draftId);
    FoodAnalysisResponse analyzeEatingOutDraft(UUID userId, UUID draftId, EatingOutDraftAnalysisRequest request);
    EatingOutMealConfirmationResponse confirmEatingOutMeal(UUID userId, UUID draftId,
            EatingOutMealConfirmationRequest request);
    FoodAnalysisResponse get(UUID userId, UUID id);
    PageResponse<FoodAnalysisResponse> history(UUID userId, HistoryRequest request);
    AiResult eatingOutGuidance(UUID userId, UUID id);
}
