package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.DataConfidence;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.FoodNutrientsRequest;
import com.nqt.nutelyt_be.model.request.NutrientRequest;
import com.nqt.nutelyt_be.model.request.UnitRequest;
import com.nqt.nutelyt_be.model.response.NutrientResponse;
import com.nqt.nutelyt_be.model.response.UnitResponse;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.NutrientRepository;
import com.nqt.nutelyt_be.repository.UnitRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.dao.DataIntegrityViolationException;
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
    private final FoodRepository foodRepository;
    private final UnitRepository unitRepository;
    private final NutrientRepository nutrientRepository;
    private final EntityManager entityManager;

    @Override
    public List<FoodNutrientResponse> getAdminFoodNutrients(UUID foodId) {
        return foodNutrientRepository.findAllByFoodIdOrderByNutrientCodeAsc(foodId).stream()
                .map(nutritionMapper::toFoodNutrient).toList();
    }

    @Override
    @Transactional
    public List<FoodNutrientResponse> replaceFoodNutrients(UUID foodId, FoodNutrientsRequest request) {
        if (request == null || request.nutrients() == null) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "nutrient facts are required");
        }
        var food = foodRepository.findById(foodId)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "food not found"));
        // Serialize full replacements of the same food without changing its catalog metadata.
        entityManager.lock(food, LockModeType.PESSIMISTIC_WRITE);
        var replacements = new LinkedHashMap<UUID, FoodNutrient>();
        for (var input : request.nutrients()) {
            validateFact(input);
            if (replacements.containsKey(input.nutrientId()))
                throw new GlobalException(ErrorCode.DATA_INVALID, "duplicate nutrient in food facts");
            var nutrient = nutrientRepository.findById(input.nutrientId())
                    .filter(n -> Boolean.TRUE.equals(n.getIsActive()))
                    .orElseThrow(() -> new GlobalException(ErrorCode.DATA_INVALID, "nutrient is invalid or inactive"));
            var unit = unitRepository.findById(input.basisUnitId())
                    .filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                    .orElseThrow(() -> new GlobalException(ErrorCode.DATA_INVALID, "basis unit is invalid or inactive"));
            replacements.put(input.nutrientId(), FoodNutrient.builder().food(food).nutrient(nutrient)
                    .amount(scale(input.amount())).basisQuantity(scale(input.basisQuantity())).basisUnit(unit).build());
        }
        var existing = foodNutrientRepository.findAllByFoodIdOrderByNutrientCodeAsc(foodId);
        // Update existing rows in place so repeated PUTs cannot collide with the unique food/nutrient key.
        for (var fact : existing) {
            var replacement = replacements.remove(fact.getNutrient().getId());
            if (replacement == null) foodNutrientRepository.delete(fact);
            else {
                fact.setAmount(replacement.getAmount());
                fact.setBasisQuantity(replacement.getBasisQuantity());
                fact.setBasisUnit(replacement.getBasisUnit());
            }
        }
        foodNutrientRepository.saveAll(replacements.values());
        foodNutrientRepository.flush();
        return getAdminFoodNutrients(foodId);
    }

    @Override
    public List<UnitResponse> getUnits() {
        return unitRepository.findAllByIsActiveTrueOrderByCodeAsc().stream().map(nutritionMapper::toUnit).toList();
    }

    @Override
    @Transactional
    public UnitResponse createUnit(UnitRequest request) {
        if (request == null || request.code() == null || request.code().isBlank()
                || request.name() == null || request.name().isBlank()
                || request.symbol() == null || request.symbol().isBlank()) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "unit definition is required");
        }
        if (unitRepository.findByCode(request.code()).isPresent())
            throw new GlobalException(ErrorCode.CONFLICT, "unit code already exists");
        try {
            return nutritionMapper.toUnit(unitRepository.saveAndFlush(nutritionMapper.toUnitEntity(request)));
        } catch (DataIntegrityViolationException duplicate) {
            throw new GlobalException(ErrorCode.CONFLICT, "unit code already exists");
        }
    }

    @Override
    public List<NutrientResponse> getNutrients() {
        return nutrientRepository.findAllByIsActiveTrueOrderByCodeAsc().stream().map(nutritionMapper::toNutrient).toList();
    }

    @Override
    @Transactional
    public NutrientResponse createNutrient(NutrientRequest request) {
        if (request == null || request.code() == null || request.code().isBlank()
                || request.name() == null || request.name().isBlank()
                || request.unit() == null || request.unit().isBlank()) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "nutrient definition is required");
        }
        var standardUnit = Map.of("ENERGY", "kcal", "PROTEIN", "g", "CARBOHYDRATE", "g",
                "FAT", "g", "SUGAR", "g", "FIBER", "g", "SODIUM", "mg").get(request.code());
        if (standardUnit != null && !standardUnit.equals(request.unit().strip()))
            throw new GlobalException(ErrorCode.DATA_INVALID, "nutrient unit must be " + standardUnit);
        if (nutrientRepository.existsByCode(request.code()))
            throw new GlobalException(ErrorCode.CONFLICT, "nutrient code already exists");
        try {
            return nutritionMapper.toNutrient(nutrientRepository.saveAndFlush(nutritionMapper.toNutrientEntity(request)));
        } catch (DataIntegrityViolationException duplicate) {
            throw new GlobalException(ErrorCode.CONFLICT, "nutrient code already exists");
        }
    }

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

    private void validateFact(FoodNutrientsRequest.Fact input) {
        if (input == null || input.nutrientId() == null || input.basisUnitId() == null
                || input.amount() == null || input.basisQuantity() == null
                || input.amount().signum() < 0 || input.basisQuantity().signum() <= 0) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "nutrient fact values are invalid");
        }
    }

    private BigDecimal scale(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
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
