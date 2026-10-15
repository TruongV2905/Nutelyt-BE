package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IHealthRule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;

@Service @RequiredArgsConstructor
public class HealthRuleEngine {
    private final List<IHealthRule> rules;
    public AssessmentResponse evaluate(UserNutritionContext user, List<RecipeIngredient> ingredients,
            Map<String, NutrientValue> nutrients) {
        return evaluate(user, ingredients, nutrients, false);
    }

    public AssessmentResponse evaluateExternal(UserNutritionContext user, List<RecipeIngredient> ingredients,
            Map<String, NutrientValue> nutrients) {
        return evaluate(user, ingredients, nutrients, true);
    }

    private AssessmentResponse evaluate(UserNutritionContext user, List<RecipeIngredient> ingredients,
            Map<String, NutrientValue> nutrients, boolean externalIngredients) {
        var observations = new ArrayList<AssessmentResponse.Observation>();
        // Each health rule owns the completeness of the nutrients it actually uses.
        // Missing unrelated display nutrients must not suppress an otherwise valid assessment.
        boolean complete = user.profileAvailable() && !nutrients.isEmpty();
        boolean safetyComplete = false;
        boolean conflict = false;
        for (IHealthRule rule : rules) {
            var result = rule.evaluate(user, ingredients, nutrients);
            observations.addAll(result.observations());
            conflict |= result.hardConflict();
            if (!externalIngredients || !(rule instanceof CatalogSafetyRule)) complete &= result.complete();
            if (rule instanceof CatalogSafetyRule) safetyComplete = result.complete();
        }
        if (nutrients.isEmpty() || nutrients.values().stream().anyMatch(n -> n.amount() == null))
            observations.add(new AssessmentResponse.Observation("NUTRITION_INCOMPLETE", "UNKNOWN",
                    "Một số dữ liệu dinh dưỡng chưa xác định.", null, null, null, 0));
        Integer score = complete ? Math.clamp(100 + observations.stream()
                .mapToInt(AssessmentResponse.Observation::scoreDelta).sum(), 0, 100) : null;
        SuitabilityLevel level = suitabilityLevel(score, conflict, observations);
        return new AssessmentResponse(score, level, conflict, safetyComplete, List.copyOf(observations));
    }

    private SuitabilityLevel suitabilityLevel(Integer score, boolean hardConflict,
            List<AssessmentResponse.Observation> observations) {
        if (hardConflict) return SuitabilityLevel.LESS_SUITABLE;
        int knownPenalty = observations.stream()
                .mapToInt(observation -> Math.max(0, -observation.scoreDelta()))
                .sum();
        if (knownPenalty > 0) {
            int knownRiskScore = Math.clamp(100 - knownPenalty, 0, 100);
            return knownRiskScore < 50 ? SuitabilityLevel.LESS_SUITABLE : SuitabilityLevel.CONSIDER;
        }
        if (score == null) return SuitabilityLevel.UNKNOWN;
        return score >= 85 ? SuitabilityLevel.VERY_SUITABLE
                : score >= 70 ? SuitabilityLevel.SUITABLE
                : score >= 50 ? SuitabilityLevel.CONSIDER : SuitabilityLevel.LESS_SUITABLE;
    }
}
