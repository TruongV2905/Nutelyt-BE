package com.nqt.nutelyt_be.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.constant.Gender;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HealthProfileResponse {
    UUID id;
    String fullName;
    Integer age;
    Gender gender;
    Double heightCm;
    Double weightKg;
    Double bmr;
    Double bmi;
    ActivityLevel activityLevel;
    DietResponse diet;
    HealthGoalResponse healthGoal;
    Set<MedicalConditionResponse> medicalConditions;
    Set<AllergyResponse> allergies;
    Set<String> customAllergies;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}
