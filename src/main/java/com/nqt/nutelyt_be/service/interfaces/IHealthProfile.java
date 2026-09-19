package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.HealthProfileRequest;
import com.nqt.nutelyt_be.model.request.ProfileAllergiesRequest;
import com.nqt.nutelyt_be.model.response.HealthProfileResponse;

import java.util.UUID;

public interface IHealthProfile {
    HealthProfileResponse updateAllergies(String subject, ProfileAllergiesRequest request);

    HealthProfileResponse getCurrent(String subject);

    HealthProfileResponse updateStatus(String subject, HealthProfileRequest request);

    HealthProfileResponse updateDiet(String subject, UUID dietId);

    HealthProfileResponse removeDiet(String subject);

    HealthProfileResponse updateHealthGoal(String subject, UUID healthGoalId);

    HealthProfileResponse addMedicalCondition(String subject, UUID medicalConditionId);

    HealthProfileResponse removeMedicalCondition(String subject, UUID medicalConditionId);
}
