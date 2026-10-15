package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.AiNutritionProperties;
import com.nqt.nutelyt_be.constant.EatingContext;
import com.nqt.nutelyt_be.constant.RecommendationInputMode;
import com.nqt.nutelyt_be.constant.SuitabilityLevel;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.mapper.RecipeMapper;
import com.nqt.nutelyt_be.model.request.MealRecommendationRequest;
import com.nqt.nutelyt_be.model.response.AssessmentResponse;
import com.nqt.nutelyt_be.model.response.UserNutritionContext;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.MealLogRepository;
import com.nqt.nutelyt_be.repository.RecipeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RecommendationCandidateServiceTest {
    private final FoodRepository foods = mock(FoodRepository.class);
    private final RecipeRepository recipes = mock(RecipeRepository.class);
    private final MealLogRepository logs = mock(MealLogRepository.class);
    private final MealDataService data = mock(MealDataService.class);
    private final RecipeMapper mapper = mock(RecipeMapper.class);
    private final RecommendationCandidateService service = new RecommendationCandidateService(foods, recipes, logs,
            new FoodNameNormalizer(), data, mapper, new AiNutritionProperties());
    private final UUID userId = UUID.randomUUID();
    private final UserNutritionContext profile = new UserNutritionContext(null, null, Set.of(), Set.of(), Set.of(), Set.of(), true);

    @Test
    void coverageCountsDistinctRequiredFoodsAndIgnoresExplicitlyAbsentIngredients() {
        Food beans = food("Beans"), rice = food("Rice"), salt = food("Salt"), absent = food("Absent");
        Recipe recipe = recipe("Recipe");
        when(foods.resolveIngredient("beans")).thenReturn(List.of(beans));
        prepare(List.of(prepared(recipe, List.of(ingredient(beans, true, "20"), ingredient(beans, false, "50"),
                ingredient(beans, false, "30"), ingredient(rice, false, "100"),
                ingredient(salt, true, "1"), ingredient(absent, false, "0")), 90, false, true)));

        var result = service.select(userId, new MealRecommendationRequest(null, EatingContext.HOME_RECOMMENDATION,
                RecommendationInputMode.BY_INGREDIENTS,
                List.of(new MealRecommendationRequest.IngredientInput(null, "Beans"),
                        new MealRecommendationRequest.IngredientInput(null, " beans ")), null, 3));

        var candidate = result.candidates().getFirst();
        assertEquals(new BigDecimal("0.5000"), candidate.ingredientCoverage());
        assertEquals(List.of("Beans"), candidate.matchedIngredients());
        assertEquals(List.of("Rice"), candidate.missingIngredients());
        assertEquals(List.of("Salt"), candidate.optionalIngredients());
        verify(foods, times(1)).resolveIngredient("beans");
        verify(data, times(1)).context(userId);
        verify(data, times(1)).prepareRecommendationRecipes(List.of(recipe), profile);
    }

    @Test
    void excludesHardConflictsAndRanksRecentMealsAfterUnseenMeals() {
        Recipe recent = recipe("Recent"), unseen = recipe("Unseen"), conflict = recipe("Conflict");
        prepare(List.of(prepared(recent, List.of(), 100, false, true),
                prepared(unseen, List.of(), 70, false, true), prepared(conflict, List.of(), 100, true, true)));
        when(logs.findRecentRecipeIds(eq(userId), any(), any())).thenReturn(Set.of(recent.getId()));

        var result = service.select(userId, automatic());

        assertEquals(List.of(unseen.getId(), recent.getId()), result.candidates().stream().map(c -> c.recipeId()).toList());
        assertTrue(result.candidates().stream().allMatch(candidate -> candidate.ingredientCoverage() == null));
    }

    @Test
    void incompleteSafetyRemainsVisibleForConfirmationWhenThereIsNoKnownConflict() {
        Recipe recipe = recipe("Unknown ingredients");
        var allergic = new UserNutritionContext(null, null, Set.of(), Set.of(UUID.randomUUID()), Set.of(), Set.of(), true);
        when(recipes.findAll(org.mockito.ArgumentMatchers.<Specification<Recipe>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(recipe)));
        when(data.context(userId)).thenReturn(allergic);
        when(data.prepareRecommendationRecipes(List.of(recipe), allergic))
                .thenReturn(List.of(prepared(recipe, List.of(), null, false, false)));

        var result = service.select(userId, automatic());

        assertEquals(1, result.candidates().size());
        assertFalse(result.candidates().getFirst().assessment().safetyComplete());
    }

    @Test
    void knownSafetyConflictIsStillExcluded() {
        Recipe recipe = recipe("Known conflict");
        prepare(List.of(prepared(recipe, List.of(), 20, true, false)));

        assertTrue(service.select(userId, automatic()).candidates().isEmpty());
    }

    @Test
    void ambiguousAliasesDoNotSelectAnArbitraryIngredientOrLoadCandidates() {
        when(foods.resolveIngredient("beans")).thenReturn(List.of(food("Beans A"), food("Beans B")));
        var result = service.select(userId, new MealRecommendationRequest(null, EatingContext.HOME_RECOMMENDATION,
                RecommendationInputMode.BY_INGREDIENTS,
                List.of(new MealRecommendationRequest.IngredientInput(null, "Beans")), null, 3));

        assertTrue(result.candidates().isEmpty());
        assertEquals(List.of("Beans"), result.unresolved());
        verifyNoInteractions(recipes, data, logs);
    }

    private void prepare(List<MealDataService.RecommendationPrepared> prepared) {
        List<Recipe> pool = prepared.stream().map(MealDataService.RecommendationPrepared::recipe).toList();
        when(recipes.findAll(org.mockito.ArgumentMatchers.<Specification<Recipe>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(pool));
        when(data.context(userId)).thenReturn(profile);
        when(data.prepareRecommendationRecipes(pool, profile)).thenReturn(prepared);
    }

    private MealRecommendationRequest automatic() {
        return new MealRecommendationRequest(null, EatingContext.HOME_RECOMMENDATION,
                RecommendationInputMode.AI_AUTO, List.of(), null, 3);
    }

    private MealDataService.RecommendationPrepared prepared(Recipe recipe, List<RecipeIngredient> ingredients,
            Integer score, boolean conflict, boolean safetyComplete) {
        return new MealDataService.RecommendationPrepared(recipe, ingredients, Map.of(),
                new AssessmentResponse(score, score == null ? SuitabilityLevel.UNKNOWN : SuitabilityLevel.SUITABLE,
                        conflict, safetyComplete, List.of()));
    }

    private Food food(String name) {
        return Food.builder().id(UUID.randomUUID()).name(name).build();
    }

    private Recipe recipe(String name) {
        return Recipe.builder().id(UUID.randomUUID()).name(name).build();
    }

    private RecipeIngredient ingredient(Food food, boolean optional, String quantity) {
        return RecipeIngredient.builder().food(food).optional(optional).quantity(new BigDecimal(quantity)).build();
    }
}
