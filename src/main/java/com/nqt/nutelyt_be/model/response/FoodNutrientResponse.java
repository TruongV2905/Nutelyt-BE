package com.nqt.nutelyt_be.model.response;

import lombok.Data;
import java.math.BigDecimal;
import java.util.UUID;

@Data
public class FoodNutrientResponse {
    private UUID nutrientId;
    private String code;
    private String name;
    private String unit;
    private BigDecimal amount;
    private BigDecimal basisQuantity;
    private UnitResponse basisUnit;
}
