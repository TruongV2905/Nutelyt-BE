package com.nqt.nutelyt_be.model.request;
import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class HistoryRequest {
    @Min(value = 0, message = ErrorCode.Key.DATA_INVALID)
    private int page = 0;
    @Min(value = 1, message = ErrorCode.Key.DATA_INVALID)
    @Max(value = 100, message = ErrorCode.Key.DATA_INVALID)
    private int size = 20;
}

