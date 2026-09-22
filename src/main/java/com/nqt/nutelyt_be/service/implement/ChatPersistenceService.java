package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.AiConversationMapper;
import com.nqt.nutelyt_be.model.request.AiConversationRequest;
import com.nqt.nutelyt_be.model.request.HistoryRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.util.*;
@Service @RequiredArgsConstructor
public class ChatPersistenceService {
    private final AiConversationRepository conversations;
    private final AiMessageRepository messages;
    private final UserRepository users;
    private final AiConversationMapper mapper;
    private final NutritionSnapshotCodec codec;

    @Transactional public AiConversationResponse create(UUID userId, AiConversationRequest request) {
        return mapper.toResponse(conversations.saveAndFlush(AiConversation.builder()
                .user(users.getReferenceById(userId)).title(request.title()).build()));
    }
    @Transactional public void appendUser(UUID userId, UUID id, String content) {
        messages.save(AiMessage.builder().conversation(owned(userId, id)).role("USER").content(content).build());
    }
    @Transactional public AiMessageResponse appendAssistant(UUID userId, UUID id, AiResult ai, UUID turnId) {
        return appendAssistant(userId, id, ai, turnId, null, false);
    }
    @Transactional public AiMessageResponse appendAssistant(UUID userId, UUID id, AiResult ai, UUID turnId,
            EatingContext effectiveContext) {
        return appendAssistant(userId, id, ai, turnId, effectiveContext, false);
    }
    @Transactional public AiMessageResponse appendAssistant(UUID userId, UUID id, AiResult ai, UUID turnId,
            EatingContext effectiveContext, boolean replaceMealContext) {
        var conversation = locked(userId, id);
        // The provider runs outside this transaction; a later message may already own the memory.
        if (!Objects.equals(turnId, conversation.getActiveTurnId())) ai = ai.withCards(List.of());
        else if (replaceMealContext || !ai.cards().isEmpty()) {
            if (effectiveContext != null) conversation.setEatingContext(effectiveContext);
            else if (conversation.getEatingContext() == null && !ai.cards().isEmpty()) {
                conversation.setEatingContext(EatingContext.HOME_CUSTOM);
            }
            conversation.setLastAnalysisId(null);
            var pending = ai.cards().stream().filter(AiRecipeCard::requiresConfirmation).toList();
            conversation.setLastSuggestedRecipeId(pending.size() == 1 ? pending.getFirst().recipeId() : null);
            conversation.setPendingCardSnapshot(pending.isEmpty() ? null : codec.write(ai.withCards(pending)));
        }
        String text = ai.status() == AiStatus.AVAILABLE ? ai.summary()
                : "Mình chưa kết nối được trợ lý AI lúc này. Bạn vẫn có thể xem dữ liệu món ăn và kết quả phân tích.";
        return mapper.toMessage(messages.saveAndFlush(AiMessage.builder().conversation(conversation).role("ASSISTANT")
                .content(text).aiSnapshot(codec.write(ai)).build()), ai);
    }
    @Transactional(readOnly = true) public List<Map<String, String>> recent(UUID userId, UUID id) {
        owned(userId, id);
        var history = new ArrayList<>(messages.findTop12ByConversationIdOrderByCreatedAtDescIdDesc(id));
        Collections.reverse(history);
        return history.stream().map(m -> Map.of("role", m.getRole(), "content", m.getContent())).toList();
    }
    @Transactional(readOnly = true) public PageResponse<AiMessageResponse> history(UUID userId, UUID id, HistoryRequest request) {
        owned(userId, id);
        return PageResponse.fromPage(messages.findAllByConversationId(id, PageRequest.of(request.getPage(), request.getSize(),
                Sort.by("createdAt").descending().and(Sort.by("id").descending()))).map(m -> mapper.toMessage(m,
                        m.getAiSnapshot() == null ? null : codec.read(m.getAiSnapshot(), AiResult.class))));
    }
    @Transactional(readOnly = true) public PageResponse<AiConversationResponse> conversations(UUID userId, HistoryRequest request) {
        return PageResponse.fromPage(conversations.findAllByUserId(userId, PageRequest.of(request.getPage(), request.getSize(),
                Sort.by("createdAt").descending().and(Sort.by("id")))).map(mapper::toResponse));
    }
    private AiConversation owned(UUID userId, UUID id) {
        return conversations.findByIdAndUserId(id, userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
    }
    @Transactional
    public Memory remember(UUID userId, UUID id, EatingContext context, UUID analysisId) {
        var conversation = locked(userId, id);
        if ((context != null && context != conversation.getEatingContext()) || analysisId != null) {
            conversation.setLastSuggestedRecipeId(null);
            conversation.setPendingCardSnapshot(null);
            if (analysisId == null) conversation.setLastAnalysisId(null);
        }
        if (context != null) conversation.setEatingContext(context);
        if (analysisId != null) conversation.setLastAnalysisId(analysisId);
        conversation.setActiveTurnId(UUID.randomUUID());
        List<AiRecipeCard> pending = conversation.getPendingCardSnapshot() == null ? List.of()
                : codec.read(conversation.getPendingCardSnapshot(), AiResult.class).cards();
        return new Memory(conversation.getEatingContext(), conversation.getLastAnalysisId(), pending, conversation.getActiveTurnId());
    }
    public record Memory(EatingContext eatingContext, UUID analysisId, List<AiRecipeCard> pendingCards, UUID turnId) {
        public Memory { pendingCards = pendingCards == null ? List.of() : List.copyOf(pendingCards); }
        public Memory(EatingContext eatingContext, UUID analysisId) { this(eatingContext, analysisId, List.of(), null); }
        public AiRecipeCard pendingCard() { return pendingCards.size() == 1 ? pendingCards.getFirst() : null; }
    }

    @Transactional
    public Optional<AiMessageResponse> confirmPending(UUID userId, UUID id, String content, EatingContext context) {
        return confirmPending(userId, id, content, context, null);
    }

    @Transactional
    public Optional<AiMessageResponse> confirmPending(UUID userId, UUID id, String content, EatingContext context,
            UUID recipeId) {
        var conversation = locked(userId, id);
        if (conversation.getPendingCardSnapshot() == null
                || (context != null && context != conversation.getEatingContext())) {
            if (recipeId != null) throw new GlobalException(ErrorCode.NOT_FOUND);
            return Optional.empty();
        }
        AiResult preview = codec.read(conversation.getPendingCardSnapshot(), AiResult.class);
        if (preview.cards().isEmpty()) {
            if (recipeId != null) throw new GlobalException(ErrorCode.NOT_FOUND);
            return Optional.empty();
        }
        AiRecipeCard selected = recipeId == null ? null : preview.cards().stream()
                .filter(card -> recipeId.equals(card.recipeId())).findFirst()
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        boolean needsSelection = selected == null && preview.cards().size() > 1;
        if (!needsSelection && selected == null) selected = preview.cards().getFirst();
        String clarification = "Bạn muốn xem công thức nào? Hãy chọn một món trong các thẻ gợi ý.";
        AiResult confirmed = new AiResult(preview.status(), needsSelection ? clarification : preview.summary(),
                preview.suggestions(), "",
                preview.provider(), preview.model(), preview.promptVersion(), preview.generatedAt(),
                needsSelection ? preview.cards() : List.of(selected.confirmed()));
        messages.save(AiMessage.builder().conversation(conversation).role("USER").content(content).build());
        var response = mapper.toMessage(messages.saveAndFlush(AiMessage.builder().conversation(conversation)
                .role("ASSISTANT").content(needsSelection ? clarification
                        : "Bạn có thể xem công thức và chọn thao tác tiếp theo trên thẻ món ăn.")
                .aiSnapshot(codec.write(confirmed)).build()), confirmed);
        if (!needsSelection) {
            conversation.setLastSuggestedRecipeId(null);
            conversation.setPendingCardSnapshot(null);
        }
        conversation.setActiveTurnId(UUID.randomUUID());
        return Optional.of(response);
    }

    private AiConversation locked(UUID userId, UUID id) {
        return conversations.lockByIdAndUserId(id, userId)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
    }
}
