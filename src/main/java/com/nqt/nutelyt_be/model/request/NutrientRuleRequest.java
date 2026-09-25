package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.NutrientComparison;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.util.*;

@Data
public class NutrientRuleRequest {
    @NotBlank(message = ErrorCode.Key.DATA_INVALID)
    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    @Pattern(regexp = "[A-Z][A-Z0-9_]*", message = ErrorCode.Key.DATA_INVALID)
    private String code;
    @NotBlank(message = ErrorCode.Key.DATA_INVALID)
    @Size(max = 50, message = ErrorCode.Key.DATA_INVALID)
    @Pattern(regexp = "[A-Z][A-Z0-9_]*", message = ErrorCode.Key.DATA_INVALID)
    private String nutrientCode;
    @NotBlank(message = ErrorCode.Key.DATA_INVALID)
    @Size(max = 20, message = ErrorCode.Key.DATA_INVALID)
    private String unit;
    @NotBlank(message = ErrorCode.Key.DATA_INVALID)
    @Size(max = 1000, message = ErrorCode.Key.DATA_INVALID)
    private String reference;
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    private NutrientComparison comparison = NutrientComparison.ABOVE;
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    @DecimalMin(value = "0", message = ErrorCode.Key.DATA_INVALID)
    @Digits(integer = 15, fraction = 4, message = ErrorCode.Key.DATA_INVALID)
    private BigDecimal referencePerMeal;
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    private Set<@NotBlank(message = ErrorCode.Key.DATA_INVALID) @Size(max = 50, message = ErrorCode.Key.DATA_INVALID)
            @Pattern(regexp = "[A-Z][A-Z0-9_]*", message = ErrorCode.Key.DATA_INVALID) String> conditionCodes = new LinkedHashSet<>();
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    private Set<@NotBlank(message = ErrorCode.Key.DATA_INVALID) @Size(max = 50, message = ErrorCode.Key.DATA_INVALID)
            @Pattern(regexp = "[A-Z][A-Z0-9_]*", message = ErrorCode.Key.DATA_INVALID) String> goalCodes = new LinkedHashSet<>();
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    @Min(value = 0, message = ErrorCode.Key.DATA_INVALID)
    @Max(value = 100, message = ErrorCode.Key.DATA_INVALID)
    private Integer penalty = 15;
}
