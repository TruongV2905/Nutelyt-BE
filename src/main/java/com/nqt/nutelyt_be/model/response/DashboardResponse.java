package com.nqt.nutelyt_be.model.response;
import java.time.LocalDate;
import java.util.*;
public record DashboardResponse(LocalDate from, LocalDate to, String timezone, long mealCount,
        Map<String, NutrientValue> totals, List<Day> days) {
    public record Day(LocalDate date, long mealCount, Map<String, NutrientValue> totals) {}
}

