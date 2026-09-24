package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.Nutrient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NutrientRepository extends JpaRepository<Nutrient, UUID> {
    boolean existsByCode(String code);
    List<Nutrient> findAllByCodeIn(List<String> codes);
    List<Nutrient> findAllByIsActiveTrueOrderByCodeAsc();
}
