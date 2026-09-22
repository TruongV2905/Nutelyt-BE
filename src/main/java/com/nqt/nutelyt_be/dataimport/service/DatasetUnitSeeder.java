package com.nqt.nutelyt_be.dataimport.service;

import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.repository.UnitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DatasetUnitSeeder {
    private static final List<UnitDefinition> REQUIRED_UNITS = List.of(
            new UnitDefinition("GRAM", "Gram", "g"),
            new UnitDefinition("KILOGRAM", "Kilogram", "kg"),
            new UnitDefinition("MILLILITER", "Milliliter", "ml"),
            new UnitDefinition("LITER", "Liter", "l"),
            new UnitDefinition("TEASPOON", "Teaspoon", "tsp"),
            new UnitDefinition("TABLESPOON", "Tablespoon", "tbsp"),
            new UnitDefinition("CUP", "Cup", "cup"),
            new UnitDefinition("PIECE", "Piece", "piece"),
            new UnitDefinition("SERVING", "Serving", "serving")
    );

    private final UnitRepository unitRepository;
    private final UnitResolver unitResolver;

    @Transactional
    public void seedMissingUnits() {
        for (UnitDefinition definition : REQUIRED_UNITS) {
            if (unitRepository.findByCode(definition.code()).isEmpty()) {
                unitRepository.save(Unit.builder()
                        .code(definition.code())
                        .name(definition.name())
                        .symbol(definition.symbol())
                        .isActive(true)
                        .build());
            }
        }
        unitRepository.flush();
        unitResolver.clearCache();
    }

    private record UnitDefinition(String code, String name, String symbol) {
    }
}
