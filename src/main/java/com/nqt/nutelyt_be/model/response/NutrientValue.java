package com.nqt.nutelyt_be.model.response;
import com.nqt.nutelyt_be.constant.DataConfidence;
import java.math.BigDecimal;
public record NutrientValue(String unit, BigDecimal amount, DataConfidence confidence) {}

