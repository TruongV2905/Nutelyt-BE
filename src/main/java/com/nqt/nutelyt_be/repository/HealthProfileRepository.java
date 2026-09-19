package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.HealthProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface HealthProfileRepository extends JpaRepository<HealthProfile, UUID> {
    @EntityGraph(attributePaths = {"diet", "healthGoal", "medicalConditions"})
    Optional<HealthProfile> findByUserId(UUID userId);

    boolean existsByAllergiesId(UUID allergyId);

    boolean existsByDietId(UUID dietId);

    boolean existsByHealthGoalId(UUID healthGoalId);

    boolean existsByMedicalConditionsId(UUID medicalConditionId);
}
