package com.nqt.nutelyt_be.specification;

import com.nqt.nutelyt_be.constant.RecipeSourceType;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeSearchRequest;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class RecipeSpecification {
    private static final Set<RecipeSourceType> PUBLIC_SOURCES =
            Set.of(RecipeSourceType.DATASET, RecipeSourceType.ADMIN);

    private RecipeSpecification() {
    }

    public static Specification<Recipe> publicCatalog(
            RecipeSearchRequest request,
            String normalizedSearch,
            UUID foodId
    ) {
        return catalog(request, normalizedSearch, foodId, true, true);
    }

    public static Specification<Recipe> adminCatalog(AdminRecipeSearchRequest request, String normalizedSearch) {
        return catalog(request, normalizedSearch, request.getFoodId(), request.getIsActive(), false);
    }

    private static Specification<Recipe> catalog(
            RecipeSearchRequest request,
            String normalizedSearch,
            UUID foodId,
            Boolean isActive,
            boolean activeFoodOnly
    ) {
        return (root, query, criteriaBuilder) -> {
            ArrayList<Predicate> predicates = new ArrayList<>();
            if (isActive != null) {
                predicates.add(criteriaBuilder.equal(root.get("isActive"), isActive));
            }
            if (activeFoodOnly) {
                predicates.add(criteriaBuilder.isTrue(root.get("food").get("isActive")));
            }
            predicates.add(criteriaBuilder.isNull(root.get("owner")));
            predicates.add(root.get("sourceType").in(PUBLIC_SOURCES));

            if (foodId != null) {
                predicates.add(criteriaBuilder.equal(root.get("food").get("id"), foodId));
            }
            if (hasText(request.getCategory())) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("food").get("category")),
                        request.getCategory().strip().toLowerCase(Locale.ROOT)
                ));
            }
            if (hasText(request.getSearch())) {
                String rawPattern = likePattern(request.getSearch());
                String normalizedPattern = likePattern(normalizedSearch);
                Subquery<Integer> ingredientQuery = query.subquery(Integer.class);
                Root<RecipeIngredient> ingredient = ingredientQuery.from(RecipeIngredient.class);
                Join<RecipeIngredient, Food> ingredientFood = ingredient.join("food", JoinType.LEFT);
                ingredientQuery.select(criteriaBuilder.literal(1));
                ingredientQuery.where(
                        criteriaBuilder.equal(ingredient.get("recipe"), root),
                        criteriaBuilder.or(
                                criteriaBuilder.like(
                                        criteriaBuilder.lower(ingredient.get("rawText")),
                                        rawPattern,
                                        '!'
                                ),
                                criteriaBuilder.like(
                                        criteriaBuilder.lower(ingredientFood.get("name")),
                                        rawPattern,
                                        '!'
                                ),
                                criteriaBuilder.like(
                                        criteriaBuilder.lower(ingredientFood.get("normalizedName")),
                                        normalizedPattern,
                                        '!'
                                )
                        )
                );

                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), rawPattern, '!'),
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.get("food").get("name")),
                                rawPattern,
                                '!'
                        ),
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.get("food").get("normalizedName")),
                                normalizedPattern,
                                '!'
                        ),
                        criteriaBuilder.exists(ingredientQuery)
                ));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Set<RecipeSourceType> publicSources() {
        return PUBLIC_SOURCES;
    }

    /** Resolving a dish must not match an unrelated recipe merely containing that ingredient. */
    public static Specification<Recipe> dishName(String name, String normalizedName, boolean exact) {
        return publicCatalog(new RecipeSearchRequest(), null, null).and((root, query, cb) -> {
            String raw = name.strip().toLowerCase(Locale.ROOT);
            String normalized = normalizedName.strip().toLowerCase(Locale.ROOT);
            Subquery<Integer> aliases = query.subquery(Integer.class);
            Root<com.nqt.nutelyt_be.entity.FoodAlias> alias = aliases.from(com.nqt.nutelyt_be.entity.FoodAlias.class);
            aliases.select(cb.literal(1)).where(cb.equal(alias.get("food"), root.get("food")),
                    exact ? cb.equal(cb.lower(alias.get("normalizedAlias")), normalized)
                            : cb.like(cb.lower(alias.get("normalizedAlias")), likePattern(normalized), '!'));
            if (exact) return cb.or(cb.equal(cb.lower(root.get("name")), raw),
                    cb.equal(cb.lower(root.get("food").get("name")), raw),
                    cb.equal(cb.lower(root.get("food").get("normalizedName")), normalized), cb.exists(aliases));
            return cb.or(cb.like(cb.lower(root.get("name")), likePattern(raw), '!'),
                    cb.like(cb.lower(root.get("food").get("name")), likePattern(raw), '!'),
                    cb.like(cb.lower(root.get("food").get("normalizedName")), likePattern(normalized), '!'), cb.exists(aliases));
        });
    }

    public static Specification<Recipe> containsAnyIngredient(java.util.Set<UUID> foodIds) {
        return (root, query, cb) -> {
            Subquery<Integer> matches = query.subquery(Integer.class);
            Root<RecipeIngredient> ingredient = matches.from(RecipeIngredient.class);
            matches.select(cb.literal(1)).where(cb.equal(ingredient.get("recipe"), root),
                    ingredient.get("food").get("id").in(foodIds),
                    cb.or(cb.isNull(ingredient.get("quantity")), cb.greaterThan(ingredient.get("quantity"), java.math.BigDecimal.ZERO)));
            return cb.exists(matches);
        };
    }

    private static String likePattern(String value) {
        String escaped = value.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
