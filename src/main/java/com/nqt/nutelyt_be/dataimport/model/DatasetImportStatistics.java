package com.nqt.nutelyt_be.dataimport.model;

import lombok.Getter;

@Getter
public class DatasetImportStatistics {
    private long foodsCreated;
    private long foodsReused;
    private long ingredientsCreated;
    private long dishesCreated;
    private long aliasesCreated;
    private long aliasesSkipped;
    private long recipesCreated;
    private long recipesReusedOrUpdated;
    private long recipeIngredientsCreated;
    private long unknownUnits;
    private long ambiguousMatches;
    private long unresolvedIngredients;
    private long recordsSkipped;
    private long errors;

    public void foodCreated() {
        foodsCreated++;
    }

    public void foodReused() {
        foodsReused++;
    }

    public void ingredientCreated() {
        ingredientsCreated++;
    }

    public void dishCreated() {
        dishesCreated++;
    }

    public void aliasCreated() {
        aliasesCreated++;
    }

    public void aliasSkipped() {
        aliasesSkipped++;
    }

    public void recipeCreated() {
        recipesCreated++;
    }

    public void recipeReusedOrUpdated() {
        recipesReusedOrUpdated++;
    }

    public void recipeIngredientsCreated(long count) {
        recipeIngredientsCreated += count;
    }

    public void unknownUnit() {
        unknownUnits++;
    }

    public void ambiguousMatch() {
        ambiguousMatches++;
    }

    public void unresolvedIngredient() {
        unresolvedIngredients++;
    }

    public void recordSkipped() {
        recordsSkipped++;
    }

    public void error() {
        errors++;
    }

    @Override
    public String toString() {
        return "foodsCreated=" + foodsCreated
                + ", foodsReused=" + foodsReused
                + ", ingredientsCreated=" + ingredientsCreated
                + ", dishesCreated=" + dishesCreated
                + ", aliasesCreated=" + aliasesCreated
                + ", aliasesSkipped=" + aliasesSkipped
                + ", recipesCreated=" + recipesCreated
                + ", recipesReusedOrUpdated=" + recipesReusedOrUpdated
                + ", recipeIngredientsCreated=" + recipeIngredientsCreated
                + ", unknownUnits=" + unknownUnits
                + ", ambiguousMatches=" + ambiguousMatches
                + ", unresolvedIngredients=" + unresolvedIngredients
                + ", recordsSkipped=" + recordsSkipped
                + ", errors=" + errors;
    }
}
