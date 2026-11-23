package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.AvatarResponse;
import com.habitflow.habitflow.dto.ChangePasswordRequest;
import com.habitflow.habitflow.dto.UpdateProfileRequest;
import com.habitflow.habitflow.dto.UpdateSettingsRequest;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.dto.UserSettingsResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.UserService;
import com.habitflow.habitflow.service.UserSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/** All routes are scoped to the JWT principal; no caller-supplied user id is accepted. */
@RestController
@RequestMapping("/api/v1/users/me")
public class UserController {

    private final UserService userService;
    private final UserSettingsService settingsService;

    public UserController(UserService userService, UserSettingsService settingsService) {
        this.userService = userService;
        this.settingsService = settingsService;
    }

    @GetMapping
    public ResponseEntity<UserProfileResponse> getProfile(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(userService.getProfile(requireUserId(principal)));
    }

    @PutMapping
    public ResponseEntity<UserProfileResponse> updateProfile(
            @AuthenticationPrincipal UserProfileResponse principal,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ResponseEntity.ok(userService.updateProfile(requireUserId(principal), request));
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AvatarResponse> uploadAvatar(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(userService.uploadAvatar(requireUserId(principal), file));
    }

    @GetMapping("/avatar")
    public ResponseEntity<byte[]> getAvatar(@AuthenticationPrincipal UserProfileResponse principal) {
        UserService.AvatarFile avatar = userService.getAvatar(requireUserId(principal));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(avatar.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(avatar.bytes());
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal UserProfileResponse principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        userService.changePassword(requireUserId(principal), request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/settings")
    public ResponseEntity<UserSettingsResponse> getSettings(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(settingsService.getSettings(requireUserId(principal)));
    }

    @PutMapping("/settings")
    public ResponseEntity<UserSettingsResponse> updateSettings(
            @AuthenticationPrincipal UserProfileResponse principal,
            @Valid @RequestBody UpdateSettingsRequest request
    ) {
        return ResponseEntity.ok(settingsService.updateSettings(requireUserId(principal), request));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
