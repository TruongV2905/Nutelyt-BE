package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import com.nqt.nutelyt_be.model.request.ProfileAllergiesRequest;
import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.entity.HealthGoal;
import com.nqt.nutelyt_be.entity.HealthProfile;
import com.nqt.nutelyt_be.entity.MedicalCondition;
import com.nqt.nutelyt_be.mapper.HealthProfileMapper;
import com.nqt.nutelyt_be.model.request.HealthProfileRequest;
import com.nqt.nutelyt_be.model.response.HealthProfileResponse;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.repository.HealthGoalRepository;
import com.nqt.nutelyt_be.repository.HealthProfileRepository;
import com.nqt.nutelyt_be.repository.MedicalConditionRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HealthProfileServiceTest {
    private final HealthProfileRepository healthProfileRepository = mock(HealthProfileRepository.class);
    private final DietRepository dietRepository = mock(DietRepository.class);
    private final HealthGoalRepository healthGoalRepository = mock(HealthGoalRepository.class);
    private final MedicalConditionRepository medicalConditionRepository = mock(MedicalConditionRepository.class);
    private final HealthProfileMapper healthProfileMapper = mock(HealthProfileMapper.class);
    private final HealthProfileService service = new HealthProfileService(
            healthProfileRepository,
            dietRepository,
            healthGoalRepository,
            medicalConditionRepository,
            new AllergySelectionService(mock(AllergyRepository.class)),
            healthProfileMapper
    );

    @Test
    void replacesAndClearsOnlyCurrentUsersAllergies() {
        UUID userId = UUID.randomUUID();
        HealthProfile profile = HealthProfile.builder().build();
        profile.getCustomAllergies().add("Old allergy");
        when(healthProfileRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(healthProfileRepository.saveAndFlush(profile)).thenReturn(profile);
        var request = new ProfileAllergiesRequest();
        request.setCustomAllergies(new java.util.LinkedHashSet<>(List.of(" Pollen ", "pollen")));

        service.updateAllergies(userId.toString(), request);
        assertEquals(Set.of("Pollen"), profile.getCustomAllergies());

        service.updateAllergies(userId.toString(), new ProfileAllergiesRequest());
        assertEquals(Set.of(), profile.getCustomAllergies());
        assertEquals(Set.of(), profile.getAllergies());
    }

    @Test
    void updatesAllHealthStatusSelectionsAtomically() {
        UUID userId = UUID.randomUUID();
        UUID dietId = UUID.randomUUID();
        UUID healthGoalId = UUID.randomUUID();
        UUID conditionId = UUID.randomUUID();
        HealthProfile profile = HealthProfile.builder().build();
        Diet diet = Diet.builder().id(dietId).isActive(true).build();
        HealthGoal healthGoal = HealthGoal.builder().id(healthGoalId).isActive(true).build();
        MedicalCondition condition = MedicalCondition.builder().id(conditionId).isActive(true).build();
        HealthProfileResponse mappedResponse = new HealthProfileResponse();
        HealthProfileRequest request = HealthProfileRequest.builder()
                .heightCm(175.0)
                .weightKg(70.0)
                .activityLevel("active")
                .dietId(dietId)
                .healthGoalId(healthGoalId)
                .medicalConditionIds(Set.of(conditionId))
                .build();

        when(healthProfileRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(dietRepository.findByIdAndIsActiveTrue(dietId)).thenReturn(Optional.of(diet));
        when(healthGoalRepository.findByIdAndIsActiveTrue(healthGoalId)).thenReturn(Optional.of(healthGoal));
        when(medicalConditionRepository.findAllByIdInAndIsActiveTrue(Set.of(conditionId)))
                .thenReturn(List.of(condition));
        when(healthProfileRepository.saveAndFlush(profile)).thenReturn(profile);
        when(healthProfileMapper.toResponse(profile)).thenReturn(mappedResponse);

        HealthProfileResponse response = service.updateStatus(userId.toString(), request);

        assertSame(mappedResponse, response);
        assertEquals(175.0, profile.getHeightCm());
        assertEquals(70.0, profile.getWeightKg());
        assertEquals(ActivityLevel.ACTIVE, profile.getActivityLevel());
        assertSame(diet, profile.getDiet());
        assertSame(healthGoal, profile.getHealthGoal());
        assertEquals(Set.of(condition), profile.getMedicalConditions());
        verify(healthProfileRepository).saveAndFlush(profile);
    }

    @Test
    void updateStatusAllowsOptionalSelectionsToBeCleared() {
        UUID userId = UUID.randomUUID();
        UUID healthGoalId = UUID.randomUUID();
        Diet existingDiet = Diet.builder().id(UUID.randomUUID()).build();
        MedicalCondition existingCondition = MedicalCondition.builder().id(UUID.randomUUID()).build();
        HealthProfile profile = HealthProfile.builder()
                .diet(existingDiet)
                .medicalConditions(new java.util.LinkedHashSet<>(Set.of(existingCondition)))
                .build();
        HealthGoal healthGoal = HealthGoal.builder().id(healthGoalId).isActive(true).build();
        HealthProfileRequest request = HealthProfileRequest.builder()
                .heightCm(175.0)
                .weightKg(70.0)
                .activityLevel("active")
                .healthGoalId(healthGoalId)
                .build();

        when(healthProfileRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(healthGoalRepository.findByIdAndIsActiveTrue(healthGoalId)).thenReturn(Optional.of(healthGoal));
        when(healthProfileRepository.saveAndFlush(profile)).thenReturn(profile);

        service.updateStatus(userId.toString(), request);

        assertNull(profile.getDiet());
        assertEquals(Set.of(), profile.getMedicalConditions());
        assertEquals(Set.of(), profile.getAllergies());
        assertEquals(Set.of(), profile.getCustomAllergies());
    }
}
