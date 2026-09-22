package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.FoodNutrient;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface FoodNutrientRepository extends JpaRepository<FoodNutrient, UUID> {
    @EntityGraph(attributePaths = {"nutrient", "basisUnit"})
    List<FoodNutrient> findAllByFoodIdOrderByNutrientCodeAsc(UUID foodId);

    @EntityGraph(attributePaths = {"food", "nutrient", "basisUnit"})
    List<FoodNutrient> findAllByFoodIdInAndFoodIsActiveTrueAndNutrientIsActiveTrueOrderByNutrientCodeAsc(
            Collection<UUID> foodIds);
}
