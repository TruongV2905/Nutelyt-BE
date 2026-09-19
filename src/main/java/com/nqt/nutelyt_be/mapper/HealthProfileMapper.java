package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.HealthProfile;
import com.nqt.nutelyt_be.model.response.HealthProfileResponse;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

@Mapper(
        componentModel = "spring",
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        uses = {DietMapper.class, HealthGoalMapper.class, MedicalConditionMapper.class, AllergyMapper.class}
)
public interface HealthProfileMapper {
    HealthProfileResponse toResponse(HealthProfile healthProfile);
}
