package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.*;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.service.interfaces.ILogMeal;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import com.nqt.nutelyt_be.specification.RecipeSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.util.*;

@Service @RequiredArgsConstructor
public class MealDataService {
    private final RecipeRepository recipes;
    private final FoodRepository foods;
    private final UnitRepository units;
    private final RecipeIngredientRepository ingredients;
    private final RecipeStepRepository steps;
    private final HealthProfileRepository profiles;
    private final RecipeMapper recipeMapper;
    private final INutrition nutrition;
    private final FoodNameNormalizer normalizer;
    private final HealthRuleEngine rules;
    private final MealInteractionStrategyFactory strategies;

    @Transactional(readOnly = true)
    public Prepared prepare(UUID userId, FoodAnalysisRequest request) {
        if (!request.isSelectionValid()) throw new GlobalException(ErrorCode.DATA_INVALID, "select a recipe, dish name or measured food");
        if (request.foodId() != null) {
            Food food = foods.findByIdAndIsActiveTrue(request.foodId()).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
            Unit unit = units.findById(request.unitId()).filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                    .orElseThrow(() -> new GlobalException(ErrorCode.DATA_INVALID, "invalid portion unit"));
            // An in-memory measured portion, never a fabricated or persisted recipe.
            Recipe portion = Recipe.builder().food(food).name(food.getName()).description(food.getDescription()).servings(1).build();
            portion.getIngredients().add(RecipeIngredient.builder().food(food).quantity(request.quantity()).unit(unit)
                    .rawText(request.quantity().toPlainString() + " " + unit.getSymbol() + " " + food.getName()).build());
            return prepareRecipe(userId, portion, request.eatingContext(), request.servingAmount());
        }
        Recipe recipe = resolve(userId, request.recipeId(), request.dishName());
        return prepareRecipe(userId, recipe, request.eatingContext(), request.servingAmount());
    }

    @Transactional(readOnly = true)
    public Prepared prepareRecipe(UUID userId, Recipe recipe, EatingContext context, BigDecimal servings) {
        var strategy = strategies.get(context);
        List<RecipeIngredient> items = recipe.getId() == null ? recipe.getIngredients()
                : ingredients.findAllByRecipeIdOrderByDisplayOrderAsc(recipe.getId());
        RecipeDetailResponse detail = recipeMapper.toDetail(recipe);
        detail.setIngredients(items.stream().map(recipeMapper::toIngredient).toList());
        detail.setSteps((recipe.getId() == null ? recipe.getSteps()
                : steps.findAllByRecipeIdOrderByStepNumberAsc(recipe.getId())).stream().map(recipeMapper::toStep).toList());
        var recipeNutrition = nutrition.calculateRecipe(items, recipe.getServings());
        detail.setNutrition(useDishServingNutritionWhenRecipeUnknown(recipe, recipeNutrition));
        var values = scale(detail.getNutrition(), servings, context);
        var profile = context(userId);
        boolean usingReviewedDishFacts = recipeNutrition.getConfidence() != DataConfidence.KNOWN
                && detail.getNutrition().getConfidence() == DataConfidence.KNOWN
                && Boolean.TRUE.equals(recipe.getFood().getSafetyReviewed());
        var assessmentItems = usingReviewedDishFacts ? List.of(dishServing(recipe, requireServingUnit())) : items;
        var assessment = rules.evaluate(profile, assessmentItems, values);
        PortionResponse portion = recommendedPortion(assessment);
        List<String> actions = recipe.getSourceType() == null
                ? strategy.actions().stream().filter(action -> !action.equals("ADJUST_RECIPE")).toList() : strategy.actions();
        return new Prepared(recipe, items, detail, profile, values, assessment, portion, actions);
    }

    @Transactional(readOnly = true)
    public Prepared prepareEatingOut(UUID userId, ILogMeal.Result detected, BigDecimal servings) {
        UserNutritionContext profile = context(userId);
        List<RecipeIngredient> items = detected.ingredients().stream().map(ingredient -> {
            String normalized = normalizer.normalize(ingredient.name());
            List<Food> matches = normalized == null || normalized.isBlank() ? List.of() : foods.resolveIngredient(normalized);
            Food matched = matches.size() == 1 ? matches.getFirst() : null;
            Unit unit = ingredient.unit() == null ? null : Unit.builder()
                    .code(ingredient.unit().toUpperCase(Locale.ROOT)).name(ingredient.unit())
                    .symbol(ingredient.unit()).build();
            return RecipeIngredient.builder().food(matched).quantity(ingredient.amount()).unit(unit)
                    .rawText(externalIngredientText(ingredient)).build();
        }).toList();

        RecipeNutritionResponse baseNutrition = externalNutrition(detected.nutrients());
        Map<String, NutrientValue> values = scale(baseNutrition, servings, EatingContext.EATING_OUT);
        AssessmentResponse assessment = rules.evaluateExternal(profile, items, values);
        RecipeDetailResponse detail = RecipeDetailResponse.builder()
                .food(FoodSummaryResponse.builder().name(detected.dishName()).type(FoodType.DISH).build())
                .name(detected.dishName()).description("Ước tính từ ảnh bởi LogMeal")
                .servings(1).sourceType(RecipeSourceType.AI)
                .ingredients(externalIngredientResponses(detected.ingredients(), items))
                .steps(List.of()).nutrition(baseNutrition).build();
        Food transientDish = Food.builder().name(detected.dishName()).normalizedName(normalizer.normalize(detected.dishName()))
                .type(FoodType.DISH).isActive(true).safetyReviewed(false).build();
        Recipe transientRecipe = Recipe.builder().food(transientDish).name(detected.dishName()).servings(1)
                .sourceType(RecipeSourceType.AI).ingredients(new ArrayList<>(items)).build();
        return new Prepared(transientRecipe, items, detail, profile, values, assessment,
                recommendedPortion(assessment), strategies.get(EatingContext.EATING_OUT).actions());
    }

    private List<RecipeIngredientResponse> externalIngredientResponses(List<ILogMeal.Ingredient> detected,
            List<RecipeIngredient> items) {
        List<RecipeIngredientResponse> result = new ArrayList<>();
        for (int index = 0; index < detected.size(); index++) {
            ILogMeal.Ingredient ingredient = detected.get(index);
            Food matched = items.get(index).getFood();
            FoodSummaryResponse food = FoodSummaryResponse.builder().id(matched == null ? null : matched.getId())
                    .name(ingredient.name()).type(matched == null ? FoodType.INGREDIENT : matched.getType()).build();
            UnitResponse unit = ingredient.unit() == null ? null : UnitResponse.builder()
                    .code(ingredient.unit().toUpperCase(Locale.ROOT)).name(ingredient.unit())
                    .symbol(ingredient.unit()).build();
            result.add(RecipeIngredientResponse.builder().food(food).rawText(externalIngredientText(ingredient))
                    .quantity(ingredient.amount()).unit(unit).displayOrder(index + 1).build());
        }
        return List.copyOf(result);
    }

    private RecipeNutritionResponse externalNutrition(Map<String, NutrientValue> nutrients) {
        List<RecipeNutrientResponse> values = nutrients.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(entry -> {
            RecipeNutrientResponse value = new RecipeNutrientResponse();
            value.setCode(entry.getKey());
            value.setName(entry.getKey());
            value.setUnit(entry.getValue().unit());
            value.setTotalAmount(entry.getValue().amount());
            value.setPerServingAmount(entry.getValue().amount());
            value.setConfidence(DataConfidence.ESTIMATED);
            return value;
        }).toList();
        return RecipeNutritionResponse.builder().confidence(DataConfidence.ESTIMATED).servings(1).nutrients(values).build();
    }

    private String externalIngredientText(ILogMeal.Ingredient ingredient) {
        String quantity = ingredient.amount() == null ? "" : ingredient.amount().stripTrailingZeros().toPlainString() + " ";
        String unit = ingredient.unit() == null ? "" : ingredient.unit() + " ";
        return quantity + unit + ingredient.name();
    }

    private PortionResponse recommendedPortion(AssessmentResponse assessment) {
        boolean caution = assessment.observations().stream().anyMatch(o -> o.scoreDelta() < 0);
        boolean canSuggest = !assessment.hardConflict() && (assessment.score() != null || caution);
        return new PortionResponse(
                !canSuggest ? null : caution ? new BigDecimal("0.5") : BigDecimal.ONE,
                !canSuggest ? null : BigDecimal.ONE, "SERVING",
                canSuggest ? DataConfidence.ESTIMATED : DataConfidence.UNKNOWN,
                assessment.observations().stream().filter(o -> o.scoreDelta() < 0)
                        .map(AssessmentResponse.Observation::code).distinct().toList());
    }

    /**
     * A DISH fact is safe to use as a recipe fallback only when it is explicitly
     * stored per SERVING. Facts per gram/ml cannot be converted without the
     * recipe's finished weight or volume.
     */
    private RecipeNutritionResponse useDishServingNutritionWhenRecipeUnknown(
            Recipe recipe, RecipeNutritionResponse calculated) {
        if (calculated != null && calculated.getConfidence() == DataConfidence.KNOWN) return calculated;
        if (recipe.getFood() == null || recipe.getFood().getId() == null) return calculated;
        Unit serving = findServingUnit();
        if (serving == null) return calculated;
        var dishPortion = dishServing(recipe, serving);
        var direct = nutrition.calculateRecipe(List.of(dishPortion), 1);
        return direct.getConfidence() == DataConfidence.KNOWN ? direct : calculated;
    }

    private RecipeIngredient dishServing(Recipe recipe, Unit serving) {
        return RecipeIngredient.builder().food(recipe.getFood()).quantity(BigDecimal.ONE)
                .unit(serving).rawText("1 " + serving.getSymbol() + " " + recipe.getFood().getName()).build();
    }

    private Unit findServingUnit() {
        return units.findByCode("SERVING").filter(unit -> Boolean.TRUE.equals(unit.getIsActive())).orElse(null);
    }

    private Unit requireServingUnit() {
        return Objects.requireNonNull(findServingUnit(), "active SERVING unit is required for dish nutrition");
    }

    @Transactional(readOnly = true)
    public List<RecommendationPrepared> prepareRecommendationRecipes(List<Recipe> candidates,
            UserNutritionContext profile) {
        if (candidates.isEmpty()) return List.of();
        var itemsByRecipe = ingredients.findAllByRecipeIdInOrderByDisplayOrderAsc(
                candidates.stream().map(Recipe::getId).toList()).stream()
                .collect(java.util.stream.Collectors.groupingBy(item -> item.getRecipe().getId()));
        var nutritionByRecipe = nutrition.calculateRecipes(candidates, itemsByRecipe);
        return candidates.stream().map(recipe -> {
            var items = itemsByRecipe.getOrDefault(recipe.getId(), List.of());
            var values = scale(nutritionByRecipe.get(recipe.getId()), BigDecimal.ONE, EatingContext.HOME_RECOMMENDATION);
            return new RecommendationPrepared(recipe, items, values, rules.evaluate(profile, items, values));
        }).toList();
    }

    public record RecommendationPrepared(Recipe recipe, List<RecipeIngredient> ingredients,
            Map<String, NutrientValue> nutrients, AssessmentResponse assessment) {}

    @Transactional(readOnly = true)
    public List<Prepared> prepareChatRecipes(UUID userId, String dishName, EatingContext context, int limit) {
        if (dishName == null || dishName.isBlank()) return List.of();
        return findDishes(dishName, Math.clamp(limit, 1, 3)).stream()
                .map(recipe -> prepareRecipe(userId, recipe,
                        context == null ? EatingContext.HOME_CUSTOM : context, BigDecimal.ONE)).toList();
    }

    @Transactional(readOnly = true)
    public UserNutritionContext context(UUID userId) {
        var profile = profiles.findByUserId(userId);
        if (profile.isEmpty()) return new UserNutritionContext(null, null, Set.of(), Set.of(), Set.of(), Set.of(), false);
        var p = profile.get();
        return new UserNutritionContext(p.getDiet() == null ? null : p.getDiet().getCode(),
                p.getHealthGoal() == null ? null : p.getHealthGoal().getCode(),
                p.getMedicalConditions().stream().map(MedicalCondition::getCode).collect(java.util.stream.Collectors.toSet()),
                p.getAllergies().stream().map(Allergy::getId).collect(java.util.stream.Collectors.toSet()),
                p.getAllergies().stream().map(a -> new UserNutritionContext.AllergyContext(a.getCode(), a.getName()))
                        .collect(java.util.stream.Collectors.toSet()),
                Set.copyOf(p.getCustomAllergies()), true);
    }

    public Map<String, NutrientValue> scale(RecipeNutritionResponse base, BigDecimal servings, EatingContext context) {
        var result = new TreeMap<String, NutrientValue>();
        NutrientCodes.coreUnits()
                .forEach((code, unit) -> result.put(code, new NutrientValue(unit, null, DataConfidence.UNKNOWN)));
        for (var nutrient : base.getNutrients()) {
            BigDecimal amount = nutrient.getPerServingAmount() == null ? null
                    : nutrient.getPerServingAmount().multiply(servings).setScale(4, RoundingMode.HALF_UP);
            var value = new NutrientValue(nutrient.getUnit(), amount,
                    amount == null ? DataConfidence.UNKNOWN : strategies.get(context).confidence(nutrient.getConfidence()));
            result.put(nutrient.getCode(), value);
            String canonicalCode = NutrientCodes.canonical(nutrient.getCode());
            NutrientValue canonicalValue = result.get(canonicalCode);
            if (!canonicalCode.equals(nutrient.getCode()) && value.amount() != null
                    && (canonicalValue == null || canonicalValue.amount() == null)
                    && Objects.equals(NutrientCodes.standardUnit(canonicalCode), value.unit())) {
                result.put(canonicalCode, value);
            }
        }
        return result;
    }

    private Recipe resolve(UUID userId, UUID recipeId, String name) {
        if (recipeId != null) {
            Recipe recipe = recipes.findById(recipeId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
            boolean publicRecipe = recipe.getOwner() == null && RecipeSpecification.publicSources().contains(recipe.getSourceType());
            boolean owned = recipe.getOwner() != null && recipe.getOwner().getId().equals(userId);
            if (!Boolean.TRUE.equals(recipe.getIsActive()) || !Boolean.TRUE.equals(recipe.getFood().getIsActive()) || !(publicRecipe || owned))
                throw new GlobalException(ErrorCode.NOT_FOUND);
            return recipe;
        }
        if (name == null || name.isBlank()) throw new GlobalException(ErrorCode.DATA_INVALID, "recipeId or dishName is required");
        var matches = findDish(name);
        if (matches.isEmpty()) throw new GlobalException(ErrorCode.NOT_FOUND, "dish could not be resolved");
        if (matches.getTotalElements() > 1) throw new GlobalException(ErrorCode.CONFLICT, "ambiguous dish; select a recipeId from the catalog");
        return matches.getContent().getFirst();
    }

    private org.springframework.data.domain.Page<Recipe> findDish(String name) {
        return findDishes(name, 2);
    }

    private org.springframework.data.domain.Page<Recipe> findDishes(String name, int limit) {
        String normalized = normalizer.normalize(name);
        if (normalized == null || normalized.isBlank()) return org.springframework.data.domain.Page.empty();
        var page = org.springframework.data.domain.PageRequest.of(0, limit,
                org.springframework.data.domain.Sort.by("name").and(org.springframework.data.domain.Sort.by("id")));
        var exact = recipes.findAll(RecipeSpecification.dishName(name, normalized, true), page);
        return exact.isEmpty() ? recipes.findAll(RecipeSpecification.dishName(name, normalized, false), page) : exact;
    }

    public record Prepared(Recipe recipe, List<RecipeIngredient> ingredients, RecipeDetailResponse detail,
            UserNutritionContext user, Map<String, NutrientValue> nutrients,
            AssessmentResponse assessment, PortionResponse portion, List<String> actions) {
        public Map<String, Object> aiContext() {
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("dishName", detail.getName());
            context.put("user", Map.of("diet", Objects.toString(user.dietCode(), ""),
                    "goal", Objects.toString(user.goalCode(), ""), "conditions", user.medicalConditionCodes(),
                    "allergies", user.allergies(),
                    "customAllergies", user.customAllergies()));
            context.put("nutrition", nutrients);
            context.put("assessment", assessment);
            context.put("portion", portion);
            return context;
        }
    }
}
