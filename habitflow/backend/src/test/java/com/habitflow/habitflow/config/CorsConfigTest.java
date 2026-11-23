package com.habitflow.habitflow.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    @Test
    void usesConfiguredOriginsAndKeepsExistingPolicy() {
        CorsProperties properties = new CorsProperties(List.of(" https://app.example.com "));
        UrlBasedCorsConfigurationSource source =
                (UrlBasedCorsConfigurationSource) new CorsConfig(properties).corsConfigurationSource();
        CorsConfiguration config = source.getCorsConfiguration(request());

        assertThat(config.getAllowedOrigins()).containsExactly("https://app.example.com");
        assertThat(config.getAllowedMethods())
                .containsExactly("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
        assertThat(config.getAllowedHeaders()).contains("Authorization", "Content-Type");
        assertThat(config.getAllowCredentials()).isFalse();
        assertThat(config.getMaxAge()).isEqualTo(3600L);
    }

    private static MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/health");
        request.setServletPath("/api/v1/health");
        return request;
    }

    @Test
    void fallsBackToLocalhostOriginsWhenPropertyIsMissing() {
        CorsProperties properties = new CorsProperties(null);
        UrlBasedCorsConfigurationSource source =
                (UrlBasedCorsConfigurationSource) new CorsConfig(properties).corsConfigurationSource();

        assertThat(source.getCorsConfiguration(request()).getAllowedOrigins())
                .containsExactlyElementsOf(CorsProperties.DEFAULT_ALLOWED_ORIGINS);
    }
}
