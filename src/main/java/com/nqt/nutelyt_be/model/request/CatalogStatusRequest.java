package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CatalogStatusRequest {
    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    Boolean isActive;
}
