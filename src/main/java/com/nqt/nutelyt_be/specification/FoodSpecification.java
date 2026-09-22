package com.nqt.nutelyt_be.specification;

import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.FoodAlias;
import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodSearchRequest;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Locale;

public final class FoodSpecification {
    private FoodSpecification() {
    }

    public static Specification<Food> activeCatalog(FoodSearchRequest request, String normalizedSearch) {
        return catalog(request, normalizedSearch, Boolean.TRUE);
    }

    public static Specification<Food> adminCatalog(AdminFoodSearchRequest request, String normalizedSearch) {
        return catalog(request, normalizedSearch, request.getIsActive());
    }

    private static Specification<Food> catalog(FoodSearchRequest request, String normalizedSearch, Boolean isActive) {
        return (root, query, criteriaBuilder) -> {
            ArrayList<Predicate> predicates = new ArrayList<>();
            if (isActive != null) {
                predicates.add(criteriaBuilder.equal(root.get("isActive"), isActive));
            }

            if (request.getType() != null) {
                predicates.add(criteriaBuilder.equal(root.get("type"), request.getType()));
            }
            if (hasText(request.getCategory())) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("category")),
                        request.getCategory().strip().toLowerCase(Locale.ROOT)
                ));
            }
            if (hasText(request.getSearch())) {
                String rawPattern = likePattern(request.getSearch());
                String normalizedPattern = likePattern(normalizedSearch);
                Subquery<Integer> aliasQuery = query.subquery(Integer.class);
                Root<FoodAlias> alias = aliasQuery.from(FoodAlias.class);
                aliasQuery.select(criteriaBuilder.literal(1));
                aliasQuery.where(
                        criteriaBuilder.equal(alias.get("food"), root),
                        criteriaBuilder.like(
                                criteriaBuilder.lower(alias.get("normalizedAlias")),
                                normalizedPattern,
                                '!'
                        )
                );

                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), rawPattern, '!'),
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.get("normalizedName")),
                                normalizedPattern,
                                '!'
                        ),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("brand")), rawPattern, '!'),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("barcode")), rawPattern, '!'),
                        criteriaBuilder.exists(aliasQuery)
                ));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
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
