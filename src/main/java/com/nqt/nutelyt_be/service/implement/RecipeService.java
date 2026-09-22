package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.constant.RecipeSourceType;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.RecipeStep;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.RecipeMapper;
import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeSearchRequest;
import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.response.AdminRecipeResponse;
import com.nqt.nutelyt_be.model.response.AdminRecipeSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.model.response.RecipeDetailResponse;
import com.nqt.nutelyt_be.model.response.RecipeSummaryResponse;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.RecipeIngredientRepository;
import com.nqt.nutelyt_be.repository.RecipeRepository;
import com.nqt.nutelyt_be.repository.RecipeStepRepository;
import com.nqt.nutelyt_be.repository.UnitRepository;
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
import java.util.ArrayList;
import java.util.List;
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
    UnitRepository unitRepository;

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
        return populateDetail(recipe, recipeMapper.toDetail(recipe));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminRecipeSummaryResponse> searchAdmin(AdminRecipeSearchRequest request) {
        Pageable pageable = pageable(request);
        String normalizedSearch = foodNameNormalizer.normalize(request.getSearch());
        return PageResponse.fromPage(recipeRepository
                .findAll(RecipeSpecification.adminCatalog(request, normalizedSearch), pageable)
                .map(recipeMapper::toAdminSummary));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminRecipeResponse getAdminById(UUID id) {
        Recipe recipe = recipeRepository.findByIdAndOwnerIsNullAndSourceTypeIn(id, RecipeSpecification.publicSources())
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "recipe not found"));
        return populateDetail(recipe, recipeMapper.toAdminDetail(recipe));
    }

    @Override
    @Transactional
    public AdminRecipeResponse create(AdminRecipeRequest request) {
        Recipe recipe = recipeMapper.toEntity(request);
        recipe.setSourceType(RecipeSourceType.ADMIN);
        recipe.setOwner(null);
        recipe.setIsActive(request.isActive() == null || request.isActive());
        var prepared = prepareChildren(recipe, request);
        recipe.setFood(prepared.food());
        recipe.getIngredients().addAll(prepared.ingredients());
        recipe.getSteps().addAll(prepared.steps());
        return savedResponse(recipe);
    }

    @Override
    @Transactional
    public AdminRecipeResponse update(UUID id, AdminRecipeRequest request) {
        Recipe recipe = requireCatalogForUpdate(id);
        var prepared = prepareChildren(recipe, request);
        recipeMapper.update(request, recipe);
        recipe.setFood(prepared.food());
        if (request.isActive() != null) recipe.setIsActive(request.isActive());

        // Delete old steps before reusing step numbers protected by uk_recipe_step.
        // This flush stays inside the transaction, so a later failure restores the old recipe.
        recipe.getIngredients().clear();
        recipe.getSteps().clear();
        recipeRepository.flush();
        recipe.getIngredients().addAll(prepared.ingredients());
        recipe.getSteps().addAll(prepared.steps());
        return savedResponse(recipe);
    }

    @Override
    @Transactional
    public AdminRecipeResponse updateStatus(UUID id, CatalogStatusRequest request) {
        if (request == null || request.getIsActive() == null) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "recipe status is required");
        }
        Recipe recipe = requireCatalogForUpdate(id);
        recipe.setIsActive(request.getIsActive());
        return savedResponse(recipe);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Recipe recipe = requireCatalogForUpdate(id);
        recipe.setIsActive(false);
        recipeRepository.saveAndFlush(recipe);
    }

    private Recipe requireCatalogForUpdate(UUID id) {
        return recipeRepository.lockCatalogById(id, RecipeSpecification.publicSources())
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "recipe not found"));
    }

    private AdminRecipeResponse savedResponse(Recipe recipe) {
        Recipe saved = recipeRepository.saveAndFlush(recipe);
        return populateDetail(saved, recipeMapper.toAdminDetail(saved));
    }

    private PreparedChildren prepareChildren(Recipe recipe, AdminRecipeRequest request) {
        Food dish = requireFood(request.foodId(), Set.of(FoodType.DISH));
        List<RecipeIngredient> ingredients = new ArrayList<>();
        for (var input : request.ingredients()) {
            Food food = requireFood(input.foodId(), Set.of(FoodType.INGREDIENT, FoodType.SEASONING));
            var unit = unitRepository.findById(input.unitId()).filter(value -> Boolean.TRUE.equals(value.getIsActive()))
                    .orElseThrow(() -> new GlobalException(ErrorCode.DATA_INVALID, "ingredient unit must be active"));
            RecipeIngredient ingredient = recipeMapper.toIngredientEntity(input);
            ingredient.setRecipe(recipe);
            ingredient.setFood(food);
            ingredient.setUnit(unit);
            ingredient.setDisplayOrder(ingredients.size() + 1);
            if (input.rawText() == null || input.rawText().isBlank()) {
                ingredient.setRawText(input.quantity().toPlainString() + " " + unit.getSymbol() + " " + food.getName());
            }
            ingredients.add(ingredient);
        }
        List<RecipeStep> steps = new ArrayList<>();
        if (request.steps() != null) {
            for (var input : request.steps()) {
                RecipeStep step = recipeMapper.toStepEntity(input);
                step.setRecipe(recipe);
                step.setStepNumber(steps.size() + 1);
                steps.add(step);
            }
        }
        return new PreparedChildren(dish, ingredients, steps);
    }

    private Food requireFood(UUID id, Set<FoodType> types) {
        return foodRepository.findByIdAndIsActiveTrue(id).filter(food -> types.contains(food.getType()))
                .orElseThrow(() -> new GlobalException(ErrorCode.DATA_INVALID, "food must be active and have the required type"));
    }

    private <T extends RecipeDetailResponse> T populateDetail(Recipe recipe, T response) {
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

    private record PreparedChildren(Food food, List<RecipeIngredient> ingredients, List<RecipeStep> steps) {}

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
