package com.nqt.nutelyt_be.dataimport.service;

import org.junit.jupiter.api.Test;

import java.text.Normalizer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FoodNameNormalizerTest {
    private final FoodNameNormalizer normalizer = new FoodNameNormalizer();

    @Test
    void normalizesUnicodeCaseAndWhitespaceWithoutRemovingVietnameseDiacritics() {
        String decomposed = Normalizer.normalize("  BÚN   BÒ\tHUẾ  ", Normalizer.Form.NFD);

        assertEquals("bún bò huế", normalizer.normalize(decomposed));
        assertNull(normalizer.normalize(" \n\t "));
        assertNull(normalizer.normalize(null));
    }
}
