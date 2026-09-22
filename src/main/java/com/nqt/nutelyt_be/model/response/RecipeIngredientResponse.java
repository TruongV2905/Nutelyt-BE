package com.nqt.nutelyt_be.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nqt.nutelyt_be.constant.IngredientRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecipeIngredientResponse {
    private UUID id;
    private Boolean optional;
    private FoodSummaryResponse food;
    private String rawText;
    private BigDecimal quantity;
    private UnitResponse unit;
    private IngredientRole role;
    private String note;
    private Integer displayOrder;
}
