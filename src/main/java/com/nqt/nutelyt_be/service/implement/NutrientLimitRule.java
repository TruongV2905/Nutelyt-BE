package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.NutrientCodes;
import com.nqt.nutelyt_be.constant.NutrientComparison;
import com.nqt.nutelyt_be.repository.NutrientRuleRepository;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IHealthRule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Component @RequiredArgsConstructor
public class NutrientLimitRule implements IHealthRule {
    private final NutrientRuleRepository repository;
    @Override
    @Transactional(readOnly = true)
    public Result evaluate(UserNutritionContext user, List<RecipeIngredient> ingredients, Map<String, NutrientValue> nutrients) {
        List<AssessmentResponse.Observation> result = new ArrayList<>();
        Set<String> coveredConditions = new HashSet<>();
        boolean coveredGoal = user.goalCode() == null;
        boolean complete = true;
        for (var rule : repository.findAllByOrderByCodeAsc()) {
            boolean applies = (rule.getConditionCodes().isEmpty() && rule.getGoalCodes().isEmpty())
                    || !Collections.disjoint(rule.getConditionCodes(), user.medicalConditionCodes())
                    || (user.goalCode() != null && rule.getGoalCodes().contains(user.goalCode()));
            if (!applies) continue;
            coveredConditions.addAll(rule.getConditionCodes());
            coveredGoal |= user.goalCode() != null && rule.getGoalCodes().contains(user.goalCode());
            NutrientValue value = nutrients.get(rule.getNutrientCode());
            String canonicalCode = NutrientCodes.canonical(rule.getNutrientCode());
            if ((value == null || value.amount() == null) && !canonicalCode.equals(rule.getNutrientCode())) {
                NutrientValue canonicalValue = nutrients.get(canonicalCode);
                if (canonicalValue != null && canonicalValue.amount() != null) value = canonicalValue;
            }
            if (value == null || value.amount() == null || !rule.getUnit().equals(value.unit())) {
                complete = false;
                result.add(new AssessmentResponse.Observation(rule.getCode() + "_UNKNOWN", "UNKNOWN",
                        "Chưa đủ dữ liệu " + rule.getNutrientCode() + " để đối chiếu.", null,
                        rule.getReferencePerMeal(), rule.getUnit(), 0));
            } else if (rule.getComparison() == NutrientComparison.ABOVE
                    ? value.amount().compareTo(rule.getReferencePerMeal()) > 0
                    : value.amount().compareTo(rule.getReferencePerMeal()) < 0) {
                result.add(new AssessmentResponse.Observation(rule.getCode(), "CAUTION",
                        "Có thể cân nhắc lượng " + rule.getNutrientCode() + " theo tham chiếu: " + rule.getReference(),
                        value.amount(), rule.getReferencePerMeal(), value.unit(), -rule.getPenalty()));
            }
        }
        if (!coveredConditions.containsAll(user.medicalConditionCodes())) {
            complete = false;
            result.add(new AssessmentResponse.Observation("MEDICAL_RULES_UNAVAILABLE", "UNKNOWN",
                    "Chưa có quy tắc đã cấu hình cho toàn bộ tình trạng sức khỏe trong hồ sơ.", null, null, null, 0));
        }
        if (!coveredGoal) {
            complete = false;
            result.add(new AssessmentResponse.Observation("GOAL_RULES_UNAVAILABLE", "UNKNOWN",
                    "Chưa có tham chiếu dinh dưỡng đã cấu hình cho mục tiêu trong hồ sơ.", null, null, null, 0));
        }
        return new Result(result, false, complete);
    }
}
