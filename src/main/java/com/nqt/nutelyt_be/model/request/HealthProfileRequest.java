package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.constant.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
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


    @Builder.Default
    @Schema(
            description = "Optional active allergy IDs. Omit, use null or [] for no allergies",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    Set<@NotNull(message = ErrorCode.Key.DATA_INVALID) UUID> allergyIds = new LinkedHashSet<>();

    @jakarta.validation.constraints.Size(max = 50, message = ErrorCode.Key.DATA_INVALID)
    @Builder.Default
    @Schema(
            description = "Optional private allergy names. Omit, use null or [] for no custom allergies",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    Set<@NotBlank(message = ErrorCode.Key.DATA_INVALID)
            @jakarta.validation.constraints.Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
            String> customAllergies = new LinkedHashSet<>();

    UUID dietId;

    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    UUID healthGoalId;

    @Builder.Default
    Set<UUID> medicalConditionIds = new LinkedHashSet<>();
}
