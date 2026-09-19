package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ExcelImportRequest {
    @Schema(description = "Sheet position starting at 1; defaults to the first sheet", defaultValue = "1", minimum = "1")
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    @Min(value = 1, message = ErrorCode.Key.DATA_INVALID)
    private Integer sheetNumber = 1;
}
