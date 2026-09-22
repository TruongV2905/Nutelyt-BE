package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.FoodType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
public class AdminFoodRequest {
    @NotBlank(message = ErrorCode.Key.DATA_INVALID)
    @Size(max = 255, message = ErrorCode.Key.DATA_INVALID)
    private String name;

    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    private FoodType type;

    @Size(max = 150, message = ErrorCode.Key.DATA_INVALID)
    private String category;

    @Size(max = 2000, message = ErrorCode.Key.DATA_INVALID)
    private String description;

    @Size(max = 1000, message = ErrorCode.Key.DATA_INVALID)
    private String imageUrl;

    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    private String barcode;

    @Size(max = 255, message = ErrorCode.Key.DATA_INVALID)
    private String brand;

    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    private List<@NotBlank(message = ErrorCode.Key.DATA_INVALID)
            @Size(max = 255, message = ErrorCode.Key.DATA_INVALID) String> aliases;

    private Boolean safetyReviewed;

    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    private Set<@NotNull(message = ErrorCode.Key.DATA_INVALID) UUID> allergyIds;

    @Size(max = 100, message = ErrorCode.Key.DATA_INVALID)
    private Set<@NotBlank(message = ErrorCode.Key.DATA_INVALID)
            @Size(max = 50, message = ErrorCode.Key.DATA_INVALID) String> incompatibleDietCodes;

    private Boolean isActive;
}
