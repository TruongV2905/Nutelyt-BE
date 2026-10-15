package com.nqt.nutelyt_be.model.request;
import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class DashboardRequest {
    @Min(value = 1, message = ErrorCode.Key.DATA_INVALID)
    @Max(value = 31, message = ErrorCode.Key.DATA_INVALID)
    private int days = 7;
}

