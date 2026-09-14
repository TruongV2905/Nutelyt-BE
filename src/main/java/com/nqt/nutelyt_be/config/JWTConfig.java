package com.nqt.nutelyt_be.config;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class JWTConfig {

    @Value("${app.security.jwt-secret}")
    private String signerKey;

    @Value("${app.security.issuer}")
    private String issuer;

    @Bean
    public JwtDecoder jwtDecoder() {

        byte[] keyBytes =
                Base64.getDecoder()
                        .decode(signerKey);

        SecretKey key =
                new SecretKeySpec(
                        keyBytes,
                        "HmacSHA512"
                );

        NimbusJwtDecoder decoder =
                NimbusJwtDecoder
                        .withSecretKey(key)
                        .macAlgorithm(MacAlgorithm.HS512)
                        .build();

        OAuth2TokenValidator<Jwt> validator =
                JwtValidators
                        .createDefaultWithIssuer(
                                issuer
                        );

        decoder.setJwtValidator(
                validator
        );

        return decoder;
    }
}