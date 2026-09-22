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
}
