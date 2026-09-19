package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.HealthGoal;
import com.nqt.nutelyt_be.model.request.HealthGoalRequest;
import com.nqt.nutelyt_be.model.response.HealthGoalResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface HealthGoalMapper {
    @Mapping(target = "id", ignore = true)
    HealthGoal toEntity(HealthGoalRequest request);

    HealthGoalResponse toResponse(HealthGoal entity);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    HealthGoal updateEntity(HealthGoalRequest request, @MappingTarget HealthGoal entity);
}
