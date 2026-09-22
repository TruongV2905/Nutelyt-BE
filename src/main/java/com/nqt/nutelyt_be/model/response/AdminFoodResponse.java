package com.nqt.nutelyt_be.model.response;

import lombok.Getter;
import lombok.Setter;

import java.util.Set;
import java.util.UUID;

@Getter
@Setter
public class AdminFoodResponse extends FoodDetailResponse {
    private Boolean isActive;
    private Boolean safetyReviewed;
    private Set<UUID> allergyIds;
    private Set<String> incompatibleDietCodes;
    private String sourceName;
    private String sourceExternalId;
}
