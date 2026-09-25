package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.NutrientComparison;
import lombok.Data;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

@Data
public class NutrientRuleResponse {
    private UUID id;
    private String code;
    private String nutrientCode;
    private String unit;
    private NutrientComparison comparison;
    private BigDecimal referencePerMeal;
    private Set<String> conditionCodes;
    private Set<String> goalCodes;
    private Integer penalty;
    private String reference;
}
