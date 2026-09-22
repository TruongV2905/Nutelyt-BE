package com.nqt.nutelyt_be.repository;
import com.nqt.nutelyt_be.entity.FoodAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface FoodAnalysisRepository extends JpaRepository<FoodAnalysis, UUID> {
    Optional<FoodAnalysis> findByIdAndUserId(UUID id, UUID userId);
    Page<FoodAnalysis> findAllByUserIdAndResultSnapshotIsNotNull(UUID userId, Pageable pageable);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from FoodAnalysis a where a.id = :id and a.user.id = :userId")
    Optional<FoodAnalysis> lockOwned(@org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("userId") UUID userId);
}

