package com.nqt.nutelyt_be.model.response;
import java.math.BigDecimal;
import java.util.List;
import com.nqt.nutelyt_be.constant.DataConfidence;
public record PortionResponse(BigDecimal min, BigDecimal max, String unit,
        DataConfidence confidence, List<String> reasonCodes) {}

