package com.krikbuzz.live.security;

import com.krikbuzz.live.config.AppProperties;
import com.krikbuzz.live.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService jwtService;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.getJwt().setSecret("unit-test-jwt-secret-key-at-least-32-bytes-long");
        properties.getJwt().setExpirationMs(60_000L);

        jwtService = new JwtService(properties);
        jwtService.init();

        principal = new UserPrincipal(
                UUID.randomUUID(),
                "Cricket Fan",
                "fan@example.com",
                "$2a$10$hash",
                Role.FAN
        );
    }

    @Test
    void generatesAndValidatesToken() {
        String token = jwtService.generateToken(principal);

        assertThat(jwtService.isValid(token)).isTrue();
        assertThat(jwtService.extractEmail(token)).isEqualTo("fan@example.com");
        assertThat(jwtService.extractUserId(token)).isEqualTo(principal.getId());
    }

    @Test
    void rejectsExpiredToken() {
        String expiredToken = jwtService.generateTokenWithExpiration(principal, -1_000L);

        assertThat(jwtService.isValid(expiredToken)).isFalse();
    }

    @Test
    void rejectsTamperedToken() {
        String validToken = jwtService.generateToken(principal);
        String tampered = validToken.substring(0, validToken.length() - 2) + "xx";

        assertThat(jwtService.isValid(tampered)).isFalse();
    }

    @Test
    void rejectsShortSecretOnStartup() {
        AppProperties properties = new AppProperties();
        properties.getJwt().setSecret("too-short");
        JwtService invalidService = new JwtService(properties);

        assertThatThrownBy(invalidService::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }
}
