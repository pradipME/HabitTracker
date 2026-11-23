package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.LoginRequest;
import com.habitflow.habitflow.dto.LoginResponse;
import com.habitflow.habitflow.dto.RegisterRequest;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.security.JwtService;
import com.habitflow.habitflow.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Phase 3: stateless JWT bearer authentication with BCrypt password verification. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserProfileResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        UserProfileResponse profile = authService.login(request);
        String accessToken = jwtService.generateAccessTokenForUser(
                profile, authService.getTokenVersion(profile.id()));
        return ResponseEntity.ok(new LoginResponse(accessToken, "Bearer", profile));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return ResponseEntity.ok(principal);
    }

    /**
     * Stateless logout: the server has nothing to invalidate. The client discards
     * its in-memory access token, so this endpoint simply acknowledges the action.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }
}
