package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.HealthGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface HealthGoalRepository extends JpaRepository<HealthGoal, UUID> {
    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, UUID id);

    List<HealthGoal> findAllByCodeIn(Collection<String> codes);
}
