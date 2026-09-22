package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.AiConversationRequest;
import com.nqt.nutelyt_be.model.request.AiMessageRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.AiConversationRepository;
import com.nqt.nutelyt_be.repository.AiMessageRepository;
import com.nqt.nutelyt_be.service.interfaces.IAiProvider;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ChatCardStateIntegrationTest {
    private AnnotationConfigApplicationContext context;
    private ChatPersistenceService chat;
    private UUID userId;
    private UUID otherUserId;
    private UUID conversationId;

    @BeforeEach void setup() {
        context = new AnnotationConfigApplicationContext(AiMealFlowIntegrationTest.Config.class);
        var tx = new TransactionTemplate(context.getBean(JpaTransactionManager.class));
        var em = context.getBean("entityManager", EntityManager.class);
        tx.executeWithoutResult(status -> {
            var user = User.builder().email("card-owner@example.test").password("unused")
                    .fullName("Card owner").role(Role.CLIENT).gender(Gender.MALE).build();
            var other = User.builder().email("other-card-owner@example.test").password("unused")
                    .fullName("Other card owner").role(Role.CLIENT).gender(Gender.MALE).build();
            em.persist(user);
            em.persist(other);
            userId = user.getId();
            otherUserId = other.getId();
        });
        chat = context.getBean(ChatPersistenceService.class);
        conversationId = chat.create(userId, new AiConversationRequest("Chọn món")).id();
    }

    @AfterEach void close() { context.close(); }

    @Test void multipleCardsRequireASelectionAndConfirmOnlyTheSelectedSnapshot() {
        var first = card("Đậu hấp", false);
        var second = card("Đậu xào", true);
        var preview = preview(AiStatus.AVAILABLE, first, second);
        var turn = chat.remember(userId, conversationId, EatingContext.HOME_CUSTOM, null);
        chat.appendAssistant(userId, conversationId, preview, turn.turnId(), EatingContext.HOME_RECOMMENDATION, true);
        var persisted = conversations().findById(conversationId).orElseThrow();
        assertNull(persisted.getLastSuggestedRecipeId());
        assertEquals(EatingContext.HOME_RECOMMENDATION, persisted.getEatingContext());
        String pendingSnapshot = persisted.getPendingCardSnapshot();

        var clarification = chat.confirmPending(userId, conversationId, "có", null).orElseThrow();

        assertEquals(2, clarification.ai().cards().size());
        assertTrue(clarification.ai().cards().stream().allMatch(AiRecipeCard::requiresConfirmation));
        assertTrue(clarification.content().contains("chọn một món"));
        assertEquals(clarification.content(), clarification.ai().summary());
        assertEquals("", clarification.ai().followUp());
        persisted = conversations().findById(conversationId).orElseThrow();
        assertEquals(pendingSnapshot, persisted.getPendingCardSnapshot());
        assertNotEquals(turn.turnId(), persisted.getActiveTurnId());
        var delayed = chat.appendAssistant(userId, conversationId,
                preview(AiStatus.AVAILABLE, card("Món cũ", false)), turn.turnId(), EatingContext.HOME_CUSTOM, true);
        assertTrue(delayed.ai().cards().isEmpty());
        assertEquals(pendingSnapshot, conversations().findById(conversationId).orElseThrow().getPendingCardSnapshot());
        var memory = chat.remember(userId, conversationId, null, null);
        assertEquals(2, memory.pendingCards().size());
        assertNull(memory.pendingCard());

        var confirmed = chat.confirmPending(userId, conversationId, "Xem món thứ hai", null, second.recipeId()).orElseThrow();

        assertEquals(1, confirmed.ai().cards().size());
        var selected = confirmed.ai().cards().getFirst();
        assertEquals(second.recipeId(), selected.recipeId());
        assertEquals(second.name(), selected.name());
        assertEquals(second.nutrition(), selected.nutrition());
        assertEquals(second.assessment(), selected.assessment());
        assertEquals(second.ingredientCoverage(), selected.ingredientCoverage());
        assertEquals(second.matchedIngredients(), selected.matchedIngredients());
        assertEquals(second.missingIngredients(), selected.missingIngredients());
        assertEquals(second.optionalIngredients(), selected.optionalIngredients());
        assertFalse(selected.requiresConfirmation());
        assertTrue(selected.assessment().hardConflict());
        assertEquals(preview.generatedAt(), confirmed.ai().generatedAt());
        assertEquals(preview.model(), confirmed.ai().model());
        assertEquals("", confirmed.ai().followUp());
        assertNull(conversations().findById(conversationId).orElseThrow().getPendingCardSnapshot());
        assertEquals(6, messages().count());
        verify(context.getBean(IAiProvider.class), never()).generate(anyString(), anyString());
        assertTrue(chat.confirmPending(userId, conversationId, "có", null).isEmpty());
    }

    @Test void invalidSelectionAndWrongOwnerDoNotWriteMessagesOrReplacePendingState() {
        var offered = card("Đậu hấp", false);
        var memory = chat.remember(userId, conversationId, EatingContext.HOME_CUSTOM, null);
        chat.appendAssistant(userId, conversationId, preview(AiStatus.AVAILABLE, offered), memory.turnId());
        var before = conversations().findById(conversationId).orElseThrow();
        var invalidId = assertThrows(GlobalException.class,
                () -> chat.confirmPending(userId, conversationId, "Chọn món", null, UUID.randomUUID()));
        var wrongOwner = assertThrows(GlobalException.class,
                () -> chat.confirmPending(otherUserId, conversationId, "Chọn món", null, offered.recipeId()));
        var wrongContext = assertThrows(GlobalException.class,
                () -> chat.confirmPending(userId, conversationId, "Chọn món", EatingContext.EATING_OUT, offered.recipeId()));

        assertEquals(ErrorCode.NOT_FOUND, invalidId.getErrorCode());
        assertEquals(ErrorCode.NOT_FOUND, wrongOwner.getErrorCode());
        assertEquals(ErrorCode.NOT_FOUND, wrongContext.getErrorCode());
        var after = conversations().findById(conversationId).orElseThrow();
        assertEquals(before.getPendingCardSnapshot(), after.getPendingCardSnapshot());
        assertEquals(before.getActiveTurnId(), after.getActiveTurnId());
        assertEquals(1, messages().count());
        verify(context.getBean(IAiProvider.class), never()).generate(anyString(), anyString());
    }

    @Test void explicitSelectionWithoutPendingCardsReturnsNotFoundWithoutWritingMessages() {
        var failure = assertThrows(GlobalException.class,
                () -> chat.confirmPending(userId, conversationId, "Chọn món", null, UUID.randomUUID()));
        assertEquals(ErrorCode.NOT_FOUND, failure.getErrorCode());
        assertEquals(0, messages().count());
        assertNull(conversations().findById(conversationId).orElseThrow().getActiveTurnId());
    }

    @Test void unavailableSinglePreviewStillConfirmsAndKeepsWarningsWithoutProvider() {
        var card = card("Món cần lưu ý", true);
        var memory = chat.remember(userId, conversationId, null, null);
        var preview = preview(AiStatus.UNAVAILABLE, card);
        chat.appendAssistant(userId, conversationId, preview, memory.turnId());
        assertEquals(card.recipeId(), conversations().findById(conversationId).orElseThrow().getLastSuggestedRecipeId());

        var confirmed = chat.confirmPending(userId, conversationId, "đồng ý", null).orElseThrow();

        assertEquals(AiStatus.UNAVAILABLE, confirmed.ai().status());
        assertEquals(1, confirmed.ai().cards().size());
        assertFalse(confirmed.ai().cards().getFirst().requiresConfirmation());
        assertEquals(card.assessment(), confirmed.ai().cards().getFirst().assessment());
        assertEquals(preview.summary(), confirmed.ai().summary());
        assertEquals(preview.suggestions(), confirmed.ai().suggestions());
        assertNull(conversations().findById(conversationId).orElseThrow().getLastSuggestedRecipeId());
        verify(context.getBean(IAiProvider.class), never()).generate(anyString(), anyString());
    }

    @Test void oldCardsAndEmptyResultsCannotClearOrOverwriteNewerMemory() {
        var old = chat.remember(userId, conversationId, EatingContext.HOME_CUSTOM, null);
        var analysisId = UUID.randomUUID();
        var current = chat.remember(userId, conversationId, EatingContext.EATING_OUT, analysisId);

        var staleCards = chat.appendAssistant(userId, conversationId, preview(AiStatus.AVAILABLE, card("Đậu", false)),
                old.turnId(), EatingContext.HOME_RECOMMENDATION, true);
        chat.appendAssistant(userId, conversationId, preview(AiStatus.AVAILABLE), old.turnId(),
                EatingContext.HOME_RECOMMENDATION, true);

        assertTrue(staleCards.ai().cards().isEmpty());
        var persisted = conversations().findById(conversationId).orElseThrow();
        assertEquals(analysisId, persisted.getLastAnalysisId());
        assertEquals(EatingContext.EATING_OUT, persisted.getEatingContext());
        assertEquals(current.turnId(), persisted.getActiveTurnId());
        assertNull(persisted.getPendingCardSnapshot());
    }

    @Test void currentEmptyMealSearchClearsPreviousPendingCardsAndAnalysis() {
        var turn = chat.remember(userId, conversationId, EatingContext.HOME_CUSTOM, null);
        chat.appendAssistant(userId, conversationId, preview(AiStatus.AVAILABLE, card("Đậu", false)), turn.turnId());
        var emptyTurn = chat.remember(userId, conversationId, null, null);
        assertEquals(1, emptyTurn.pendingCards().size());
        chat.appendAssistant(userId, conversationId, preview(AiStatus.AVAILABLE), emptyTurn.turnId(),
                EatingContext.HOME_RECOMMENDATION, true);
        var persisted = conversations().findById(conversationId).orElseThrow();
        assertNull(persisted.getPendingCardSnapshot());
        assertNull(persisted.getLastSuggestedRecipeId());
        assertEquals(EatingContext.HOME_RECOMMENDATION, persisted.getEatingContext());

        var analysisTurn = chat.remember(userId, conversationId, EatingContext.EATING_OUT, UUID.randomUUID());
        assertNotNull(analysisTurn.analysisId());
        chat.appendAssistant(userId, conversationId, preview(AiStatus.AVAILABLE), analysisTurn.turnId(),
                EatingContext.HOME_CUSTOM, true);
        persisted = conversations().findById(conversationId).orElseThrow();
        assertNull(persisted.getLastAnalysisId());
        assertEquals(EatingContext.HOME_CUSTOM, persisted.getEatingContext());
    }

    @Test void recipeSelectionCannotBeCombinedWithAnAnalysisId() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(new AiMessageRequest("Xem công thức", null, null, UUID.randomUUID())).isEmpty());
            assertTrue(validator.validate(new AiMessageRequest("Hỏi phân tích", null, UUID.randomUUID())).isEmpty());
            var violations = validator.validate(new AiMessageRequest("Xem công thức", null, UUID.randomUUID(), UUID.randomUUID()));
            assertEquals(1, violations.size());
            assertEquals(ErrorCode.Key.DATA_INVALID, violations.iterator().next().getMessage());
        }
    }

    private AiConversationRepository conversations() { return context.getBean(AiConversationRepository.class); }
    private AiMessageRepository messages() { return context.getBean(AiMessageRepository.class); }

    private AiResult preview(AiStatus status, AiRecipeCard... cards) {
        return new AiResult(status, "Các món bạn có thể xem.", List.of("Xem kỹ đánh giá trước khi chọn."),
                "Bạn muốn chọn món nào?", "GEMINI", "test-gemini", "test-v1", Instant.parse("2026-09-22T11:14:02Z"),
                List.of(cards));
    }

    private AiRecipeCard card(String name, boolean conflict) {
        var id = UUID.randomUUID();
        var observation = new AssessmentResponse.Observation(conflict ? "ALLERGY_CONFLICT" : "TEST_NOTE",
                conflict ? "HIGH" : "LOW", "Lưu ý từ snapshot ban đầu", null, null, null, 0);
        return new AiRecipeCard(id, name, null, RecipeDetailResponse.builder().id(id).name(name).servings(1).build(),
                Map.of("ENERGY", new NutrientValue("kcal", new BigDecimal("100.0000"), DataConfidence.KNOWN)),
                new AssessmentResponse(null, SuitabilityLevel.UNKNOWN, conflict, !conflict, List.of(observation)),
                null, List.of("EAT", "NOT_EAT"), true,
                new BigDecimal("0.5000"), List.of("Đậu"), List.of("Hành"), List.of("Tiêu"));
    }
}
