package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.validator.EnumValidator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class HealthProfileRequest {
    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    @Positive(message = ErrorCode.Key.DATA_INVALID)
    Double heightCm;

    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    @Positive(message = ErrorCode.Key.DATA_INVALID)
    Double weightKg;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @EnumValidator(enumClass = ActivityLevel.class)
    String activityLevel;

    UUID dietId;

    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    UUID healthGoalId;

    @Builder.Default
    Set<UUID> medicalConditionIds = new LinkedHashSet<>();
}
