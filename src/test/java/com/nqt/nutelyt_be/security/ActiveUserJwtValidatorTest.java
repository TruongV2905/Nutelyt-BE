package com.nqt.nutelyt_be.security;

import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ActiveUserJwtValidatorTest {
    @Test
    void sameTokenStopsWorkingAfterAccountIsDisabled() {
        var users = mock(UserRepository.class);
        UUID id = UUID.randomUUID();
        Jwt token = Jwt.withTokenValue("test").header("alg", "HS512").subject(id.toString()).build();
        var validator = new ActiveUserJwtValidator(users);
        when(users.existsByIdAndStatus(id, UserStatus.ACTIVE)).thenReturn(true, false, true);
        assertFalse(validator.validate(token).hasErrors());
        assertTrue(validator.validate(token).hasErrors());
        assertFalse(validator.validate(token).hasErrors());
    }

    @Test
    void malformedSubjectAndMissingAccountAreRejected() {
        var users = mock(UserRepository.class);
        var validator = new ActiveUserJwtValidator(users);
        assertTrue(validator.validate(Jwt.withTokenValue("test").header("alg", "HS512").subject("invalid").build()).hasErrors());
        verifyNoInteractions(users);
        assertTrue(validator.validate(Jwt.withTokenValue("test").header("alg", "HS512")
                .subject(UUID.randomUUID().toString()).build()).hasErrors());
    }
}
