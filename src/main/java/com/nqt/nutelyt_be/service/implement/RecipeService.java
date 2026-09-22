package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.RecipeMapper;
import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.RecipeIngredientRepository;
import com.nqt.nutelyt_be.repository.RecipeRepository;
import com.nqt.nutelyt_be.repository.RecipeStepRepository;
import com.nqt.nutelyt_be.service.interfaces.IRecipe;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import com.nqt.nutelyt_be.specification.RecipeSpecification;
import com.nqt.nutelyt_be.utils.PageUtil;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RecipeService implements IRecipe {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_SEARCH_LENGTH = 255;
    private static final Set<String> SORT_FIELDS =
            Set.of("name", "servings", "createdAt", "updatedAt");

    RecipeRepository recipeRepository;
    RecipeIngredientRepository recipeIngredientRepository;
    RecipeStepRepository recipeStepRepository;
    FoodRepository foodRepository;
    RecipeMapper recipeMapper;
    FoodNameNormalizer foodNameNormalizer;
    INutrition nutritionService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecipeSummaryResponse> search(RecipeSearchRequest request) {
        return search(request, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecipeSummaryResponse> searchByFood(UUID foodId, RecipeSearchRequest request) {
        if (!foodRepository.existsByIdAndIsActiveTrue(foodId)) {
            throw new GlobalException(ErrorCode.NOT_FOUND, "food not found");
        }
        return search(request, foodId);
    }

    @Override
    @Transactional(readOnly = true)
    public RecipeDetailResponse getById(UUID id) {
        Recipe recipe = recipeRepository
                .findByIdAndIsActiveTrueAndFoodIsActiveTrueAndOwnerIsNullAndSourceTypeIn(
                        id,
                        RecipeSpecification.publicSources()
                )
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "recipe not found"));
        RecipeDetailResponse response = recipeMapper.toDetail(recipe);
        var ingredients = recipeIngredientRepository.findAllByRecipeIdOrderByDisplayOrderAsc(recipe.getId());
        response.setIngredients(ingredients.stream()
                .map(recipeMapper::toIngredient)
                .toList());
        response.setNutrition(nutritionService.calculateRecipe(ingredients, recipe.getServings()));
        response.setSteps(recipeStepRepository.findAllByRecipeIdOrderByStepNumberAsc(recipe.getId()).stream()
                .map(recipeMapper::toStep)
                .toList());
        return response;
    }

    private PageResponse<RecipeSummaryResponse> search(RecipeSearchRequest request, UUID foodId) {
        Pageable pageable = pageable(request);
        String normalizedSearch = foodNameNormalizer.normalize(request.getSearch());
        return PageResponse.fromPage(recipeRepository
                .findAll(RecipeSpecification.publicCatalog(request, normalizedSearch, foodId), pageable)
                .map(recipeMapper::toSummary));
    }

    private Pageable pageable(RecipeSearchRequest request) {
        if (request == null) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "recipe search request is required");
        }
        if (request.getSize() > MAX_PAGE_SIZE) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "page size must not exceed " + MAX_PAGE_SIZE);
        }
        if (request.getSearch() != null && request.getSearch().length() > MAX_SEARCH_LENGTH) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "search must not exceed 255 characters");
        }
        if (request.getSortBy() == null || !SORT_FIELDS.contains(request.getSortBy())) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "unsupported recipe sort field");
        }
        if (request.getDirection() == null) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "sort direction is required");
        }
        return PageUtil.createPageable(request, request.getSortBy());
    }
}
