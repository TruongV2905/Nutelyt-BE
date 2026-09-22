package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.FoodAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FoodAliasRepository extends JpaRepository<FoodAlias, UUID> {
    List<FoodAlias> findAllByNormalizedAlias(String normalizedAlias);

    List<FoodAlias> findAllByFoodIdOrderByAliasAsc(UUID foodId);

    boolean existsByFoodIdAndNormalizedAlias(UUID foodId, String normalizedAlias);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query("delete from FoodAlias alias where alias.food.id = :foodId")
    int deleteAllByFoodId(@org.springframework.data.repository.query.Param("foodId") UUID foodId);
}
