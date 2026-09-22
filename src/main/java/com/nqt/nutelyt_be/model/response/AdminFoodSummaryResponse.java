package com.nqt.nutelyt_be.model.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminFoodSummaryResponse extends FoodSummaryResponse {
    private Boolean isActive;
    private Boolean safetyReviewed;
}
