package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import java.util.UUID;
public interface IMealLog {
    MealLogResponse eat(UUID userId, MealLogRequest request);
    void decide(UUID userId, UUID analysisId, AnalysisDecisionRequest request);
    PageResponse<MealLogResponse> history(UUID userId, HistoryRequest request);
    DashboardResponse dashboard(UUID userId);
}

