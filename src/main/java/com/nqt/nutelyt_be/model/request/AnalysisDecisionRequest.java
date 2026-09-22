package com.nqt.nutelyt_be.model.request;
import com.nqt.nutelyt_be.constant.*;
import jakarta.validation.constraints.NotNull;
public record AnalysisDecisionRequest(@NotNull(message = ErrorCode.Key.DATA_INVALID) MealDecision decision) {}

