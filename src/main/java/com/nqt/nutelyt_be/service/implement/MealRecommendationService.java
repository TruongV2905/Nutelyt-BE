package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.model.request.MealRecommendationRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;
@Service @RequiredArgsConstructor
public class MealRecommendationService implements IMealRecommendation {
    private final RecommendationCandidateService candidates;
    private final AnalysisPersistenceService persistence;
    private final AiOrchestrator ai;
    private final IMealLog meals;
    @Override
    public MealRecommendationResponse recommend(UUID userId, MealRecommendationRequest request) {
        if (request.conversationId() != null) persistence.requireConversation(userId, request.conversationId());
        var selected = candidates.select(userId, request);
        // Provider only sees backend-approved candidates, no internal recipe/food identifiers.
        var context = new LinkedHashMap<String, Object>();
        context.put("candidates", selected.candidates().stream().map(c -> Map.of("name", c.recipe().getName(),
                "nutrition", c.nutrition(), "assessment", c.assessment(),
                "matched", c.matchedIngredients(), "missing", c.missingIngredients())).toList());
        context.put("recentNutrition", meals.dashboard(userId));
        context.put("mealType", request.mealType());
        context.put("mode", request.recommendationInputMode());
        AiResult explanation = selected.candidates().isEmpty() ? new AiResult(com.nqt.nutelyt_be.constant.AiStatus.UNAVAILABLE,
                null, List.of(), null, "GEMINI", null, AiOrchestrator.PROMPT_VERSION, java.time.Instant.now())
                : ai.generate(userId, "RECOMMEND", context).result();
        return new MealRecommendationResponse(selected.candidates(), selected.unresolved(), selected.truncated(), explanation);
    }
}

