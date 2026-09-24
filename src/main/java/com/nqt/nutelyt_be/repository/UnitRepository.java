package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UnitRepository extends JpaRepository<Unit, UUID> {
    Optional<Unit> findByCode(String code);

    java.util.List<Unit> findAllByCodeIn(java.util.List<String> codes);

    java.util.List<Unit> findAllByIsActiveTrueOrderByCodeAsc();
}
