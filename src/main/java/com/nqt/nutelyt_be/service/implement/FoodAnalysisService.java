package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.config.LogMealProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IEatingOutDraftStore;
import com.nqt.nutelyt_be.service.interfaces.IFoodAnalysis;
import com.nqt.nutelyt_be.service.interfaces.ILogMeal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service @RequiredArgsConstructor
public class FoodAnalysisService implements IFoodAnalysis {
    private final MealDataService data;
    private final AnalysisPersistenceService persistence;
    private final AiOrchestrator ai;
    private final ILogMeal logMeal;
    private final IEatingOutDraftStore drafts;
    private final LogMealProperties logMealProperties;
    @Override
    public FoodAnalysisResponse analyze(UUID userId, FoodAnalysisRequest request) {
        if (request.conversationId() != null) persistence.requireConversation(userId, request.conversationId());
        var prepared = data.prepare(userId, request);
        var context = prepared.aiContext();
        context.put("eatingContext", request.eatingContext());
        var generated = ai.generate(userId, "ANALYZE", context);
        return persistence.save(userId, request, prepared, generated.result());
    }
    @Override
    public FoodAnalysisResponse analyzeEatingOutImage(UUID userId, EatingOutImageAnalysisRequest request) {
        if (request.getConversationId() != null)
            persistence.requireConversation(userId, request.getConversationId());
        var detected = logMeal.analyze(request.getImage());
        var prepared = data.prepareEatingOut(userId, detected, request.getServingAmount());
        return saveEatingOut(userId, request.getConversationId(), request.getServingAmount(), detected, prepared);
    }

    @Override
    public EatingOutRecognitionResponse recognizeEatingOutImage(UUID userId, EatingOutRecognitionRequest request) {
        ILogMeal.Recognition recognition = logMeal.recognize(request.getImage());
        UUID draftId = UUID.randomUUID();
        Instant expiresAt = draftExpiry();
        drafts.save(userId, draftId, new IEatingOutDraftStore.Draft(recognition.imageId(), recognition.dishName(),
                recognition.items(), List.of(), IEatingOutDraftStore.Stage.RECOGNIZED, expiresAt));
        return new EatingOutRecognitionResponse(draftId, recognition.dishName(), recognition.items().stream()
                .map(item -> new EatingOutRecognitionResponse.Item(item.position(), item.candidates().stream()
                        .map(candidate -> new EatingOutRecognitionResponse.Candidate(candidate.classId(),
                                candidate.name(), candidate.probability()))
                        .toList()))
                .toList(), expiresAt);
    }

    @Override
    public EatingOutIngredientDraftResponse confirmEatingOutDish(UUID userId, UUID draftId) {
        IEatingOutDraftStore.Draft draft = drafts.get(userId, draftId);
        if (draft.stage() == IEatingOutDraftStore.Stage.INGREDIENTS_READY)
            return ingredientDraftResponse(draftId, draft);
        ILogMeal.IngredientResult confirmed = logMeal.confirmRecognizedDishes(
                new ILogMeal.Recognition(draft.imageId(), draft.dishName(), draft.items()));
        IEatingOutDraftStore.Draft updated = new IEatingOutDraftStore.Draft(confirmed.imageId(), confirmed.dishName(),
                draft.items(), confirmed.ingredients(), IEatingOutDraftStore.Stage.INGREDIENTS_READY, draftExpiry());
        drafts.save(userId, draftId, updated);
        return ingredientDraftResponse(draftId, updated);
    }

    @Override
    public FoodAnalysisResponse analyzeEatingOutDraft(UUID userId, UUID draftId,
            EatingOutDraftAnalysisRequest request) {
        if (request.conversationId() != null) persistence.requireConversation(userId, request.conversationId());
        IEatingOutDraftStore.Draft draft = drafts.get(userId, draftId);
        if (draft.stage() != IEatingOutDraftStore.Stage.INGREDIENTS_READY)
            throw new GlobalException(ErrorCode.CONFLICT, "Confirm the recognized dish before analyzing ingredient amounts");
        List<ILogMeal.Ingredient> edited = editedIngredients(draft.ingredients(), request.ingredients());
        ILogMeal.Result detected = logMeal.analyzeConfirmedIngredients(
                new ILogMeal.IngredientResult(draft.imageId(), draft.dishName(), draft.ingredients()), edited);
        MealDataService.Prepared prepared = data.prepareEatingOut(userId, detected, BigDecimal.ONE);
        FoodAnalysisResponse result = saveEatingOut(userId, request.conversationId(), BigDecimal.ONE, detected, prepared);
        drafts.delete(userId, draftId);
        return result;
    }

    private FoodAnalysisResponse saveEatingOut(UUID userId, UUID conversationId, BigDecimal servingAmount,
            ILogMeal.Result detected, MealDataService.Prepared prepared) {
        var context = prepared.aiContext();
        context.put("eatingContext", EatingContext.EATING_OUT);
        context.put("source", java.util.Map.of("provider", "LOGMEAL", "externalId", Long.toString(detected.imageId())));
        var generated = ai.generate(userId, "ANALYZE", context);
        return persistence.saveExternal(userId, conversationId, servingAmount, prepared, generated.result(), detected.imageId());
    }

    private List<ILogMeal.Ingredient> editedIngredients(List<ILogMeal.Ingredient> original,
            List<EatingOutDraftAnalysisRequest.IngredientAmount> requested) {
        Map<String, BigDecimal> amounts = new HashMap<>();
        for (var item : requested) {
            if (amounts.putIfAbsent(item.key(), item.amount()) != null)
                throw new GlobalException(ErrorCode.DATA_INVALID, "Ingredient keys must be unique");
        }
        Set<String> expected = original.stream().map(ILogMeal.Ingredient::key).collect(java.util.stream.Collectors.toSet());
        if (original.isEmpty() || !expected.equals(amounts.keySet()))
            throw new GlobalException(ErrorCode.DATA_INVALID, "Submit an amount for every recognized ingredient");
        if (amounts.values().stream().allMatch(amount -> amount.signum() == 0))
            throw new GlobalException(ErrorCode.DATA_INVALID, "At least one ingredient amount must be greater than zero");
        return original.stream().map(ingredient -> new ILogMeal.Ingredient(ingredient.key(),
                ingredient.foodItemPosition(), ingredient.providerId(), ingredient.barcodeClassId(), ingredient.name(),
                amounts.get(ingredient.key()), ingredient.unit())).toList();
    }

    private EatingOutIngredientDraftResponse ingredientDraftResponse(UUID draftId, IEatingOutDraftStore.Draft draft) {
        return new EatingOutIngredientDraftResponse(draftId, draft.dishName(), draft.ingredients().stream()
                .map(ingredient -> new EatingOutIngredientDraftResponse.Ingredient(ingredient.key(),
                        ingredient.foodItemPosition(), ingredient.providerId(), ingredient.name(),
                        ingredient.amount(), ingredient.unit()))
                .toList(), draft.expiresAt());
    }

    private Instant draftExpiry() {
        return Instant.now().plus(logMealProperties.getDraftTtlMinutes(), ChronoUnit.MINUTES);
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
