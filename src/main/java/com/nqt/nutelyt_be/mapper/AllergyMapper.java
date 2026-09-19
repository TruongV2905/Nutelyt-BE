package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.Allergy;
import com.nqt.nutelyt_be.model.request.AllergyRequest;
import com.nqt.nutelyt_be.model.response.AllergyResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface AllergyMapper {
    @Mapping(target = "id", ignore = true)
    Allergy toEntity(AllergyRequest request);

    AllergyResponse toResponse(Allergy allergy);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    Allergy updateEntity(
            AllergyRequest request,
            @MappingTarget Allergy allergy
    );
}
