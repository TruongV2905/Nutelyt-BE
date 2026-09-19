package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.MedicalCondition;
import com.nqt.nutelyt_be.model.request.MedicalConditionRequest;
import com.nqt.nutelyt_be.model.response.MedicalConditionResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface MedicalConditionMapper {
    @Mapping(target = "id", ignore = true)
    MedicalCondition toEntity(MedicalConditionRequest request);

    MedicalConditionResponse toResponse(MedicalCondition medicalCondition);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    MedicalCondition updateEntity(
            MedicalConditionRequest request,
            @MappingTarget MedicalCondition medicalCondition
    );
}
