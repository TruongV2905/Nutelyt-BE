package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nqt.nutelyt_be.constant.Gender;
import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.validator.EnumValidator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RegisterRequest {

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    String fullName;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Email(message = ErrorCode.Key.DATA_INVALID)
    String email;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Size(min = 8, message = ErrorCode.Key.DATA_INVALID)
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]+$",
            message = ErrorCode.Key.INVALID_FORMAT)
    String password;


    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    @Past(message = ErrorCode.Key.DATA_INVALID)
    LocalDate dateOfBirth;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @EnumValidator(enumClass = Gender.class)
    String gender;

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


    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Pattern(
            regexp = "^(0|\\+84)[0-9]{9,10}$",
            message = ErrorCode.Key.INVALID_FORMAT
    )
    String phone;
}
