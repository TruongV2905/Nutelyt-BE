package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.DataConfidence;
import com.nqt.nutelyt_be.entity.FoodNutrient;
import com.nqt.nutelyt_be.entity.Nutrient;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.mapper.NutritionMapper;
import com.nqt.nutelyt_be.model.response.FoodNutrientResponse;
import com.nqt.nutelyt_be.model.response.RecipeNutrientResponse;
import com.nqt.nutelyt_be.model.response.RecipeNutritionResponse;
import com.nqt.nutelyt_be.repository.FoodNutrientRepository;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NutritionService implements INutrition {
    private static final MathContext PRECISION = MathContext.DECIMAL128;
    private final FoodNutrientRepository foodNutrientRepository;
    private final NutritionMapper nutritionMapper;

    @Override
    public List<FoodNutrientResponse> getFoodNutrients(UUID foodId) {
        return load(List.of(foodId)).stream()
                .filter(this::usable)
                .map(nutritionMapper::toFoodNutrient)
                .toList();
    }

    @Override
    public RecipeNutritionResponse calculateRecipe(List<RecipeIngredient> ingredients, Integer servings) {
        return calculate(ingredients, servings, load(foodIds(ingredients)));
    }

    @Override
    public Map<UUID, RecipeNutritionResponse> calculateRecipes(List<Recipe> recipes,
            Map<UUID, List<RecipeIngredient>> ingredientsByRecipe) {
        List<RecipeIngredient> allIngredients = recipes.stream()
                .flatMap(recipe -> ingredientsByRecipe.getOrDefault(recipe.getId(), List.of()).stream())
                .toList();
        Map<UUID, List<FoodNutrient>> factsByFood = load(foodIds(allIngredients)).stream()
                .collect(Collectors.groupingBy(fact -> fact.getFood().getId()));
        Map<UUID, RecipeNutritionResponse> result = new LinkedHashMap<>();
        for (Recipe recipe : recipes) {
            List<RecipeIngredient> ingredients = ingredientsByRecipe.getOrDefault(recipe.getId(), List.of());
            // A recipe must not inherit nutrients belonging only to other candidates in the batch.
            List<FoodNutrient> facts = foodIds(ingredients).stream()
                    .flatMap(foodId -> factsByFood.getOrDefault(foodId, List.of()).stream())
                    .sorted(java.util.Comparator.comparing(fact -> fact.getNutrient().getCode()))
                    .toList();
            result.put(recipe.getId(), calculate(ingredients, recipe.getServings(), facts));
        }
        return result;
    }

    private List<UUID> foodIds(List<RecipeIngredient> ingredients) {
        return ingredients.stream().filter(ingredient -> ingredient.getFood() != null)
                .map(ingredient -> ingredient.getFood().getId()).filter(java.util.Objects::nonNull)
                .distinct().toList();
    }

    private RecipeNutritionResponse calculate(List<RecipeIngredient> ingredients, Integer servings,
            List<FoodNutrient> facts) {
        Map<UUID, Map<UUID, FoodNutrient>> byFood = facts.stream().collect(Collectors.groupingBy(
                fact -> fact.getFood().getId(),
                Collectors.toMap(fact -> fact.getNutrient().getId(), Function.identity())));
        Map<UUID, Nutrient> nutrients = new LinkedHashMap<>();
        facts.forEach(fact -> nutrients.putIfAbsent(fact.getNutrient().getId(), fact.getNutrient()));

        List<RecipeNutrientResponse> values = new ArrayList<>();
        for (Nutrient nutrient : nutrients.values()) {
            RecipeNutrientResponse value = nutritionMapper.toRecipeNutrient(nutrient);
            BigDecimal total = BigDecimal.ZERO;
            boolean complete = !ingredients.isEmpty();
            for (RecipeIngredient ingredient : ingredients) {
                FoodNutrient fact = ingredient.getFood() == null ? null
                        : byFood.getOrDefault(ingredient.getFood().getId(), Map.of()).get(nutrient.getId());
                BigDecimal contribution = contribution(ingredient, fact);
                if (contribution == null) {
                    complete = false;
                    break;
                }
                total = total.add(contribution);
            }
            value.setConfidence(complete ? DataConfidence.KNOWN : DataConfidence.UNKNOWN);
            if (complete) {
                value.setTotalAmount(total.setScale(4, RoundingMode.HALF_UP));
                if (servings != null && servings > 0) {
                    value.setPerServingAmount(total.divide(BigDecimal.valueOf(servings), 4, RoundingMode.HALF_UP));
                }
            }
            values.add(value);
        }
        boolean complete = !values.isEmpty() && servings != null && servings > 0
                && values.stream().allMatch(value -> value.getConfidence() == DataConfidence.KNOWN);
        return RecipeNutritionResponse.builder()
                .confidence(complete ? DataConfidence.KNOWN : DataConfidence.UNKNOWN)
                .servings(servings)
                .nutrients(values)
                .build();
    }

    private List<FoodNutrient> load(List<UUID> foodIds) {
        return foodIds.isEmpty() ? List.of() : foodNutrientRepository
                .findAllByFoodIdInAndFoodIsActiveTrueAndNutrientIsActiveTrueOrderByNutrientCodeAsc(foodIds);
    }

    private boolean usable(FoodNutrient fact) {
        return fact.getAmount() != null && fact.getAmount().signum() >= 0
                && fact.getBasisQuantity() != null && fact.getBasisQuantity().signum() > 0
                && fact.getBasisUnit() != null && Boolean.TRUE.equals(fact.getBasisUnit().getIsActive());
    }

    private BigDecimal contribution(RecipeIngredient ingredient, FoodNutrient fact) {
        if (ingredient.getQuantity() == null || ingredient.getQuantity().signum() < 0) {
            return null;
        }
        // An explicitly absent ingredient contributes zero; missing data never does.
        if (ingredient.getQuantity().signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (fact == null || !usable(fact) || ingredient.getFood() == null
                || !Boolean.TRUE.equals(ingredient.getFood().getIsActive())) {
            return null;
        }
        BigDecimal factor = conversionFactor(ingredient.getUnit(), fact.getBasisUnit());
        if (factor == null) {
            return null;
        }
        return ingredient.getQuantity().multiply(factor).multiply(fact.getAmount())
                .divide(fact.getBasisQuantity(), PRECISION);
    }

    private BigDecimal conversionFactor(Unit from, Unit to) {
        if (from == null || to == null || !Boolean.TRUE.equals(from.getIsActive())
                || !Boolean.TRUE.equals(to.getIsActive()) || from.getCode() == null || to.getCode() == null) {
            return null;
        }
        if (from.getCode().equals(to.getCode())) {
            return BigDecimal.ONE;
        }
        // Only exact metric conversions. Volume-to-mass and household units need food-specific data.
        return switch (from.getCode() + ":" + to.getCode()) {
            case "KILOGRAM:GRAM", "LITER:MILLILITER" -> new BigDecimal("1000");
            case "GRAM:KILOGRAM", "MILLILITER:LITER" -> new BigDecimal("0.001");
            default -> null;
        };
    }
}
