package com.nqt.nutelyt_be.dataimport.service;

import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.repository.UnitRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnitResolverTest {
    private final UnitRepository repository = mock(UnitRepository.class);
    private final UnitResolver resolver = new UnitResolver(repository, new FoodNameNormalizer());

    @Test
    void mapsDocumentedVariantsAndCachesCanonicalUnitLookup() {
        Unit gram = Unit.builder().code("GRAM").name("Gram").symbol("g").build();
        when(repository.findByCode("GRAM")).thenReturn(Optional.of(gram));
        DatasetImportStatistics statistics = new DatasetImportStatistics();

        assertSame(gram, resolver.resolve(" gr ", statistics));
        assertSame(gram, resolver.resolve("GRAM", statistics));
        verify(repository, times(1)).findByCode("GRAM");
        assertEquals(0, statistics.getUnknownUnits());
    }

    @Test
    void leavesUnknownUnitNullWithoutFailingImport() {
        DatasetImportStatistics statistics = new DatasetImportStatistics();

        assertNull(resolver.resolve("một nhúm", statistics));
        assertNull(resolver.resolve("một nhúm", statistics));
        assertEquals(2, statistics.getUnknownUnits());
    }
}
