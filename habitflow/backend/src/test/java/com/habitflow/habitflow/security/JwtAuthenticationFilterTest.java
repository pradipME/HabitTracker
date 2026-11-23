package com.habitflow.habitflow.security;

import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.InvalidTokenException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private JwtService jwtService;
    private AuthService authService;
    private JwtAuthenticationFilter filter;
    private UserProfileResponse profile;

    @BeforeEach
    void setUp() {
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        jwtService = new JwtService(
                new JwtProperties(Base64.getEncoder().encodeToString(secret), 900_000)
        );
        authService = mock(AuthService.class);
        filter = new JwtAuthenticationFilter(jwtService, authService);
        profile = new UserProfileResponse(
                UUID.randomUUID(),
                "Alex Morgan",
                "alex@example.com",
                LocalDateTime.of(2026, 11, 23, 10, 0)
        );
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validBearerTokenSetsAuthenticatedPrincipal() throws Exception {
        when(authService.getProfileForToken(profile.id(), 1L)).thenReturn(profile);
        MockHttpServletRequest request = requestWithToken(jwtService.generateAccessToken(profile));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(profile);
        assertThat(authentication.isAuthenticated()).isTrue();
    }

    @Test
    void requestWithoutBearerTokenContinuesUnauthenticated() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/auth/me");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void malformedBearerTokenDoesNotAuthenticate() throws Exception {
        MockHttpServletRequest request = requestWithToken("not-a-jwt");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void staleTokenVersionDoesNotAuthenticate() throws Exception {
        when(authService.getProfileForToken(profile.id(), 2L)).thenThrow(new InvalidTokenException());
        MockHttpServletRequest request = requestWithToken(
                jwtService.generateAccessTokenForUser(profile, 2L));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void tokenForDeletedUserDoesNotAuthenticate() throws Exception {
        when(authService.getProfileForToken(profile.id(), 1L)).thenThrow(new UnauthenticatedException());
        MockHttpServletRequest request = requestWithToken(jwtService.generateAccessToken(profile));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private MockHttpServletRequest requestWithToken(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/auth/me");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        return request;
    }
}
