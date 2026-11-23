package com.habitflow.habitflow.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bound from JWT_SECRET / JWT_EXPIRATION_MS. No secret is hardcoded. */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(String secret, long expirationMs) {
}
