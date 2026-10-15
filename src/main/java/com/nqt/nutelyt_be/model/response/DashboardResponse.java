package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.MealType;
import com.nqt.nutelyt_be.constant.SuitabilityLevel;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record DashboardResponse(LocalDate from, LocalDate to, String timezone, long mealCount,
        int trackedDays, long daysWithMeals, Map<String, NutrientValue> totals,
        Map<String, NutrientValue> averages, Map<String, NutrientTarget> targets,
        TargetAdherence targetAdherence, List<Day> days, List<Warning> warnings,
        List<FoodGroup> foodGroups, List<RecentMeal> recentMeals) {

    public DashboardResponse(LocalDate from, LocalDate to, String timezone, long mealCount,
            Map<String, NutrientValue> totals, List<Day> days) {
        this(from, to, timezone, mealCount, days.size(), days.stream().filter(day -> day.mealCount() > 0).count(),
                totals, Map.of(), Map.of(), new TargetAdherence(0, days.size(), 0), days, List.of(), List.of(), List.of());
    }

    public record NutrientTarget(String unit, BigDecimal min, BigDecimal max, BigDecimal target) {}
    public record TargetAdherence(int achievedDays, int eligibleDays, int percentage) {}
    public record Day(LocalDate date, long mealCount, Map<String, NutrientValue> totals, boolean targetAchieved) {
        public Day(LocalDate date, long mealCount, Map<String, NutrientValue> totals) {
            this(date, mealCount, totals, false);
        }
    }
    public record Warning(String code, String severity, String title, String message, String nutrientCode,
            BigDecimal actual, BigDecimal referenceValue, String unit, int affectedDays) {}
    public record FoodGroup(String code, String label, long mealCount) {}
    public record RecentMeal(UUID mealLogId, UUID analysisId, Instant consumedAt, MealType mealType,
            String dishName, String imageUrl, SuitabilityLevel assessmentLevel, Integer assessmentScore,
            List<Tag> tags, String suggestion) {}
    public record Tag(String code, String label, String severity) {}
}

