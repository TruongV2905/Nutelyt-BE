package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.config.LogMealProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IEatingOutDraftStore;
import com.nqt.nutelyt_be.service.interfaces.IFoodAnalysis;
import com.nqt.nutelyt_be.service.interfaces.ILogMeal;
import com.nqt.nutelyt_be.service.interfaces.IMealLog;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
    private final IMealLog mealLogs;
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
        EatingOutDraftLocalization localized = ai.localizeEatingOutDraft(userId, confirmed.dishName(),
                confirmed.ingredients().stream()
                        .map(ingredient -> new EatingOutDraftLocalization.Ingredient(
                                ingredient.key(), ingredient.name()))
                        .toList());
        Map<String, String> localizedNames = localized.ingredients().stream().collect(
                java.util.stream.Collectors.toMap(EatingOutDraftLocalization.Ingredient::key,
                        EatingOutDraftLocalization.Ingredient::name));
        List<ILogMeal.Ingredient> localizedIngredients = confirmed.ingredients().stream()
                .map(ingredient -> new ILogMeal.Ingredient(ingredient.key(), ingredient.foodItemPosition(),
                        ingredient.providerId(), ingredient.barcodeClassId(), localizedNames.get(ingredient.key()),
                        ingredient.amount(), ingredient.unit()))
                .toList();
        IEatingOutDraftStore.Draft updated = new IEatingOutDraftStore.Draft(confirmed.imageId(), localized.dishName(),
                draft.items(), localizedIngredients, IEatingOutDraftStore.Stage.INGREDIENTS_READY, draftExpiry());
        drafts.save(userId, draftId, updated);
        return ingredientDraftResponse(draftId, updated);
    }

    @Override
    public FoodAnalysisResponse analyzeEatingOutDraft(UUID userId, UUID draftId,
            EatingOutDraftAnalysisRequest request) {
        FoodAnalysisResponse result = createEatingOutAnalysis(userId, draftId, request.conversationId(),
                request.dishName(), request.ingredients());
        drafts.delete(userId, draftId);
        return result;
    }

    @Override
    @Transactional
    public EatingOutMealConfirmationResponse confirmEatingOutMeal(UUID userId, UUID draftId,
            EatingOutMealConfirmationRequest request) {
        FoodAnalysisResponse analysis = createEatingOutAnalysis(userId, draftId, request.conversationId(),
                request.dishName(), request.ingredients());
        MealLogResponse mealLog = mealLogs.eat(userId, new MealLogRequest(analysis.id(), request.clientRequestId(),
                BigDecimal.ONE, request.mealType(), request.consumedAt()));
        deleteDraftAfterCommit(userId, draftId);
        return new EatingOutMealConfirmationResponse(analysis, mealLog);
    }

    private FoodAnalysisResponse createEatingOutAnalysis(UUID userId, UUID draftId, UUID conversationId, String dishName,
            List<EatingOutDraftAnalysisRequest.IngredientAmount> ingredients) {
        if (conversationId != null) persistence.requireConversation(userId, conversationId);
        IEatingOutDraftStore.Draft draft = drafts.get(userId, draftId);
        if (draft.stage() != IEatingOutDraftStore.Stage.INGREDIENTS_READY)
            throw new GlobalException(ErrorCode.CONFLICT, "Confirm the recognized dish before analyzing ingredient amounts");
        List<ILogMeal.Ingredient> edited = editedIngredients(draft.ingredients(), ingredients);
        String confirmedDishName = dishName == null ? draft.dishName() : dishName.trim();
        ILogMeal.Result detected = logMeal.analyzeConfirmedIngredients(
                new ILogMeal.IngredientResult(draft.imageId(), confirmedDishName, draft.ingredients()), edited);
        MealDataService.Prepared prepared = data.prepareEatingOut(userId, detected, BigDecimal.ONE);
        return saveEatingOut(userId, conversationId, BigDecimal.ONE, detected, prepared);
    }

    private void deleteDraftAfterCommit(UUID userId, UUID draftId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            drafts.delete(userId, draftId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                drafts.delete(userId, draftId);
            }
        });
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
        Map<String, EatingOutDraftAnalysisRequest.IngredientAmount> edits = new LinkedHashMap<>();
        for (var item : requested) {
            if (edits.putIfAbsent(item.key(), item) != null)
                throw new GlobalException(ErrorCode.DATA_INVALID, "Ingredient keys must be unique");
        }
        Set<String> expected = original.stream().map(ILogMeal.Ingredient::key).collect(java.util.stream.Collectors.toSet());
        if (original.isEmpty() || !edits.keySet().containsAll(expected))
            throw new GlobalException(ErrorCode.DATA_INVALID, "Submit an amount for every recognized ingredient");
        if (edits.values().stream().allMatch(item -> item.amount().signum() == 0))
            throw new GlobalException(ErrorCode.DATA_INVALID, "At least one ingredient amount must be greater than zero");
        Map<String, ILogMeal.Ingredient> originalsByKey = original.stream().collect(
                java.util.stream.Collectors.toMap(ILogMeal.Ingredient::key, ingredient -> ingredient));
        List<ILogMeal.Ingredient> result = new ArrayList<>(requested.size());
        for (var item : requested) {
            ILogMeal.Ingredient existing = originalsByKey.get(item.key());
            result.add(existing == null ? addedIngredient(original, item) : editedIngredient(existing, item));
        }
        return List.copyOf(result);
    }

    private ILogMeal.Ingredient addedIngredient(List<ILogMeal.Ingredient> original,
            EatingOutDraftAnalysisRequest.IngredientAmount item) {
        if (item.name() == null)
            throw new GlobalException(ErrorCode.DATA_INVALID, "A new ingredient must include a name");
        String position = original.getFirst().foodItemPosition();
        int separator = item.key().indexOf(':');
        if (separator > 0) {
            String requestedPosition = item.key().substring(0, separator);
            if (original.stream().anyMatch(ingredient -> requestedPosition.equals(ingredient.foodItemPosition())))
                position = requestedPosition;
        }
        return new ILogMeal.Ingredient(item.key(), position, null, null, item.name().trim(), item.amount(), "g");
    }

    private ILogMeal.Ingredient editedIngredient(ILogMeal.Ingredient original,
            EatingOutDraftAnalysisRequest.IngredientAmount edit) {
        String name = edit.name() == null ? original.name() : edit.name().trim();
        boolean renamed = !name.equalsIgnoreCase(original.name());
        return new ILogMeal.Ingredient(original.key(), original.foodItemPosition(),
                renamed ? null : original.providerId(), renamed ? null : original.barcodeClassId(), name,
                edit.amount(), original.unit());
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
