package com.nqt.nutelyt_be.model.response;
import com.nqt.nutelyt_be.constant.SuitabilityLevel;
import java.math.BigDecimal;
import java.util.List;
public record AssessmentResponse(Integer score, SuitabilityLevel level, boolean hardConflict,
        boolean safetyComplete, List<Observation> observations) {
    public record Observation(String code, String severity, String message,
            BigDecimal actual, BigDecimal referenceValue, String unit, int scoreDelta) {}
}

