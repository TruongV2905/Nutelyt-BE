package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.model.response.FoodSummaryResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FoodMapper {
    FoodSummaryResponse toSummary(Food food);

    @Mapping(target = "aliases", ignore = true)
    @Mapping(target = "nutrients", ignore = true)
    FoodDetailResponse toDetail(Food food);
}
