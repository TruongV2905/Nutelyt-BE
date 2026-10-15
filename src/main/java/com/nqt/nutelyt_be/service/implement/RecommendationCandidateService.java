package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.config.AiNutritionProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.RecipeMapper;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.specification.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.data.domain.Sort;

@Service @RequiredArgsConstructor
public class RecommendationCandidateService {
    private final FoodRepository foods;
    private final RecipeRepository recipes;
    private final MealLogRepository logs;
    private final FoodNameNormalizer normalizer;
    private final MealDataService data;
    private final RecipeMapper mapper;
    private final AiNutritionProperties properties;

    @Transactional(readOnly = true)
    public Selection select(UUID userId, MealRecommendationRequest request) {
        if (request.eatingContext() != EatingContext.HOME_RECOMMENDATION)
            throw new GlobalException(ErrorCode.DATA_INVALID, "recommendations require HOME_RECOMMENDATION");
        if (request.recommendationInputMode() == null)
            throw new GlobalException(ErrorCode.DATA_INVALID, "recommendation input mode is required");
        boolean byIngredients = request.recommendationInputMode() == RecommendationInputMode.BY_INGREDIENTS;
        if (byIngredients && (request.ingredients() == null || request.ingredients().isEmpty()))
            throw new GlobalException(ErrorCode.DATA_INVALID, "ingredients are required for BY_INGREDIENTS");
        if (!byIngredients && request.ingredients() != null && !request.ingredients().isEmpty())
            throw new GlobalException(ErrorCode.DATA_INVALID, "AI_AUTO does not accept ingredient filters");
        Set<UUID> available = new LinkedHashSet<>();
        List<String> unresolved = new ArrayList<>();
        Map<String, List<Food>> resolvedNames = new HashMap<>();
        if (byIngredients) for (var input : request.ingredients()) {
            if (input.foodId() != null) {
                var food = foods.findByIdAndIsActiveTrue(input.foodId())
                        .filter(f -> f.getType() == FoodType.INGREDIENT || f.getType() == FoodType.SEASONING);
                if (food.isEmpty()) throw new GlobalException(ErrorCode.DATA_INVALID, "invalid ingredient foodId");
                available.add(food.get().getId());
            } else {
                String name = normalizer.normalize(input.name());
                if (name == null) throw new GlobalException(ErrorCode.DATA_INVALID, "ingredient foodId or name required");
                var matches = resolvedNames.computeIfAbsent(name, foods::resolveIngredient);
                if (matches.size() == 1) available.add(matches.getFirst().getId());
                else unresolved.add(input.name());
            }
        }
        if (byIngredients && available.isEmpty()) return new Selection(List.of(), unresolved, false);
        var spec = RecipeSpecification.publicCatalog(new RecipeSearchRequest(), null, null);
        if (byIngredients) spec = spec.and(RecipeSpecification.containsAnyIngredient(available));
        var pool = recipes.findAll(spec, org.springframework.data.domain.PageRequest.of(0, properties.getCandidateLimit(),
                Sort.by("name").and(Sort.by("id"))));
        if (pool.isEmpty()) return new Selection(List.of(), unresolved, false);
        var profile = data.context(userId);
        Instant now = Instant.now();
        Set<UUID> recent = logs.findRecentRecipeIds(userId, now.minus(7, ChronoUnit.DAYS), now);
        var candidates = new ArrayList<MealRecommendationResponse.Candidate>();
        for (var prepared : data.prepareRecommendationRecipes(pool.getContent(), profile)) {
            Recipe recipe = prepared.recipe();
            // Incomplete catalog safety data is already exposed through the assessment so the
            // client can warn and ask for confirmation. Only a known conflict must hide a recipe;
            // otherwise imported catalogs whose foods are not reviewed yet produce no cards at all.
            if (prepared.assessment().hardConflict()) continue;
            List<String> matched = new ArrayList<>(), missing = new ArrayList<>(), optional = new ArrayList<>();
            int required = 0, matchedRequired = 0;
            for (RecipeIngredient ingredient : distinctIngredients(prepared.ingredients())) {
                String name = ingredient.getFood() == null ? ingredient.getRawText() : ingredient.getFood().getName();
                boolean match = ingredient.getFood() != null && available.contains(ingredient.getFood().getId());
                if (Boolean.TRUE.equals(ingredient.getOptional())) optional.add(name);
                else { required++; if (match) matchedRequired++; }
                if (match) matched.add(name); else if (!Boolean.TRUE.equals(ingredient.getOptional())) missing.add(name);
            }
            BigDecimal coverage = !byIngredients ? null : required == 0 ? BigDecimal.ONE
                    : BigDecimal.valueOf(matchedRequired).divide(BigDecimal.valueOf(required), 4, RoundingMode.HALF_UP);
            candidates.add(new MealRecommendationResponse.Candidate(recipe.getId(), mapper.toSummary(recipe), coverage,
                    matched, missing, optional, prepared.nutrients(), prepared.assessment()));
        }
        candidates.sort(Comparator
                .comparing((MealRecommendationResponse.Candidate c) -> c.ingredientCoverage() == null ? BigDecimal.ZERO : c.ingredientCoverage()).reversed()
                .thenComparing(c -> recent.contains(c.recipeId()))
                .thenComparing(Comparator.comparingInt((MealRecommendationResponse.Candidate c) ->
                        c.assessment().score() == null ? -1 : c.assessment().score()).reversed())
                .thenComparing(c -> c.recipeId().toString()));
        return new Selection(candidates.stream().limit(request.limit()).toList(), unresolved, pool.hasNext());
    }

    private Collection<RecipeIngredient> distinctIngredients(List<RecipeIngredient> ingredients) {
        Map<String, RecipeIngredient> distinct = new LinkedHashMap<>();
        for (RecipeIngredient ingredient : ingredients) {
            if (ingredient.getQuantity() != null && ingredient.getQuantity().signum() == 0) continue;
            String key = ingredient.getFood() == null
                    ? "raw:" + normalizer.normalize(ingredient.getRawText()) : "food:" + ingredient.getFood().getId();
            distinct.merge(key, ingredient, (first, next) ->
                    Boolean.TRUE.equals(first.getOptional()) && !Boolean.TRUE.equals(next.getOptional()) ? next : first);
        }
        return distinct.values();
    }

    public record Selection(List<MealRecommendationResponse.Candidate> candidates, List<String> unresolved, boolean truncated) {}
}
