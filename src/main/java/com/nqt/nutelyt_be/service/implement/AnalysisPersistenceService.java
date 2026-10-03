package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.FoodAnalysisMapper;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.util.UUID;

@Service @RequiredArgsConstructor
public class AnalysisPersistenceService {
    private final FoodAnalysisRepository analyses;
    private final AiConversationRepository conversations;
    private final UserRepository users;
    private final FoodAnalysisMapper mapper;
    private final NutritionSnapshotCodec codec;

    @Transactional
    public FoodAnalysisResponse save(UUID userId, FoodAnalysisRequest request, MealDataService.Prepared prepared, AiResult ai) {
        AiConversation conversation = request.conversationId() == null ? null : requireConversation(userId, request.conversationId());
        FoodAnalysisResponse snapshot = new FoodAnalysisResponse(null, request.conversationId(), request.eatingContext(),
                request.servingAmount(), prepared.detail(), prepared.nutrients(), prepared.assessment(), prepared.portion(), ai,
                prepared.actions(), null);
        FoodAnalysis entity = FoodAnalysis.builder().user(users.getReferenceById(userId))
                .food(prepared.recipe().getFood()).recipe(prepared.recipe().getId() == null ? null : prepared.recipe()).conversation(conversation)
                .eatingContext(request.eatingContext()).usageType(request.eatingContext() == EatingContext.EATING_OUT
                        ? FoodUsageType.DIRECT : FoodUsageType.COOKING)
                .usageQuantity(request.servingAmount()).suitabilityScore(prepared.assessment().score())
                .resultSnapshot(codec.write(snapshot)).build();
        return mapper.toResponse(analyses.saveAndFlush(entity), snapshot);
    }

    @Transactional
    public FoodAnalysisResponse saveExternal(UUID userId, UUID conversationId, java.math.BigDecimal servingAmount,
            MealDataService.Prepared prepared, AiResult ai, long externalImageId) {
        AiConversation conversation = conversationId == null ? null : requireConversation(userId, conversationId);
        FoodAnalysisResponse snapshot = new FoodAnalysisResponse(null, conversationId, EatingContext.EATING_OUT,
                servingAmount, prepared.detail(), prepared.nutrients(), prepared.assessment(), prepared.portion(), ai,
                prepared.actions(), null, new AnalysisSourceResponse("LOGMEAL", Long.toString(externalImageId)));
        FoodAnalysis entity = FoodAnalysis.builder().user(users.getReferenceById(userId)).conversation(conversation)
                .eatingContext(EatingContext.EATING_OUT).usageType(FoodUsageType.DIRECT)
                .usageQuantity(servingAmount).suitabilityScore(prepared.assessment().score())
                .resultSnapshot(codec.write(snapshot)).build();
        return mapper.toResponse(analyses.saveAndFlush(entity), snapshot);
    }

    @Transactional(readOnly = true)
    public FoodAnalysisResponse get(UUID userId, UUID id) {
        FoodAnalysis entity = analyses.findByIdAndUserId(id, userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        return mapper.toResponse(entity, codec.read(entity.getResultSnapshot(), FoodAnalysisResponse.class));
    }

    @Transactional(readOnly = true)
    public PageResponse<FoodAnalysisResponse> history(UUID userId, HistoryRequest request) {
        return PageResponse.fromPage(analyses.findAllByUserIdAndResultSnapshotIsNotNull(userId,
                org.springframework.data.domain.PageRequest.of(request.getPage(), request.getSize(), Sort.by("createdAt").descending().and(Sort.by("id"))))
                .map(entity -> mapper.toResponse(entity, codec.read(entity.getResultSnapshot(), FoodAnalysisResponse.class))));
    }

    @Transactional(readOnly = true)
    public AiConversation requireConversation(UUID userId, UUID id) {
        return conversations.findByIdAndUserId(id, userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
    }
}
