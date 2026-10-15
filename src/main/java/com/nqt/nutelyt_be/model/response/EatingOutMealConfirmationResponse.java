package com.nqt.nutelyt_be.model.response;

public record EatingOutMealConfirmationResponse(
        FoodAnalysisResponse analysis,
        MealLogResponse mealLog) {
}
