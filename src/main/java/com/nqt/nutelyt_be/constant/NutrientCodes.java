package com.nqt.nutelyt_be.constant;

import java.util.Locale;
import java.util.Map;

/**
 * Canonical nutrient codes exposed by nutrition responses.
 *
 * <p>Catalogs and external providers may use aliases. Keep those aliases here so
 * assessment, snapshots and client-facing nutrition maps use one vocabulary.</p>
 */
public final class NutrientCodes {
    private static final Map<String, String> CORE_UNITS = Map.of(
            "ENERGY", "kcal",
            "PROTEIN", "g",
            "CARBOHYDRATE", "g",
            "FAT", "g",
            "SUGAR", "g",
            "SODIUM", "mg",
            "FIBER", "g");

    private static final Map<String, String> ALIASES = Map.of(
            "ENERGY_KCAL", "ENERGY");

    private NutrientCodes() {
    }

    public static Map<String, String> coreUnits() {
        return CORE_UNITS;
    }

    public static String canonical(String code) {
        if (code == null) return null;
        String normalized = code.strip().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return ALIASES.getOrDefault(normalized, normalized);
    }

    public static String standardUnit(String code) {
        return CORE_UNITS.get(canonical(code));
    }
}
