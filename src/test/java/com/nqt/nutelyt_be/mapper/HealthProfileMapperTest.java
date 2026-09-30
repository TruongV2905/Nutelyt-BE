package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.constant.Gender;
import com.nqt.nutelyt_be.entity.HealthProfile;
import com.nqt.nutelyt_be.entity.User;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HealthProfileMapperTest {
    private final HealthProfileMapper mapper = new HealthProfileMapperImpl(
            Mappers.getMapper(DietMapper.class),
            Mappers.getMapper(HealthGoalMapper.class),
            Mappers.getMapper(MedicalConditionMapper.class),
            Mappers.getMapper(AllergyMapper.class)
    );

    @Test
    void mapsUserIdentityFieldsToHealthProfileResponse() {
        User user = User.builder()
                .fullName("Nguyen Van An")
                .dateOfBirth(LocalDate.now().minusYears(25))
                .gender(Gender.MALE)
                .build();
        HealthProfile profile = HealthProfile.builder()
                .user(user)
                .build();

        var response = mapper.toResponse(profile);

        assertEquals("Nguyen Van An", response.getFullName());
        assertEquals(25, response.getAge());
        assertEquals(Gender.MALE, response.getGender());
    }
}
