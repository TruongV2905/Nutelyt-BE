package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IFoodAnalysis;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service @RequiredArgsConstructor
public class FoodAnalysisService implements IFoodAnalysis {
    private final MealDataService data;
    private final AnalysisPersistenceService persistence;
    private final AiOrchestrator ai;
    @Override
    public FoodAnalysisResponse analyze(UUID userId, FoodAnalysisRequest request) {
        if (request.conversationId() != null) persistence.requireConversation(userId, request.conversationId());
        var prepared = data.prepare(userId, request);
        var context = prepared.aiContext();
        context.put("eatingContext", request.eatingContext());
        var generated = ai.generate(userId, "ANALYZE", context);
        return persistence.save(userId, request, prepared, generated.result());
    }
    @Override public FoodAnalysisResponse get(UUID userId, UUID id) { return persistence.get(userId, id); }
    @Override public PageResponse<FoodAnalysisResponse> history(UUID userId, HistoryRequest request) {
        return persistence.history(userId, request);
    }
    @Override public AiResult eatingOutGuidance(UUID userId, UUID id) {
        var analysis = get(userId, id);
        if (analysis.eatingContext() != EatingContext.EATING_OUT)
            throw new GlobalException(ErrorCode.CONFLICT, "eating-out guidance requires EATING_OUT context");
        return ai.generate(userId, "EATING_OUT", java.util.Map.of("dish", analysis.recipe().getName(),
                "nutrition", analysis.nutrition(), "assessment", analysis.assessment())).result();
    }
}

