package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.EatingContext;

import java.util.List;

/** Meal selectors extracted from chat; catalog services still resolve and validate the data. */
public record ChatMealIntent(Type type, String dishName, List<String> ingredients, EatingContext eatingContext) {
    public enum Type { DISH, BY_INGREDIENTS, RECOMMEND, GENERAL }
}
