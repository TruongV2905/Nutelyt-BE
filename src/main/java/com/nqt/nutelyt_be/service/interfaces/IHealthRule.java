package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.model.response.*;
import java.util.*;
public interface IHealthRule {
    Result evaluate(UserNutritionContext user, List<RecipeIngredient> ingredients, Map<String, NutrientValue> nutrients);
    record Result(List<AssessmentResponse.Observation> observations, boolean hardConflict, boolean complete) {}
}

