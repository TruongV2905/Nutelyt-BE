package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.*;
import com.nqt.nutelyt_be.model.request.FoodAnalysisRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
@Service @RequiredArgsConstructor
public class AdjustmentPersistenceService {
    private final RecipeRepository recipes;
    private final UserRepository users;
    private final FoodAnalysisRepository analyses;
    private final RecipeAdjustmentRepository adjustments;
    private final AnalysisPersistenceService persistence;
    private final RecipeMapper recipeMapper;
    private final RecipeAdjustmentMapper mapper;
    @Transactional
    public RecipeAdjustmentResponse save(UUID userId, FoodAnalysisResponse before, MealDataService.Prepared prepared, AiResult ai) {
        var user = users.getReferenceById(userId);
        prepared.recipe().setOwner(user);
        Recipe recipe = recipes.saveAndFlush(prepared.recipe());
        prepared.detail().setId(recipe.getId());
        prepared.detail().setIngredients(recipe.getIngredients().stream().map(recipeMapper::toIngredient).toList());
        prepared.detail().setSteps(recipe.getSteps().stream().map(recipeMapper::toStep).toList());
        var after = persistence.save(userId, new FoodAnalysisRequest(before.conversationId(), before.eatingContext(),
                recipe.getId(), null, before.servingAmount()), prepared, ai);
        RecipeAdjustment adjustment = adjustments.saveAndFlush(RecipeAdjustment.builder().user(user)
                .originalRecipe(recipes.getReferenceById(before.recipe().getId())).adjustedRecipe(recipe)
                .originalAnalysis(analyses.getReferenceById(before.id())).adjustedAnalysis(analyses.getReferenceById(after.id()))
                .originalScore(before.assessment().score()).adjustedScore(after.assessment().score())
                .adjustmentSummary(ai.summary()).build());
        return mapper.toResponse(adjustment, before, after, ai);
    }
    @Transactional(readOnly = true)
    public RecipeAdjustmentResponse get(UUID userId, UUID id) {
        var adjustment = adjustments.findByIdAndUserId(id, userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        if (adjustment.getOriginalAnalysis() == null || adjustment.getAdjustedAnalysis() == null)
            throw new GlobalException(ErrorCode.CONFLICT, "legacy adjustment has no analysis snapshots");
        var before = persistence.get(userId, adjustment.getOriginalAnalysis().getId());
        var after = persistence.get(userId, adjustment.getAdjustedAnalysis().getId());
        return mapper.toResponse(adjustment, before, after, after.ai());
    }
}

