package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.response.NutrientValue;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface ILogMeal {
    Result analyze(MultipartFile image);
    Recognition recognize(MultipartFile image);
    IngredientResult confirmRecognizedDishes(Recognition recognition);
    Result analyzeConfirmedIngredients(IngredientResult confirmed, List<Ingredient> ingredients);

    record Recognition(long imageId, String dishName, List<FoodItem> items) {
    }

    record FoodItem(String position, List<Candidate> candidates) {
    }

    record Candidate(long classId, String name, BigDecimal probability) {
    }

    record IngredientResult(long imageId, String dishName, List<Ingredient> ingredients) {
    }

    record Result(long imageId, String dishName, List<Ingredient> ingredients,
            Map<String, NutrientValue> nutrients) {
    }

    record Ingredient(String key, String foodItemPosition, Long providerId, Long barcodeClassId,
            String name, BigDecimal amount, String unit) {
        public Ingredient(String name, BigDecimal amount, String unit) {
            this(null, null, null, null, name, amount, unit);
        }
    }
}
