package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.AiStatus;
import com.nqt.nutelyt_be.constant.EatingContext;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.model.request.AiMessageRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IFoodAnalysis;
import com.nqt.nutelyt_be.service.interfaces.IMealLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiConversationServiceTest {
    private final ChatPersistenceService persistence = mock(ChatPersistenceService.class);
    private final MealDataService data = mock(MealDataService.class);
    private final IFoodAnalysis analyses = mock(IFoodAnalysis.class);
    private final IMealLog meals = mock(IMealLog.class);
    private final AiOrchestrator ai = mock(AiOrchestrator.class);
    private final RecommendationCandidateService recommendations = mock(RecommendationCandidateService.class);
    private final AiConversationService service = new AiConversationService(persistence, data, analyses, meals, ai,
            new ChatMealIntentResolver(new com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer()), recommendations);
    private final UUID userId = UUID.randomUUID();
    private final UUID conversationId = UUID.randomUUID();
    private final UUID analysisId = UUID.randomUUID();

    @BeforeEach void setup() {
        when(persistence.recent(userId, conversationId)).thenReturn(List.of());
        when(data.context(userId)).thenReturn(new UserNutritionContext(null, null, Set.of(), Set.of(), Set.of(), Set.of(), false));
        when(persistence.remember(eq(userId), eq(conversationId), nullable(EatingContext.class), eq(analysisId)))
                .thenAnswer(call -> new ChatPersistenceService.Memory(call.getArgument(2), analysisId));
        when(ai.generate(eq(userId), eq("CHAT"), any())).thenReturn(new AiOrchestrator.Generation(
                new AiResult(AiStatus.UNAVAILABLE, null, List.of(), null, "GEMINI", "test", "test", Instant.now()), List.of()));
    }

    @Test void attachedAnalysisProvidesEatingContextWhenMessageOmitsIt() {
        when(analyses.get(userId, analysisId)).thenReturn(analysis(conversationId));

        service.send(userId, conversationId, new AiMessageRequest("Gợi ý giúp tôi", null, analysisId));

        verify(persistence).remember(userId, conversationId, EatingContext.EATING_OUT, analysisId);
        ArgumentCaptor<Object> context = ArgumentCaptor.forClass(Object.class);
        verify(ai).generate(eq(userId), eq("CHAT"), context.capture());
        assertEquals(EatingContext.EATING_OUT, ((Map<?, ?>) context.getValue()).get("eatingContext"));
    }

    @Test void explicitEatingContextOverridesAttachedAnalysisContext() {
        when(analyses.get(userId, analysisId)).thenReturn(analysis(conversationId));

        service.send(userId, conversationId, new AiMessageRequest("Tôi muốn nấu ở nhà", EatingContext.HOME_CUSTOM, analysisId));

        verify(persistence).remember(userId, conversationId, EatingContext.HOME_CUSTOM, analysisId);
    }

    @Test void analysisFromAnotherConversationCannotChangeMemoryOrGenerateMessages() {
        when(analyses.get(userId, analysisId)).thenReturn(analysis(UUID.randomUUID()));

        GlobalException failure = assertThrows(GlobalException.class,
                () -> service.send(userId, conversationId, new AiMessageRequest("Gợi ý giúp tôi", null, analysisId)));

        assertEquals(ErrorCode.CONFLICT, failure.getErrorCode());
        verify(persistence, never()).remember(any(), any(), any(), any());
        verify(persistence, never()).appendUser(any(), any(), any());
        verifyNoInteractions(ai);
    }

    @Test void chatRecipeIsReturnedAsBackendCard() {
        UUID recipeId = UUID.randomUUID();
        MealDataService.Prepared prepared = prepared(recipeId);
        AiResult available = new AiResult(AiStatus.AVAILABLE, "Bạn có thể cân nhắc món này.",
                List.of(), "Bạn có muốn tiếp tục không?", "GEMINI", "test", "test", Instant.now());
        when(persistence.remember(eq(userId), eq(conversationId), nullable(EatingContext.class), nullable(UUID.class)))
                .thenAnswer(call -> new ChatPersistenceService.Memory(call.getArgument(2), null));
        when(data.prepareChatRecipes(userId, "bún bò", EatingContext.HOME_CUSTOM, 3))
                .thenReturn(List.of(prepared));
        when(ai.generate(eq(userId), eq("CHAT"), any()))
                .thenReturn(new AiOrchestrator.Generation(available, List.of()));

        service.send(userId, conversationId,
                new AiMessageRequest("Tôi muốn ăn bún bò", EatingContext.HOME_CUSTOM, null));

        ArgumentCaptor<AiResult> result = ArgumentCaptor.forClass(AiResult.class);
        verify(persistence).appendAssistant(eq(userId), eq(conversationId), result.capture(), nullable(UUID.class),
                eq(EatingContext.HOME_CUSTOM), eq(true));
        assertTrue(result.getValue().cards().getFirst().requiresConfirmation());
        assertEquals(recipeId, result.getValue().cards().getFirst().recipeId());
    }

    @Test void confirmationReturnsPersistedReplyWithoutProfileDashboardOrProviderWork() {
        AiMessageResponse confirmed = new AiMessageResponse(UUID.randomUUID(), "ASSISTANT", "Đã xác nhận", null, Instant.now());
        when(persistence.confirmPending(userId, conversationId, "có", null, null)).thenReturn(Optional.of(confirmed));

        assertSame(confirmed, service.send(userId, conversationId, new AiMessageRequest("có", null, null)));

        verifyNoInteractions(data, analyses, meals, ai);
        verify(persistence, never()).appendUser(any(), any(), any());
        verify(persistence, never()).recent(any(), any());
    }

    private MealDataService.Prepared prepared(UUID recipeId) {
        Recipe recipe = Recipe.builder().name("Bún bò").build();
        recipe.setId(recipeId);
        RecipeDetailResponse detail = new RecipeDetailResponse();
        detail.setId(recipeId);
        detail.setName("Bún bò");
        detail.setFood(FoodSummaryResponse.builder().imageUrl("https://example.test/bun-bo.jpg").build());
        return new MealDataService.Prepared(recipe, List.of(), detail,
                new UserNutritionContext(null, null, Set.of(), Set.of(), Set.of(), Set.of(), false),
                Map.of("ENERGY", new NutrientValue("kcal", BigDecimal.valueOf(520),
                        com.nqt.nutelyt_be.constant.DataConfidence.KNOWN)),
                new AssessmentResponse(85, com.nqt.nutelyt_be.constant.SuitabilityLevel.VERY_SUITABLE,
                        false, true, List.of()),
                new PortionResponse(BigDecimal.ONE, BigDecimal.ONE, "SERVING",
                        com.nqt.nutelyt_be.constant.DataConfidence.ESTIMATED, List.of()),
                List.of("EAT", "NOT_EAT"));
    }

    private FoodAnalysisResponse analysis(UUID ownerConversationId) {
        RecipeDetailResponse recipe = new RecipeDetailResponse();
        recipe.setName("Món ăn");
        return new FoodAnalysisResponse(analysisId, ownerConversationId, EatingContext.EATING_OUT,
                BigDecimal.ONE, recipe, Map.of(), null, null, null, List.of(), Instant.now());
    }
}
