package com.nqt.nutelyt_be.model.response;

import java.util.List;

public record EatingOutDraftLocalization(
        String dishName,
        List<Ingredient> ingredients,
        Integer tokenCount) {

    public record Ingredient(String key, String name) {
    }
}
