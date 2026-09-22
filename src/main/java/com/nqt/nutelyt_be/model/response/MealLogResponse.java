package com.nqt.nutelyt_be.model.response;
import com.nqt.nutelyt_be.constant.MealType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
public record MealLogResponse(UUID id, UUID analysisId, UUID clientRequestId, BigDecimal servingAmount,
        MealType mealType, Instant consumedAt, Map<String, NutrientValue> nutrition, Instant createdAt) {}

