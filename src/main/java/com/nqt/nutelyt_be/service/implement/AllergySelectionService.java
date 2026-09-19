package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.entity.Allergy;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AllergySelectionService {
    private final AllergyRepository allergyRepository;

    public Set<Allergy> resolveActive(Set<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return new LinkedHashSet<>();
        }
        if (ids.stream().anyMatch(java.util.Objects::isNull)) {
            throw new GlobalException(ErrorCode.DATA_INVALID);
        }
        var allergies = allergyRepository.findAllByIdInAndIsActiveTrue(ids);
        if (allergies.size() != ids.size()) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "one or more allergies are invalid or inactive");
        }
        return new LinkedHashSet<>(allergies);
    }

    public Set<String> normalizeCustom(Set<String> names) {
        if (names == null || names.isEmpty()) {
            return new LinkedHashSet<>();
        }
        if (names.size() > 50) {
            throw new GlobalException(ErrorCode.DATA_INVALID);
        }
        var normalized = new LinkedHashMap<String, String>();
        for (String name : names) {
            if (name == null || name.isBlank() || name.length() > 100) {
                throw new GlobalException(ErrorCode.DATA_INVALID);
            }
            String value = name.strip();
            normalized.putIfAbsent(value.toLowerCase(Locale.ROOT), value);
        }
        return new LinkedHashSet<>(normalized.values());
    }
}
