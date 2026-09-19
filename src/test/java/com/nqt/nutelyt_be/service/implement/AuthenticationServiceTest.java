package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.mapper.UserMapper;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.response.UserResponse;
import com.nqt.nutelyt_be.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthenticationServiceTest {
    private final UserMapper userMapper = mock(UserMapper.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AuthenticationConfiguration authenticationConfiguration =
            mock(AuthenticationConfiguration.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final AuthenticationService service = new AuthenticationService(
            userMapper,
            userRepository,
            passwordEncoder,
            authenticationConfiguration,
            tokenService
    );

    @Test
    void registerCreatesHealthProfileAndReturnsAccessToken() {
        RegisterRequest request = RegisterRequest.builder()
                .email("client@example.com")
                .phone("0912345678")
                .password("Password1!")
                .heightCm(170.0)
                .weightKg(65.0)
                .build();
        User entity = User.builder().build();
        UserResponse mappedResponse = new UserResponse();

        when(userMapper.toEntity(request)).thenReturn(entity);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userMapper.toResponse(entity)).thenReturn(mappedResponse);
        when(tokenService.generateAccessToken(entity)).thenReturn("access-token");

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
        verify(userRepository).save(entity);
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
