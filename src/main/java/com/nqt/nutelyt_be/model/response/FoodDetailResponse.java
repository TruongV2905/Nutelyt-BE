package com.nqt.nutelyt_be.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nqt.nutelyt_be.constant.FoodType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FoodDetailResponse {
    private UUID id;
    private String name;
    private String normalizedName;
    private FoodType type;
    private String category;
    private String description;
    private String imageUrl;
    private String barcode;
    private String brand;
    private List<String> aliases;
    private List<FoodNutrientResponse> nutrients;
    private Instant createdAt;
    private Instant updatedAt;
}
