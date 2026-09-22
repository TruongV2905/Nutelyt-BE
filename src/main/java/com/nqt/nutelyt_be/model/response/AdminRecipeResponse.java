package com.nqt.nutelyt_be.model.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminRecipeResponse extends RecipeDetailResponse {
    private Boolean isActive;
    private String sourceName;
    private String sourceExternalId;
}
