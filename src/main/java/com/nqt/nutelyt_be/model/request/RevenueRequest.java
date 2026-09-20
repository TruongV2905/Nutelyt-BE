package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.RevenuePeriod;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;

@Getter
@Setter
public class RevenueRequest {
    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    private RevenuePeriod period = RevenuePeriod.DAY;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;
}
