package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.ActivityLevel;
import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.entity.HealthGoal;
import com.nqt.nutelyt_be.entity.HealthProfile;
import com.nqt.nutelyt_be.entity.MedicalCondition;
import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.UserMapper;
import com.nqt.nutelyt_be.model.request.LoginRequest;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.response.UserResponse;
import com.nqt.nutelyt_be.repository.UserRepository;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.repository.HealthGoalRepository;
import com.nqt.nutelyt_be.repository.MedicalConditionRepository;
import com.nqt.nutelyt_be.service.interfaces.IAuthentication;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationService  implements UserDetailsService, IAuthentication {
    UserMapper userMapper;
    UserRepository userRepository;
    PasswordEncoder passwordEncoder;
    AuthenticationConfiguration authenticationConfiguration;
    TokenService tokenService;
    DietRepository dietRepository;
    HealthGoalRepository healthGoalRepository;
    MedicalConditionRepository medicalConditionRepository;
    AllergySelectionService allergySelectionService;

    @Override
    public UserResponse login(@Valid LoginRequest request) {
        try {

            Authentication authentication =
                    authenticationConfiguration.getAuthenticationManager().authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    request.getEmail(),
                                    request.getPassword()
                            )
                    );

            User user = (User) authentication.getPrincipal();

            String accessToken =
                    tokenService.generateAccessToken(user);

            UserResponse response =
                    userMapper.toResponse(user);

            response.setAccessToken(accessToken);

            return response;

        } catch (LockedException e) {

            throw new GlobalException(ErrorCode.CONFLICT,"Account is banned");

        } catch (DisabledException e) {

            throw new GlobalException(ErrorCode.CONFLICT,"Account is inactive");

        } catch (BadCredentialsException e) {

            throw new GlobalException(ErrorCode.CONFLICT,
                    "Invalid email or password"
            );
        }
    }

    @Override
    @Transactional
    public UserResponse register(@Valid RegisterRequest request) {
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new GlobalException(ErrorCode.CONFLICT, "phone is already in use");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new GlobalException(ErrorCode.CONFLICT, "email is already in use");
        }
        User entity = userMapper.toEntity(request);
        entity.setRole(Role.CLIENT);
        entity.setStatus(UserStatus.ACTIVE);
        entity.setPassword(passwordEncoder.encode(request.getPassword()));

        Diet diet = resolveOptionalDiet(request.getDietId());
        HealthGoal healthGoal = healthGoalRepository.findByIdAndIsActiveTrue(request.getHealthGoalId())
                .orElseThrow(() -> invalidSelection("health goal"));
        List<MedicalCondition> medicalConditions = resolveOptionalMedicalConditions(
                request.getMedicalConditionIds()
        );

        HealthProfile healthProfile = HealthProfile.builder()
                .heightCm(request.getHeightCm())
                .weightKg(request.getWeightKg())
                .activityLevel(ActivityLevel.valueOf(request.getActivityLevel().trim().toUpperCase(Locale.ROOT)))
                .diet(diet)
                .healthGoal(healthGoal)
                .medicalConditions(new LinkedHashSet<>(medicalConditions))
                .allergies(allergySelectionService.resolveActive(request.getAllergyIds()))
                .customAllergies(allergySelectionService.normalizeCustom(request.getCustomAllergies()))
                .user(entity)
                .build();
        entity.setHealthProfile(healthProfile);
        User newUser = userRepository.save(entity);
        UserResponse response = userMapper.toResponse(newUser);
        response.setAccessToken(tokenService.generateAccessToken(newUser));
        return response;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findUserByEmail(username);
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }
        return user;
    }

    private GlobalException invalidSelection(String name) {
        return new GlobalException(ErrorCode.DATA_INVALID, name + " is invalid or inactive");
    }

    private Diet resolveOptionalDiet(UUID id) {
        if (id == null) {
            return null;
        }
        return dietRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> invalidSelection("diet"));
    }

    private List<MedicalCondition> resolveOptionalMedicalConditions(Set<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<MedicalCondition> conditions = medicalConditionRepository.findAllByIdInAndIsActiveTrue(ids);
        if (conditions.size() != ids.size()) {
            throw invalidSelection("one or more medical conditions");
        }
        return conditions;
    }
}
