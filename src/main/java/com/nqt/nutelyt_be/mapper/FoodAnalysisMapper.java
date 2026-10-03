package com.nqt.nutelyt_be.mapper;
import com.nqt.nutelyt_be.entity.FoodAnalysis;
import com.nqt.nutelyt_be.model.response.FoodAnalysisResponse;
import org.mapstruct.*;
@Mapper(componentModel = "spring")
public interface FoodAnalysisMapper {
    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "createdAt", source = "entity.createdAt")
    @Mapping(target = "recipe", source = "snapshot.recipe")
    @Mapping(target = "eatingContext", source = "snapshot.eatingContext")
    @Mapping(target = "source", source = "snapshot.source")
    FoodAnalysisResponse toResponse(FoodAnalysis entity, FoodAnalysisResponse snapshot);
}
