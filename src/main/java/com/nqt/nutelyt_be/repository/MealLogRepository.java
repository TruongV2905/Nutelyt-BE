package com.nqt.nutelyt_be.repository;
import com.nqt.nutelyt_be.entity.MealLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface MealLogRepository extends JpaRepository<MealLog, UUID> {
    Optional<MealLog> findByUserIdAndClientRequestId(UUID userId, UUID clientRequestId);
    boolean existsByAnalysisId(UUID analysisId);
    Page<MealLog> findAllByUserId(UUID userId, Pageable pageable);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "analysis")
    List<MealLog> findAllByUserIdAndConsumedAtGreaterThanEqualAndConsumedAtLessThanOrderByConsumedAtAsc(
            UUID userId, java.time.Instant from, java.time.Instant to);

    @org.springframework.data.jpa.repository.Query("""
            select distinct meal.analysis.recipe.id from MealLog meal
            where meal.user.id = :userId and meal.consumedAt >= :from and meal.consumedAt < :to
            and meal.analysis.recipe is not null
            """)
    Set<UUID> findRecentRecipeIds(@org.springframework.data.repository.query.Param("userId") UUID userId,
            @org.springframework.data.repository.query.Param("from") java.time.Instant from,
            @org.springframework.data.repository.query.Param("to") java.time.Instant to);
}
