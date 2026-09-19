package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProfileAllergiesRequest {
    @Schema(
            description = "Optional active allergy IDs. Omit, use null or [] for no allergies",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    Set<@NotNull(message = ErrorCode.Key.DATA_INVALID) UUID> allergyIds = new LinkedHashSet<>();

    @Size(max = 50, message = ErrorCode.Key.DATA_INVALID)
    @Schema(
            description = "Optional private allergy names. Omit, use null or [] for no custom allergies",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    Set<@NotBlank(message = ErrorCode.Key.DATA_INVALID)
            @Size(max = 100, message = ErrorCode.Key.DATA_INVALID) String> customAllergies = new LinkedHashSet<>();
}
