package com.nqt.nutelyt_be.mapper;
import com.nqt.nutelyt_be.entity.NutrientRule;
import com.nqt.nutelyt_be.model.request.NutrientRuleRequest;
import com.nqt.nutelyt_be.model.response.NutrientRuleResponse;
import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface NutrientRuleMapper {
    @Mapping(target = "id", ignore = true)
    NutrientRule toEntity(NutrientRuleRequest request);
    NutrientRuleResponse toResponse(NutrientRule entity);
    @Mapping(target = "id", ignore = true)
    void updateEntity(NutrientRuleRequest request, @MappingTarget NutrientRule entity);
}
