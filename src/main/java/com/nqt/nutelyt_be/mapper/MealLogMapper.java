package com.nqt.nutelyt_be.mapper;
import com.nqt.nutelyt_be.entity.MealLog;
import com.nqt.nutelyt_be.model.response.*;
import org.mapstruct.*;
import java.util.Map;
@Mapper(componentModel = "spring")
public interface MealLogMapper {
    @Mapping(target = "analysisId", source = "entity.analysis.id")
    @Mapping(target = "nutrition", source = "nutrition")
    MealLogResponse toResponse(MealLog entity, Map<String, NutrientValue> nutrition);
}

