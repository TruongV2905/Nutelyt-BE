package com.nqt.nutelyt_be.mapper;
import com.nqt.nutelyt_be.entity.RecipeAdjustment;
import com.nqt.nutelyt_be.model.response.*;
import org.mapstruct.*;
@Mapper(componentModel = "spring")
public interface RecipeAdjustmentMapper {
    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "ai", source = "ai")
    RecipeAdjustmentResponse toResponse(RecipeAdjustment entity, FoodAnalysisResponse before, FoodAnalysisResponse after, AiResult ai);
}
