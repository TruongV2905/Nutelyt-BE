package com.nqt.nutelyt_be.model.response;
import java.util.*;
public record UserNutritionContext(String dietCode, String goalCode, Set<String> medicalConditionCodes,
        Set<UUID> allergyIds, Set<AllergyContext> allergies, Set<String> customAllergies, boolean profileAvailable) {
    public record AllergyContext(String code, String name) {}
}
