package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.model.request.AdminFoodRequest;
import com.nqt.nutelyt_be.model.response.AdminFoodResponse;
import com.nqt.nutelyt_be.model.response.AdminFoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.model.response.FoodSummaryResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.BeanMapping;
import org.mapstruct.Builder;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface FoodMapper {
    FoodSummaryResponse toSummary(Food food);

    @Mapping(target = "aliases", ignore = true)
    @Mapping(target = "nutrients", ignore = true)
    FoodDetailResponse toDetail(Food food);

    @BeanMapping(builder = @Builder(disableBuilder = true))
    AdminFoodSummaryResponse toAdminSummary(Food food);

    @BeanMapping(builder = @Builder(disableBuilder = true))
    @Mapping(target = "aliases", ignore = true)
    @Mapping(target = "nutrients", ignore = true)
    @Mapping(target = "allergyIds", ignore = true)
    @Mapping(target = "incompatibleDietCodes", ignore = true)
    AdminFoodResponse toAdminDetail(Food food);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "name", source = "name")
    @Mapping(target = "type", source = "type")
    @Mapping(target = "category", source = "category")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "imageUrl", source = "imageUrl")
    @Mapping(target = "barcode", source = "barcode")
    @Mapping(target = "brand", source = "brand")
    void updateAdmin(AdminFoodRequest request, @MappingTarget Food food);
}
