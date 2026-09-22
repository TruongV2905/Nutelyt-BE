package com.nqt.nutelyt_be.model.response;
import java.math.BigDecimal;
import java.util.List;
public record AiDraft(String summary, List<String> suggestions, String followUp,
        List<IngredientChange> changes, Integer tokenCount) {
    public record IngredientChange(String ingredientId, BigDecimal quantity) {}
}

