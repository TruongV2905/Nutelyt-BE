package com.nqt.nutelyt_be.dataimport.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class FoodNameNormalizer {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    public String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = WHITESPACE.matcher(Normalizer.normalize(value, Normalizer.Form.NFC)
                .strip()
                .toLowerCase(Locale.ROOT))
                .replaceAll(" ");
        return normalized.isEmpty() ? null : normalized;
    }
}
