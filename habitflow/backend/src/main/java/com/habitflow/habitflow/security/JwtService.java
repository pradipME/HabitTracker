package com.habitflow.habitflow.security;

import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.InvalidTokenException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/** Creates and validates HMAC-SHA256 JWT access tokens. */
@Component
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(JwtProperties properties) {
        this.signingKey = Keys.hmacShaKeyFor(decodeSecret(properties.secret()));
        if (properties.expirationMs() <= 0) {
            throw new IllegalStateException("jwt.expiration-ms must be greater than zero.");
        }
        this.expirationMs = properties.expirationMs();
    }

    public String generateAccessToken(UserProfileResponse user) {
        return generateAccessToken(user, expirationMs, 1L);
    }

    /** Override supports deterministic expiry tests. */
    public String generateAccessToken(UserProfileResponse user, long timeToLiveMs) {
        return generateAccessToken(user, timeToLiveMs, 1L);
    }

    /** Issues a token bound to the user's current credential version. */
    public String generateAccessTokenForUser(UserProfileResponse user, long tokenVersion) {
        return generateAccessToken(user, expirationMs, tokenVersion);
    }

    private String generateAccessToken(UserProfileResponse user, long timeToLiveMs, long tokenVersion) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(user.id().toString())
                .claim("ver", tokenVersion)
                .issuedAt(new Date(now))
                .expiration(new Date(now + timeToLiveMs))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Claims parseToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException exception) {
            throw new InvalidTokenException();
        }
    }

    public UUID getUserId(Claims claims) {
        try {
            return UUID.fromString(claims.getSubject());
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new InvalidTokenException();
        }
    }

    public long getTokenVersion(Claims claims) {
        Object version = claims.get("ver");
        if (version instanceof Number number) {
            return number.longValue();
        }
        throw new InvalidTokenException();
    }

    private byte[] decodeSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured (at least 256 bits).");
        }

        try {
            byte[] decoded = Decoders.BASE64.decode(secret);
            if (decoded.length >= 32) {
                return decoded;
            }
        } catch (RuntimeException ignored) {
            // Treat the value as a raw UTF-8 secret below.
        }

        byte[] raw = secret.getBytes(StandardCharsets.UTF_8);
        if (raw.length < 32) {
            throw new IllegalStateException("JWT_SECRET must decode to at least 256 bits.");
        }
        return raw;
    }
}
