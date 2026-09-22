package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.RecipeStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface RecipeStepRepository extends JpaRepository<RecipeStep, UUID> {
    List<RecipeStep> findAllByRecipeIdOrderByStepNumberAsc(UUID recipeId);
}
