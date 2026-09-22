package com.nqt.nutelyt_be.model.request;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class AdminRecipeSearchRequest extends RecipeSearchRequest {
    private Boolean isActive;
    private UUID foodId;
}
