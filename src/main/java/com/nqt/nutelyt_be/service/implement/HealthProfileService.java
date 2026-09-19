package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.entity.HealthGoal;
import com.nqt.nutelyt_be.entity.HealthProfile;
import com.nqt.nutelyt_be.entity.MedicalCondition;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.HealthProfileMapper;
import com.nqt.nutelyt_be.model.request.HealthProfileRequest;
import com.nqt.nutelyt_be.model.request.ProfileAllergiesRequest;
import com.nqt.nutelyt_be.model.response.HealthProfileResponse;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.repository.HealthGoalRepository;
import com.nqt.nutelyt_be.repository.HealthProfileRepository;
import com.nqt.nutelyt_be.repository.MedicalConditionRepository;
import com.nqt.nutelyt_be.service.interfaces.IHealthProfile;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HealthProfileService implements IHealthProfile {
    HealthProfileRepository healthProfileRepository;
    DietRepository dietRepository;
    HealthGoalRepository healthGoalRepository;
    MedicalConditionRepository medicalConditionRepository;
    AllergySelectionService allergySelectionService;
    HealthProfileMapper healthProfileMapper;

    @Override
    @Transactional(readOnly = true)
    public HealthProfileResponse getCurrent(String subject) {
        return healthProfileMapper.toResponse(findBySubject(subject));
    }

    @Override
    @Transactional
    public HealthProfileResponse updateStatus(String subject, HealthProfileRequest request) {
        HealthProfile profile = findBySubject(subject);
        profile.setHeightCm(request.getHeightCm());
        profile.setWeightKg(request.getWeightKg());
        profile.setActivityLevel(parseActivityLevel(request.getActivityLevel()));
        profile.setDiet(resolveOptionalDiet(request.getDietId()));
        profile.setHealthGoal(requireActiveHealthGoal(request.getHealthGoalId()));
        profile.setMedicalConditions(resolveActiveMedicalConditions(request.getMedicalConditionIds()));
        profile.setAllergies(allergySelectionService.resolveActive(request.getAllergyIds()));
        profile.setCustomAllergies(allergySelectionService.normalizeCustom(request.getCustomAllergies()));
        return saveAndMap(profile);
    }

    @Override
    @Transactional
    public HealthProfileResponse updateDiet(String subject, UUID dietId) {
        HealthProfile profile = findBySubject(subject);
        profile.setDiet(requireActiveDiet(dietId));
        return saveAndMap(profile);
    }

    @Override
    @Transactional
    public HealthProfileResponse removeDiet(String subject) {
        HealthProfile profile = findBySubject(subject);
        profile.setDiet(null);
        return saveAndMap(profile);
    }

    @Override
    @Transactional
    public HealthProfileResponse updateHealthGoal(String subject, UUID healthGoalId) {
        HealthProfile profile = findBySubject(subject);
        profile.setHealthGoal(requireActiveHealthGoal(healthGoalId));
        return saveAndMap(profile);
    }

    @Override
    @Transactional
    public HealthProfileResponse addMedicalCondition(String subject, UUID medicalConditionId) {
        HealthProfile profile = findBySubject(subject);
        boolean alreadyAssigned = profile.getMedicalConditions().stream()
                .anyMatch(condition -> condition.getId().equals(medicalConditionId));
        if (!alreadyAssigned) {
            profile.getMedicalConditions().add(requireActiveMedicalCondition(medicalConditionId));
        }
        return saveAndMap(profile);
    }

    @Override
    @Transactional
    public HealthProfileResponse removeMedicalCondition(String subject, UUID medicalConditionId) {
        HealthProfile profile = findBySubject(subject);
        boolean removed = profile.getMedicalConditions().removeIf(condition -> condition.getId().equals(medicalConditionId));
        if (!removed) {
            throw new GlobalException(ErrorCode.NOT_FOUND, "medical condition is not assigned to this profile");
        }
        return saveAndMap(profile);
    }

    @Override
    @Transactional
    public HealthProfileResponse updateAllergies(String subject, ProfileAllergiesRequest request) {
        HealthProfile profile = findBySubject(subject);
        var allergies = allergySelectionService.resolveActive(request.getAllergyIds());
        var customAllergies = allergySelectionService.normalizeCustom(request.getCustomAllergies());
        profile.getAllergies().clear();
        profile.getAllergies().addAll(allergies);
        profile.getCustomAllergies().clear();
        profile.getCustomAllergies().addAll(customAllergies);
        return saveAndMap(profile);
    }

    private HealthProfile findBySubject(String subject) {
        UUID userId;
        try {
            userId = UUID.fromString(subject);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new GlobalException(ErrorCode.INVALID_TOKEN, "JWT subject is invalid");
        }
        return healthProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "health profile not found"));
    }

    private Diet requireActiveDiet(UUID id) {
        return dietRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> invalidSelection("diet"));
    }

    private Diet resolveOptionalDiet(UUID id) {
        return id == null ? null : requireActiveDiet(id);
    }

    private HealthGoal requireActiveHealthGoal(UUID id) {
        return healthGoalRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> invalidSelection("health goal"));
    }

    private MedicalCondition requireActiveMedicalCondition(UUID id) {
        return medicalConditionRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> invalidSelection("medical condition"));
    }

    private Set<MedicalCondition> resolveActiveMedicalConditions(Set<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<MedicalCondition> conditions = medicalConditionRepository.findAllByIdInAndIsActiveTrue(ids);
        if (conditions.size() != ids.size()) {
            throw invalidSelection("one or more medical conditions");
        }
        return new LinkedHashSet<>(conditions);
    }

    private ActivityLevel parseActivityLevel(String value) {
        return ActivityLevel.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }

    private HealthProfileResponse saveAndMap(HealthProfile profile) {
        return healthProfileMapper.toResponse(healthProfileRepository.saveAndFlush(profile));
    }

    private GlobalException invalidSelection(String name) {
        return new GlobalException(ErrorCode.DATA_INVALID, name + " is invalid or inactive");
    }
}
