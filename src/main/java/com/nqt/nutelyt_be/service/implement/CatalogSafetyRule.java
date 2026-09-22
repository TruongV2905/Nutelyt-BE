package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IHealthRule;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class CatalogSafetyRule implements IHealthRule {
    @Override
    public Result evaluate(UserNutritionContext user, List<RecipeIngredient> ingredients, Map<String, NutrientValue> nutrients) {
        List<AssessmentResponse.Observation> observations = new ArrayList<>();
        boolean complete = user.profileAvailable() && user.customAllergies().isEmpty() && !ingredients.isEmpty();
        boolean conflict = false;
        for (RecipeIngredient ingredient : ingredients) {
            if (ingredient.getQuantity() != null && ingredient.getQuantity().signum() == 0) continue;
            var food = ingredient.getFood();
            if (food == null || !Boolean.TRUE.equals(food.getIsActive())) {
                complete = false;
                continue;
            }
            if (!Boolean.TRUE.equals(food.getSafetyReviewed())) complete = false;
            if (food.getAllergies().stream().anyMatch(a -> user.allergyIds().contains(a.getId()))) {
                conflict = true;
                observations.add(new AssessmentResponse.Observation("ALLERGY_CONFLICT", "HIGH",
                        "Nguyên liệu " + food.getName() + " có dị ứng đã ghi trong hồ sơ.", null, null, null, -40));
            }
            if (user.dietCode() != null && food.getIncompatibleDietCodes().contains(user.dietCode())) {
                conflict = true;
                observations.add(new AssessmentResponse.Observation("DIET_CONFLICT", "HIGH",
                        "Nguyên liệu " + food.getName() + " chưa phù hợp với chế độ ăn đã chọn.", null, null, null, -30));
            }
        }
        if (!complete) observations.add(new AssessmentResponse.Observation("SAFETY_DATA_INCOMPLETE", "UNKNOWN",
                "Chưa đủ dữ liệu để đối chiếu toàn bộ dị ứng và chế độ ăn.", null, null, null, 0));
        return new Result(observations, conflict, complete);
    }
}
