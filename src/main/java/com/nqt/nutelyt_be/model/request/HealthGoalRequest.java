package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import static lombok.AccessLevel.PRIVATE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = PRIVATE)
public class HealthGoalRequest {
    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Size(max = 50, message = ErrorCode.Key.DATA_INVALID)
    String code;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    String name;

    @Size(max = 500, message = ErrorCode.Key.DATA_INVALID)
    String description;

    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    String iconName;

    @Size(max = 50, message = ErrorCode.Key.DATA_INVALID)
    String iconFamily;

    @PositiveOrZero(message = ErrorCode.Key.DATA_INVALID)
    Integer displayOrder;

    @Size(max = 7, message = ErrorCode.Key.DATA_INVALID)
    String color;

    @Builder.Default
    Boolean isActive = true;
}
