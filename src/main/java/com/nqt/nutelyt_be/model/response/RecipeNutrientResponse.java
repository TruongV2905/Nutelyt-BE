package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.DataConfidence;
import lombok.Data;
import java.math.BigDecimal;
import java.util.UUID;

@Data
public class RecipeNutrientResponse {
    private UUID nutrientId;
    private String code;
    private String name;
    private String unit;
    private BigDecimal totalAmount;
    private BigDecimal perServingAmount;
    private DataConfidence confidence;
}
