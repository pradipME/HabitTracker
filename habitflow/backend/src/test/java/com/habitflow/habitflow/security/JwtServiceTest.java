package com.habitflow.habitflow.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.InvalidTokenException;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(new JwtProperties(randomSecret(), 900_000));
    }

    @Test
    void generatesHs256TokenWithSubjectVersionAndExpiryButNoPii() throws Exception {
        UserProfileResponse profile = profile();

        String token = jwtService.generateAccessToken(profile);
        Claims claims = jwtService.parseToken(token);
        String encodedHeader = token.split("\\.")[0];
        JsonNode header = new ObjectMapper().readTree(
                Base64.getUrlDecoder().decode(encodedHeader)
        );

        assertThat(header.get("alg").asText()).isEqualTo("HS256");
        assertThat(claims.getSubject()).isEqualTo(profile.id().toString());
        assertThat(((Number) claims.get("ver")).longValue()).isEqualTo(1L);
        assertThat(claims.get("email")).isNull();
        assertThat(claims.get("fullName")).isNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
        assertThat(jwtService.getUserId(claims)).isEqualTo(profile.id());
    }

    @Test
    void rejectsExpiredToken() {
        String expired = jwtService.generateAccessToken(profile(), -1_000);

        assertThatThrownBy(() -> jwtService.parseToken(expired))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void rejectsMalformedToken() {
        assertThatThrownBy(() -> jwtService.parseToken("not-a-real-jwt"))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        JwtService otherService = new JwtService(new JwtProperties(randomSecret(), 900_000));
        String foreignToken = otherService.generateAccessToken(profile());

        assertThatThrownBy(() -> jwtService.parseToken(foreignToken))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void requiresConfiguredSecretOfAtLeast256Bits() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties(" ", 900_000)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService(new JwtProperties("too-short", 900_000)))
                .isInstanceOf(IllegalStateException.class);
    }

    private String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private UserProfileResponse profile() {
        return new UserProfileResponse(
                UUID.randomUUID(),
                "Alex Morgan",
                "alex@example.com",
                LocalDateTime.of(2026, 11, 23, 10, 0)
        );
    }
}
