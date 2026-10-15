package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.AiStatus;
import java.time.Instant;
import java.util.List;

public record WeeklyInsightResponse(AiStatus status, String summary, List<String> suggestions,
        String promptVersion, Instant generatedAt) {
    public WeeklyInsightResponse {
        suggestions = suggestions == null ? List.of() : List.copyOf(suggestions);
    }
}
