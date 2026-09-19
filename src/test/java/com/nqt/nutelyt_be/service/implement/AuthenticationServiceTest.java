package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.entity.Allergy;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.entity.HealthGoal;
import com.nqt.nutelyt_be.entity.MedicalCondition;
import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.mapper.UserMapper;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.response.UserResponse;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.repository.HealthGoalRepository;
import com.nqt.nutelyt_be.repository.MedicalConditionRepository;
import com.nqt.nutelyt_be.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthenticationServiceTest {
    private final UserMapper userMapper = mock(UserMapper.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AuthenticationConfiguration authenticationConfiguration =
            mock(AuthenticationConfiguration.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final DietRepository dietRepository = mock(DietRepository.class);
    private final HealthGoalRepository healthGoalRepository = mock(HealthGoalRepository.class);
    private final MedicalConditionRepository medicalConditionRepository = mock(MedicalConditionRepository.class);
    private final AllergyRepository allergyRepository =
            mock(AllergyRepository.class);
    private final AuthenticationService service = new AuthenticationService(
            userMapper,
            userRepository,
            passwordEncoder,
            authenticationConfiguration,
            tokenService,
            dietRepository,
            healthGoalRepository,
            medicalConditionRepository,
            new AllergySelectionService(allergyRepository)
    );

    @Test
    void registerCreatesHealthProfileAndReturnsAccessToken() {
        UUID dietId = UUID.randomUUID();
        UUID healthGoalId = UUID.randomUUID();
        UUID medicalConditionId = UUID.randomUUID();
        UUID allergyId = UUID.randomUUID();
        var allergy = Allergy.builder().id(allergyId).isActive(true).build();
        when(allergyRepository.findAllByIdInAndIsActiveTrue(Set.of(allergyId))).thenReturn(List.of(allergy));
        RegisterRequest request = RegisterRequest.builder()
                .email("client@example.com")
                .phone("0912345678")
                .password("Password1!")
                .heightCm(170.0)
                .weightKg(65.0)
                .activityLevel("moderate")
                .dietId(dietId)
                .healthGoalId(healthGoalId)
                .medicalConditionIds(Set.of(medicalConditionId))
                .allergyIds(Set.of(allergyId))
                .customAllergies(Set.of(" Pollen "))
                .build();
        User entity = User.builder().build();
        UserResponse mappedResponse = new UserResponse();
        Diet diet = Diet.builder().id(dietId).isActive(true).build();
        HealthGoal healthGoal = HealthGoal.builder().id(healthGoalId).isActive(true).build();
        MedicalCondition medicalCondition = MedicalCondition.builder()
                .id(medicalConditionId)
                .isActive(true)
                .build();

        when(userMapper.toEntity(request)).thenReturn(entity);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userMapper.toResponse(entity)).thenReturn(mappedResponse);
        when(tokenService.generateAccessToken(entity)).thenReturn("access-token");
        when(dietRepository.findByIdAndIsActiveTrue(dietId)).thenReturn(Optional.of(diet));
        when(healthGoalRepository.findByIdAndIsActiveTrue(healthGoalId)).thenReturn(Optional.of(healthGoal));
        when(medicalConditionRepository.findAllByIdInAndIsActiveTrue(Set.of(medicalConditionId)))
                .thenReturn(List.of(medicalCondition));

        UserResponse response = service.register(request);

        assertSame(mappedResponse, response);
        assertEquals("access-token", response.getAccessToken());
        assertEquals("encoded-password", entity.getPassword());
        assertEquals(Role.CLIENT, entity.getRole());
        assertEquals(UserStatus.ACTIVE, entity.getStatus());
        assertNotNull(entity.getHealthProfile());
        assertSame(entity, entity.getHealthProfile().getUser());
        assertEquals(170.0, entity.getHealthProfile().getHeightCm());
        assertEquals(65.0, entity.getHealthProfile().getWeightKg());
        assertEquals(ActivityLevel.MODERATE, entity.getHealthProfile().getActivityLevel());
        assertSame(diet, entity.getHealthProfile().getDiet());
        assertSame(healthGoal, entity.getHealthProfile().getHealthGoal());
        assertEquals(Set.of(medicalCondition), entity.getHealthProfile().getMedicalConditions());
        assertEquals(Set.of(allergy), entity.getHealthProfile().getAllergies());
        assertEquals(Set.of("Pollen"), entity.getHealthProfile().getCustomAllergies());
        verify(userRepository).save(entity);
    }

    @Test
    void registerAllowsDietAndMedicalConditionsToBeOmitted() {
        UUID healthGoalId = UUID.randomUUID();
        RegisterRequest request = RegisterRequest.builder()
                .email("optional@example.com")
                .phone("0987654321")
                .password("Password1!")
                .heightCm(165.0)
                .weightKg(55.0)
                .activityLevel("light")
                .healthGoalId(healthGoalId)
                .build();
        User entity = User.builder().build();
        HealthGoal healthGoal = HealthGoal.builder().id(healthGoalId).isActive(true).build();

        when(userMapper.toEntity(request)).thenReturn(entity);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encoded-password");
        when(userRepository.save(entity)).thenReturn(entity);
        when(userMapper.toResponse(entity)).thenReturn(new UserResponse());
        when(tokenService.generateAccessToken(entity)).thenReturn("access-token");
        when(healthGoalRepository.findByIdAndIsActiveTrue(healthGoalId)).thenReturn(Optional.of(healthGoal));

        service.register(request);

        assertSame(healthGoal, entity.getHealthProfile().getHealthGoal());
        assertNull(entity.getHealthProfile().getDiet());
        assertEquals(Set.of(), entity.getHealthProfile().getMedicalConditions());
        assertEquals(Set.of(), entity.getHealthProfile().getAllergies());
        assertEquals(Set.of(), entity.getHealthProfile().getCustomAllergies());
        verify(allergyRepository, never()).findAllByIdInAndIsActiveTrue(any());
        verify(dietRepository, never()).findByIdAndIsActiveTrue(any());
        verify(medicalConditionRepository, never()).findAllByIdInAndIsActiveTrue(any());
    }

    @Test
    void loadUserByUsernameThrowsWhenUserDoesNotExist() {
        when(userRepository.findUserByEmail("missing@example.com")).thenReturn(null);

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername("missing@example.com")
        );
    }
}
