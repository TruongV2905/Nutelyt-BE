package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.DataConfidence;
import com.nqt.nutelyt_be.model.response.DashboardResponse;
import com.nqt.nutelyt_be.model.response.NutrientValue;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MealLogServiceDashboardTest {

    @Test
    void averagesKeepAvailableChartDataWhenAnotherDayHasIncompleteNutrition() {
        LocalDate monday = LocalDate.of(2026, 10, 12);
        List<DashboardResponse.Day> days = new ArrayList<>();
        days.add(day(monday, 1, new NutrientValue("kcal", new BigDecimal("700"), DataConfidence.ESTIMATED)));
        days.add(day(monday.plusDays(1), 1, new NutrientValue("kcal", null, DataConfidence.UNKNOWN)));
        for (int offset = 2; offset < 7; offset++) {
            days.add(day(monday.plusDays(offset), 0,
                    new NutrientValue("kcal", BigDecimal.ZERO, DataConfidence.KNOWN)));
        }

        NutrientValue average = MealLogService.averages(days).get("ENERGY");

        assertEquals(new BigDecimal("100.0000"), average.amount());
        assertEquals(DataConfidence.ESTIMATED, average.confidence());
    }

    @Test
    void chartTotalsKeepMacrosAvailableWhenOneMealHasIncompleteNutrition() {
        Map<String, NutrientValue> completeMeal = Map.of(
                "CARBOHYDRATE", value("45"),
                "PROTEIN", value("30"),
                "FAT", value("12"));
        Map<String, NutrientValue> incompleteMeal = Map.of(
                "CARBOHYDRATE", value("20"),
                "PROTEIN", value("10"));

        Map<String, NutrientValue> totals = MealLogService.aggregateSnapshots(
                List.of(completeMeal, incompleteMeal));

        assertEquals(new BigDecimal("65"), totals.get("CARBOHYDRATE").amount());
        assertEquals(new BigDecimal("40"), totals.get("PROTEIN").amount());
        assertEquals(new BigDecimal("12"), totals.get("FAT").amount());
        assertEquals(DataConfidence.ESTIMATED, totals.get("FAT").confidence());
    }

    @Test
    void targetAdherenceAlwaysReturnsSevenDayCountsAndPercentageIncludingZero() {
        LocalDate monday = LocalDate.of(2026, 10, 12);
        List<DashboardResponse.Day> days = new ArrayList<>();
        for (int offset = 0; offset < 7; offset++) {
            days.add(new DashboardResponse.Day(monday.plusDays(offset), offset + 1L, Map.of(), offset < 3));
        }

        DashboardResponse.TargetAdherence adherence = MealLogService.targetAdherence(days, 7);
        DashboardResponse.TargetAdherence empty = MealLogService.targetAdherence(
                days.stream().map(day -> new DashboardResponse.Day(
                        day.date(), day.mealCount(), day.totals(), false)).toList(), 7);

        assertEquals(3, adherence.achievedDays());
        assertEquals(7, adherence.eligibleDays());
        assertEquals(43, adherence.percentage());
        assertEquals(0, empty.achievedDays());
        assertEquals(0, empty.percentage());
    }

    @Test
    void nutritionTargetRequiresEnergyAndAllThreeMacrosWithinRange() {
        Map<String, DashboardResponse.NutrientTarget> targets = Map.of(
                "ENERGY", target("kcal", "1800", "2000"),
                "CARBOHYDRATE", target("g", "200", "240"),
                "PROTEIN", target("g", "60", "80"),
                "FAT", target("g", "50", "70"));
        Map<String, NutrientValue> totals = Map.of(
                "ENERGY", value("kcal", "1900"),
                "CARBOHYDRATE", value("g", "220"),
                "PROTEIN", value("g", "70"),
                "FAT", value("g", "60"));

        assertEquals(true, MealLogService.withinNutritionTargets(totals, targets));

        Map<String, NutrientValue> excessiveFat = new java.util.HashMap<>(totals);
        excessiveFat.put("FAT", value("g", "75"));
        assertEquals(false, MealLogService.withinNutritionTargets(excessiveFat, targets));
    }

    private DashboardResponse.Day day(LocalDate date, long mealCount, NutrientValue energy) {
        return new DashboardResponse.Day(date, mealCount, Map.of("ENERGY", energy), false);
    }

    private NutrientValue value(String amount) {
        return value("g", amount);
    }

    private NutrientValue value(String unit, String amount) {
        return new NutrientValue(unit, new BigDecimal(amount), DataConfidence.KNOWN);
    }

    private DashboardResponse.NutrientTarget target(String unit, String min, String max) {
        BigDecimal minimum = new BigDecimal(min);
        BigDecimal maximum = new BigDecimal(max);
        return new DashboardResponse.NutrientTarget(unit, minimum, maximum,
                minimum.add(maximum).divide(BigDecimal.TWO));
    }
}
