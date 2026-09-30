package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.HealthProfile;
import com.nqt.nutelyt_be.model.response.HealthProfileResponse;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.time.LocalDate;
import java.time.Period;

@Mapper(
        componentModel = "spring",
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        uses = {DietMapper.class, HealthGoalMapper.class, MedicalConditionMapper.class, AllergyMapper.class}
)
public interface HealthProfileMapper {
    @Mapping(target = "fullName", source = "user.fullName")
    @Mapping(target = "age", source = "user.dateOfBirth", qualifiedByName = "calculateAge")
    @Mapping(target = "gender", source = "user.gender")
    HealthProfileResponse toResponse(HealthProfile healthProfile);

    @Named("calculateAge")
    default Integer calculateAge(LocalDate dateOfBirth) {
        return dateOfBirth == null ? null : Period.between(dateOfBirth, LocalDate.now()).getYears();
    }
}
