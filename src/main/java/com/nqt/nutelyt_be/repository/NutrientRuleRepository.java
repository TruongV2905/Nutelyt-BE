package com.nqt.nutelyt_be.repository;
import com.nqt.nutelyt_be.entity.NutrientRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.UUID;
import java.util.List;

public interface NutrientRuleRepository extends JpaRepository<NutrientRule, UUID> {
    boolean existsByCode(String code);
    boolean existsByCodeAndIdNot(String code, UUID id);
    @EntityGraph(attributePaths = {"conditionCodes", "goalCodes"})
    List<NutrientRule> findAllByOrderByCodeAsc();
}
