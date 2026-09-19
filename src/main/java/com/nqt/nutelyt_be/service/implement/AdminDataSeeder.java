package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.AdminSeedProperties;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.Gender;
import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.repository.UserRepository;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
@Slf4j
public class AdminDataSeeder implements ApplicationRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminSeedProperties properties;
    private final Validator validator;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }

        // Validate only when bootstrapping: existing admins need no seed credentials.
        if (!validator.validate(properties).isEmpty()
                || properties.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new GlobalException(ErrorCode.DATA_INVALID,
                    "No ADMIN exists. Configure valid ADMIN_EMAIL, ADMIN_PASSWORD (8-72 characters, at most 72 UTF-8 bytes) and ADMIN_FULL_NAME");
        }
        if (userRepository.existsByEmail(properties.getEmail())) {
            throw new GlobalException(ErrorCode.CONFLICT,
                    "ADMIN_EMAIL is already assigned to another account; choose a different seed email");
        }

        User admin = User.builder()
                .email(properties.getEmail())
                .password(passwordEncoder.encode(properties.getPassword()))
                .fullName(properties.getFullName().strip())
                .gender(Gender.UNKNOWN)
                .role(Role.ADMIN)
                .status(UserStatus.ACTIVE)
                .build();
        userRepository.saveAndFlush(admin);
        log.info("Initial ADMIN account created");
    }
}
