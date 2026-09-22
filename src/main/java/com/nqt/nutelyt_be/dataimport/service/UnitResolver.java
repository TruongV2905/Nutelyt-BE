package com.nqt.nutelyt_be.dataimport.service;

import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.repository.UnitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
@Slf4j
public class UnitResolver {
    private static final Map<String, String> UNIT_CODES = Map.ofEntries(
            Map.entry("g", "GRAM"),
            Map.entry("gr", "GRAM"),
            Map.entry("gram", "GRAM"),
            Map.entry("gam", "GRAM"),
            Map.entry("kg", "KILOGRAM"),
            Map.entry("kilogram", "KILOGRAM"),
            Map.entry("ml", "MILLILITER"),
            Map.entry("milliliter", "MILLILITER"),
            Map.entry("l", "LITER"),
            Map.entry("liter", "LITER"),
            Map.entry("lit", "LITER"),
            Map.entry("tsp", "TEASPOON"),
            Map.entry("teaspoon", "TEASPOON"),
            Map.entry("muỗng cà phê", "TEASPOON"),
            Map.entry("thìa cà phê", "TEASPOON"),
            Map.entry("tbsp", "TABLESPOON"),
            Map.entry("tablespoon", "TABLESPOON"),
            Map.entry("muỗng canh", "TABLESPOON"),
            Map.entry("thìa canh", "TABLESPOON"),
            Map.entry("cup", "CUP"),
            Map.entry("chén", "CUP"),
            Map.entry("cốc", "CUP"),
            Map.entry("piece", "PIECE"),
            Map.entry("cái", "PIECE"),
            Map.entry("quả", "PIECE"),
            Map.entry("trái", "PIECE"),
            Map.entry("củ", "PIECE"),
            Map.entry("con", "PIECE"),
            Map.entry("viên", "PIECE"),
            Map.entry("serving", "SERVING"),
            Map.entry("phần", "SERVING")
    );

    private final UnitRepository unitRepository;
    private final FoodNameNormalizer normalizer;
    private final Map<String, Optional<Unit>> unitCache = new ConcurrentHashMap<>();
    private final Set<String> loggedUnknownUnits = ConcurrentHashMap.newKeySet();

    public Unit resolve(String rawUnit, DatasetImportStatistics statistics) {
        String normalized = normalizer.normalize(rawUnit);
        if (normalized == null) {
            return null;
        }
        String code = UNIT_CODES.get(normalized);
        if (code == null) {
            recordUnknown(rawUnit, normalized, statistics);
            return null;
        }

        Optional<Unit> unit = unitCache.computeIfAbsent(code, unitRepository::findByCode);
        if (unit.isEmpty()) {
            recordUnknown(rawUnit, normalized, statistics);
            return null;
        }
        return unit.get();
    }

    public void clearCache() {
        unitCache.clear();
        loggedUnknownUnits.clear();
    }

    private void recordUnknown(String rawUnit, String normalized, DatasetImportStatistics statistics) {
        statistics.unknownUnit();
        if (loggedUnknownUnits.add(normalized)) {
            log.warn("Dataset unit is unknown and will be stored as null: rawUnit={}", rawUnit);
        }
    }
}
