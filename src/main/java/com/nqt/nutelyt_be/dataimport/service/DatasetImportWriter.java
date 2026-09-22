package com.nqt.nutelyt_be.dataimport.service;

import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.constant.RecipeSourceType;
import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.dataimport.model.DishKnowledgeImportData;
import com.nqt.nutelyt_be.dataimport.model.DishKnowledgeIngredientImportData;
import com.nqt.nutelyt_be.dataimport.model.IngredientKnowledgeImportData;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.FoodAlias;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.repository.FoodAliasRepository;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.RecipeIngredientRepository;
import com.nqt.nutelyt_be.repository.RecipeRepository;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
public class DatasetImportWriter {
    public static final String SOURCE_NAME = "vietnamese_recipe_dataset";

    private static final Set<FoodType> INGREDIENT_TYPES = Set.of(FoodType.INGREDIENT, FoodType.SEASONING);
    private static final Set<FoodType> DISH_TYPES = Set.of(FoodType.DISH);

    private final FoodRepository foodRepository;
    private final FoodAliasRepository foodAliasRepository;
    private final RecipeRepository recipeRepository;
    private final RecipeIngredientRepository recipeIngredientRepository;
    private final UnitResolver unitResolver;
    private final FoodNameNormalizer normalizer;
    private final EntityManager entityManager;
    private final TransactionTemplate transactions;

    private final Map<SourceKey, UUID> sourceFoodIds = new HashMap<>();
    private final Map<NormalizedKey, Resolution> normalizedFoodIds = new HashMap<>();
    private final Map<String, Resolution> aliasFoodIds = new HashMap<>();

    public DatasetImportWriter(
            FoodRepository foodRepository,
            FoodAliasRepository foodAliasRepository,
            RecipeRepository recipeRepository,
            RecipeIngredientRepository recipeIngredientRepository,
            UnitResolver unitResolver,
            FoodNameNormalizer normalizer,
            EntityManager entityManager,
            PlatformTransactionManager transactionManager
    ) {
        this.foodRepository = foodRepository;
        this.foodAliasRepository = foodAliasRepository;
        this.recipeRepository = recipeRepository;
        this.recipeIngredientRepository = recipeIngredientRepository;
        this.unitResolver = unitResolver;
        this.normalizer = normalizer;
        this.entityManager = entityManager;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public void resetCaches() {
        sourceFoodIds.clear();
        normalizedFoodIds.clear();
        aliasFoodIds.clear();
        unitResolver.clearCache();
    }

    public void writeIngredientBatch(
            List<IngredientKnowledgeImportData> records,
            DatasetImportStatistics statistics
    ) {
        if (records.isEmpty()) {
            return;
        }
        transactions.executeWithoutResult(status -> {
            for (IngredientKnowledgeImportData record : records) {
                writeIngredient(record, statistics);
            }
            entityManager.flush();
            entityManager.clear();
        });
    }

    public void writeDishBatch(List<DishKnowledgeImportData> records, DatasetImportStatistics statistics) {
        if (records.isEmpty()) {
            return;
        }
        transactions.executeWithoutResult(status -> {
            for (DishKnowledgeImportData record : records) {
                writeDish(record, statistics);
            }
            entityManager.flush();
            entityManager.clear();
        });
    }

    private void writeIngredient(IngredientKnowledgeImportData record, DatasetImportStatistics statistics) {
        if (record == null || !isExpectedType(record.type(), "ingredient")) {
            statistics.recordSkipped();
            return;
        }
        String externalId = clean(record.id());
        String name = clean(record.nameVi());
        String normalizedName = preferredNormalizedName(record.nameNormalized(), name);
        if (externalId == null || name == null || normalizedName == null) {
            log.warn("Skipping invalid ingredient dataset record: externalId={}, name={}", externalId, name);
            statistics.recordSkipped();
            return;
        }

        Food food = findBySource(externalId);
        boolean created = false;
        if (food == null) {
            Resolution normalizedMatch = findByNormalized(normalizedName, INGREDIENT_TYPES);
            if (normalizedMatch.ambiguous()) {
                statistics.ambiguousMatch();
                log.warn(
                        "Ambiguous ingredient normalized-name match; no candidate selected: externalId={}, name={}",
                        externalId,
                        name
                );
            } else {
                food = managedReference(normalizedMatch.foodId());
            }
        }
        if (food == null) {
            Resolution aliasMatch = findByAlias(normalizedName, INGREDIENT_TYPES);
            if (aliasMatch.ambiguous()) {
                statistics.ambiguousMatch();
                log.warn(
                        "Ambiguous ingredient alias match; no candidate selected: externalId={}, name={}",
                        externalId,
                        name
                );
            } else {
                food = managedReference(aliasMatch.foodId());
            }
        }
        if (food == null) {
            food = Food.builder()
                    .name(name)
                    .normalizedName(normalizedName)
                    .type(FoodType.INGREDIENT)
                    .category(clean(record.category()))
                    .sourceName(SOURCE_NAME)
                    .sourceExternalId(externalId)
                    .isActive(true)
                    .build();
            foodRepository.save(food);
            created = true;
            statistics.foodCreated();
            statistics.ingredientCreated();
        } else {
            statistics.foodReused();
            applyIngredientData(food, record, externalId, name, normalizedName);
        }

        cacheFood(food, externalId);
        createAliases(food, record, statistics);
        if (!created) {
            foodRepository.save(food);
        }
    }

    private void writeDish(DishKnowledgeImportData record, DatasetImportStatistics statistics) {
        if (record == null || !isExpectedType(record.type(), "dish")) {
            statistics.recordSkipped();
            return;
        }
        String externalId = clean(record.id());
        String name = clean(record.nameVi());
        String normalizedName = preferredNormalizedName(record.nameNormalized(), name);
        if (externalId == null || name == null || normalizedName == null) {
            log.warn("Skipping invalid dish dataset record: externalId={}, name={}", externalId, name);
            statistics.recordSkipped();
            return;
        }

        Food dish = findBySource(externalId);
        if (dish == null) {
            Resolution normalizedMatch = findByNormalized(normalizedName, DISH_TYPES);
            if (normalizedMatch.ambiguous()) {
                statistics.ambiguousMatch();
                log.warn(
                        "Ambiguous dish normalized-name match; no candidate selected: externalId={}, name={}",
                        externalId,
                        name
                );
            } else {
                dish = managedReference(normalizedMatch.foodId());
            }
        }

        if (dish == null) {
            dish = Food.builder()
                    .name(name)
                    .normalizedName(normalizedName)
                    .type(FoodType.DISH)
                    .category(clean(record.category()))
                    .sourceName(SOURCE_NAME)
                    .sourceExternalId(externalId)
                    .isActive(true)
                    .build();
            foodRepository.save(dish);
            statistics.foodCreated();
            statistics.dishCreated();
        } else {
            statistics.foodReused();
            applyDishData(dish, record, externalId, name, normalizedName);
            foodRepository.save(dish);
        }
        cacheFood(dish, externalId);
        Food resolvedDish = dish;

        Recipe recipe = recipeRepository
                .findBySourceTypeAndSourceNameAndSourceExternalId(
                        RecipeSourceType.DATASET,
                        SOURCE_NAME,
                        externalId
                )
                .orElseGet(() -> recipeRepository
                        .findByFoodIdAndSourceTypeAndSourceName(
                                resolvedDish.getId(),
                                RecipeSourceType.DATASET,
                                SOURCE_NAME
                        )
                        .orElse(null));

        boolean newRecipe = recipe == null;
        if (newRecipe) {
            recipe = Recipe.builder()
                    .food(dish)
                    .name(name)
                    .sourceType(RecipeSourceType.DATASET)
                    .sourceName(SOURCE_NAME)
                    .sourceExternalId(externalId)
                    .isActive(true)
                    .build();
            recipeRepository.save(recipe);
            statistics.recipeCreated();
        } else {
            recipe.setFood(dish);
            recipe.setName(name);
            recipe.setSourceExternalId(externalId);
            recipe.setIsActive(true);
            recipeRepository.save(recipe);
            recipeIngredientRepository.deleteAllByRecipeId(recipe.getId());
            statistics.recipeReusedOrUpdated();
        }

        List<RecipeIngredient> ingredients = buildRecipeIngredients(
                recipe,
                record.ingredients(),
                statistics
        );
        recipeIngredientRepository.saveAll(ingredients);
        statistics.recipeIngredientsCreated(ingredients.size());
    }

    private List<RecipeIngredient> buildRecipeIngredients(
            Recipe recipe,
            List<DishKnowledgeIngredientImportData> sourceIngredients,
            DatasetImportStatistics statistics
    ) {
        if (sourceIngredients == null || sourceIngredients.isEmpty()) {
            return List.of();
        }

        List<RecipeIngredient> ingredients = new ArrayList<>(sourceIngredients.size());
        for (int index = 0; index < sourceIngredients.size(); index++) {
            DishKnowledgeIngredientImportData source = sourceIngredients.get(index);
            if (source == null) {
                statistics.recordSkipped();
                continue;
            }
            Food food = resolveRecipeIngredient(source, statistics);
            String rawText = reconstructRawText(source);
            if (rawText == null) {
                statistics.unresolvedIngredient();
                statistics.recordSkipped();
                continue;
            }
            Unit unit = unitResolver.resolve(source.unit(), statistics);
            ingredients.add(RecipeIngredient.builder()
                    .recipe(recipe)
                    .food(food)
                    .rawText(rawText)
                    .quantity(source.quantity())
                    .unit(unit)
                    .displayOrder(index + 1)
                    .build());
        }
        return ingredients;
    }

    private Food resolveRecipeIngredient(
            DishKnowledgeIngredientImportData source,
            DatasetImportStatistics statistics
    ) {
        String externalId = clean(source.ingredientId());
        String name = clean(source.nameVi());
        String normalizedName = preferredNormalizedName(source.nameNormalized(), name);

        Food food = findBySource(externalId);
        if (food == null && normalizedName != null) {
            Resolution normalizedMatch = findByNormalized(normalizedName, INGREDIENT_TYPES);
            if (normalizedMatch.ambiguous()) {
                statistics.ambiguousMatch();
                log.warn(
                        "Ambiguous recipe ingredient normalized-name match; no candidate selected: externalId={}, name={}",
                        externalId,
                        name
                );
            } else {
                food = managedReference(normalizedMatch.foodId());
            }
        }
        if (food == null && normalizedName != null) {
            Resolution aliasMatch = findByAlias(normalizedName, INGREDIENT_TYPES);
            if (aliasMatch.ambiguous()) {
                statistics.ambiguousMatch();
                log.warn(
                        "Ambiguous recipe ingredient alias match; no candidate selected: externalId={}, name={}",
                        externalId,
                        name
                );
            } else {
                food = managedReference(aliasMatch.foodId());
            }
        }
        if (food != null) {
            if (food.getCategory() == null && clean(source.category()) != null) {
                food.setCategory(clean(source.category()));
            }
            if (externalId != null) {
                sourceFoodIds.put(sourceKey(externalId), food.getId());
            }
            return food;
        }
        if (name == null || normalizedName == null) {
            statistics.unresolvedIngredient();
            log.warn(
                    "Recipe ingredient could not be resolved or created: externalId={}, name={}",
                    externalId,
                    name
            );
            return null;
        }

        log.warn(
                "Creating fallback ingredient missing from ingredient knowledge base: externalId={}, name={}",
                externalId,
                name
        );
        Food fallback = Food.builder()
                .name(name)
                .normalizedName(normalizedName)
                .type(FoodType.INGREDIENT)
                .category(clean(source.category()))
                .sourceName(externalId == null ? null : SOURCE_NAME)
                .sourceExternalId(externalId)
                .isActive(true)
                .build();
        foodRepository.save(fallback);
        cacheFood(fallback, externalId);
        createAlias(fallback, source.nameEn(), statistics);
        statistics.foodCreated();
        statistics.ingredientCreated();
        return fallback;
    }

    private void applyIngredientData(
            Food food,
            IngredientKnowledgeImportData record,
            String externalId,
            String name,
            String normalizedName
    ) {
        boolean ownedByDataset = isOwnedByDataset(food, externalId);
        boolean canAdoptIdentity = food.getSourceName() == null && food.getSourceExternalId() == null;
        if (ownedByDataset || canAdoptIdentity) {
            food.setName(name);
            food.setNormalizedName(normalizedName);
            food.setCategory(clean(record.category()));
            food.setSourceName(SOURCE_NAME);
            food.setSourceExternalId(externalId);
            food.setIsActive(true);
        } else if (food.getCategory() == null) {
            food.setCategory(clean(record.category()));
        }
    }

    private void applyDishData(
            Food food,
            DishKnowledgeImportData record,
            String externalId,
            String name,
            String normalizedName
    ) {
        boolean ownedByDataset = isOwnedByDataset(food, externalId);
        boolean canAdoptIdentity = food.getSourceName() == null && food.getSourceExternalId() == null;
        if (ownedByDataset || canAdoptIdentity) {
            food.setName(name);
            food.setNormalizedName(normalizedName);
            food.setCategory(clean(record.category()));
            food.setSourceName(SOURCE_NAME);
            food.setSourceExternalId(externalId);
            food.setIsActive(true);
        } else if (food.getCategory() == null) {
            food.setCategory(clean(record.category()));
        }
    }

    private void createAliases(
            Food food,
            IngredientKnowledgeImportData record,
            DatasetImportStatistics statistics
    ) {
        Map<String, String> aliases = new LinkedHashMap<>();
        collectAlias(aliases, record.nameEn());
        if (record.synonyms() != null) {
            record.synonyms().forEach(alias -> collectAlias(aliases, alias));
        }
        aliases.forEach((normalizedAlias, alias) -> createAlias(
                food,
                alias,
                normalizedAlias,
                statistics
        ));
    }

    private void createAlias(Food food, String alias, DatasetImportStatistics statistics) {
        String normalizedAlias = normalizer.normalize(alias);
        if (normalizedAlias != null) {
            createAlias(food, clean(alias), normalizedAlias, statistics);
        }
    }

    private void createAlias(
            Food food,
            String alias,
            String normalizedAlias,
            DatasetImportStatistics statistics
    ) {
        if (alias == null
                || alias.length() > 255
                || normalizedAlias.equals(food.getNormalizedName())
                || foodAliasRepository.existsByFoodIdAndNormalizedAlias(food.getId(), normalizedAlias)) {
            statistics.aliasSkipped();
            return;
        }
        foodAliasRepository.save(FoodAlias.builder()
                .food(food)
                .alias(alias)
                .normalizedAlias(normalizedAlias)
                .build());
        aliasFoodIds.remove(normalizedAlias);
        statistics.aliasCreated();
    }

    private void collectAlias(Map<String, String> aliases, String alias) {
        String cleaned = clean(alias);
        String normalized = normalizer.normalize(cleaned);
        if (cleaned != null && normalized != null) {
            aliases.putIfAbsent(normalized, cleaned);
        }
    }

    private Food findBySource(String externalId) {
        if (externalId == null) {
            return null;
        }
        SourceKey key = sourceKey(externalId);
        UUID cachedId = sourceFoodIds.get(key);
        if (cachedId != null) {
            return entityManager.getReference(Food.class, cachedId);
        }
        Food food = foodRepository.findBySourceNameAndSourceExternalId(SOURCE_NAME, externalId)
                .orElse(null);
        if (food != null) {
            sourceFoodIds.put(key, food.getId());
        }
        return food;
    }

    private Resolution findByNormalized(String normalizedName, Collection<FoodType> types) {
        if (normalizedName == null) {
            return Resolution.notFound();
        }
        NormalizedKey key = new NormalizedKey(normalizedName, Set.copyOf(types));
        Resolution cached = normalizedFoodIds.get(key);
        if (cached != null) {
            return cached;
        }
        List<Food> matches = foodRepository.findAllByNormalizedNameAndTypeIn(normalizedName, types);
        Resolution resolution = resolutionOf(matches.stream().map(Food::getId).toList());
        if (resolution.found() || resolution.ambiguous()) {
            normalizedFoodIds.put(key, resolution);
        }
        return resolution;
    }

    private Resolution findByAlias(String normalizedAlias, Collection<FoodType> types) {
        if (normalizedAlias == null) {
            return Resolution.notFound();
        }
        Resolution cached = aliasFoodIds.get(normalizedAlias);
        if (cached != null) {
            return cached;
        }
        Set<FoodType> compatibleTypes = Set.copyOf(types);
        List<UUID> matches = foodAliasRepository.findAllByNormalizedAlias(normalizedAlias).stream()
                .map(FoodAlias::getFood)
                .filter(food -> compatibleTypes.contains(food.getType()))
                .map(Food::getId)
                .distinct()
                .toList();
        Resolution resolution = resolutionOf(matches);
        if (resolution.found() || resolution.ambiguous()) {
            aliasFoodIds.put(normalizedAlias, resolution);
        }
        return resolution;
    }

    private Resolution resolutionOf(List<UUID> foodIds) {
        if (foodIds.isEmpty()) {
            return Resolution.notFound();
        }
        if (foodIds.size() > 1) {
            return Resolution.ambiguousResolution();
        }
        return Resolution.found(foodIds.getFirst());
    }

    private Food managedReference(UUID foodId) {
        return foodId == null ? null : entityManager.getReference(Food.class, foodId);
    }

    private void cacheFood(Food food, String externalId) {
        if (externalId != null) {
            sourceFoodIds.put(sourceKey(externalId), food.getId());
        }
        Set<FoodType> types = food.getType() == FoodType.DISH ? DISH_TYPES : INGREDIENT_TYPES;
        NormalizedKey normalizedKey = new NormalizedKey(food.getNormalizedName(), types);
        Resolution existing = normalizedFoodIds.get(normalizedKey);
        if (existing == null || Objects.equals(existing.foodId(), food.getId())) {
            normalizedFoodIds.put(normalizedKey, Resolution.found(food.getId()));
        } else {
            normalizedFoodIds.put(normalizedKey, Resolution.ambiguousResolution());
        }
    }

    private boolean isOwnedByDataset(Food food, String externalId) {
        return SOURCE_NAME.equals(food.getSourceName())
                && externalId.equals(food.getSourceExternalId());
    }

    private String preferredNormalizedName(String sourceNormalizedName, String name) {
        String normalized = normalizer.normalize(sourceNormalizedName);
        return normalized != null ? normalized : normalizer.normalize(name);
    }

    private String reconstructRawText(DishKnowledgeIngredientImportData source) {
        String name = clean(source.nameVi());
        if (name == null) {
            name = clean(source.ingredientId());
        }
        if (name == null) {
            return null;
        }
        List<String> parts = new ArrayList<>(3);
        if (source.quantity() != null) {
            parts.add(source.quantity().stripTrailingZeros().toPlainString());
        }
        String rawUnit = clean(source.unit());
        if (rawUnit != null) {
            parts.add(rawUnit);
        }
        parts.add(name);
        return String.join(" ", parts);
    }

    private boolean isExpectedType(String actualType, String expectedType) {
        String cleaned = clean(actualType);
        return cleaned == null || expectedType.equalsIgnoreCase(cleaned);
    }

    private SourceKey sourceKey(String externalId) {
        return new SourceKey(SOURCE_NAME, externalId);
    }

    private String clean(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.strip();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private record SourceKey(String sourceName, String externalId) {
    }

    private record NormalizedKey(String normalizedName, Set<FoodType> types) {
    }

    private record Resolution(UUID foodId, boolean ambiguous) {
        static Resolution found(UUID foodId) {
            return new Resolution(foodId, false);
        }

        static Resolution notFound() {
            return new Resolution(null, false);
        }

        static Resolution ambiguousResolution() {
            return new Resolution(null, true);
        }

        boolean found() {
            return foodId != null;
        }
    }
}
