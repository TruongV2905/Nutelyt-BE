package com.nqt.nutelyt_be.model.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminRecipeSummaryResponse extends RecipeSummaryResponse {
    private Boolean isActive;
}
