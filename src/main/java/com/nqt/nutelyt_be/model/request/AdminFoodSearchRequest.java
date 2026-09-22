package com.nqt.nutelyt_be.model.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminFoodSearchRequest extends FoodSearchRequest {
    private Boolean isActive;
}
