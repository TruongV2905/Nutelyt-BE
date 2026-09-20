package com.nqt.nutelyt_be.security;

import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ActiveUserJwtValidator implements OAuth2TokenValidator<Jwt> {
    private final UserRepository users;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        UUID id;
        try {
            id = UUID.fromString(token.getSubject());
        } catch (IllegalArgumentException | NullPointerException exception) {
            return invalid();
        }
        return users.existsByIdAndStatus(id, UserStatus.ACTIVE)
                ? OAuth2TokenValidatorResult.success() : invalid();
    }

    private OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Account is unavailable or inactive", null));
    }
}
