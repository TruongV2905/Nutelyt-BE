package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public abstract class CatalogItemRequest {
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

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = ErrorCode.Key.INVALID_FORMAT)
    String color;

    @Builder.Default
    Boolean isActive = true;
}
