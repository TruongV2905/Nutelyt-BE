package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.RecipeIngredient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface RecipeIngredientRepository extends JpaRepository<RecipeIngredient, UUID> {
    @EntityGraph(attributePaths = {"food", "unit"})
    List<RecipeIngredient> findAllByRecipeIdOrderByDisplayOrderAsc(UUID recipeId);

    @EntityGraph(attributePaths = {"food", "unit", "food.allergies", "food.incompatibleDietCodes"})
    List<RecipeIngredient> findAllByRecipeIdInOrderByDisplayOrderAsc(Collection<UUID> recipeIds);

    @Modifying(flushAutomatically = true)
    @Query("delete from RecipeIngredient ingredient where ingredient.recipe.id = :recipeId")
    int deleteAllByRecipeId(@Param("recipeId") UUID recipeId);
}
