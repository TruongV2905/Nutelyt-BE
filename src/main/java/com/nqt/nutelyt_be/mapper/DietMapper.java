package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.model.request.DietRequest;
import com.nqt.nutelyt_be.model.response.DietResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface DietMapper {
    @Mapping(target = "id", ignore = true)
    Diet toEntity(DietRequest request);

    DietResponse toResponse(Diet diet);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    Diet updateEntity(DietRequest request, @MappingTarget Diet diet);
}
