package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.AchievementProgressResponse;
import com.habitflow.habitflow.dto.AchievementResponse;
import com.habitflow.habitflow.dto.UnlockedAchievementResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.gamification.AchievementService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** JWT-protected achievement catalogue and progress APIs. */
@RestController
@RequestMapping("/api/v1/achievements")
public class AchievementController {

    private final AchievementService achievementService;

    public AchievementController(AchievementService achievementService) {
        this.achievementService = achievementService;
    }

    @GetMapping
    public ResponseEntity<List<AchievementResponse>> list(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(achievementService.list(requireUserId(principal)));
    }

    @GetMapping("/unlocked")
    public ResponseEntity<List<UnlockedAchievementResponse>> unlocked(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(achievementService.unlocked(requireUserId(principal)));
    }

    @GetMapping("/progress")
    public ResponseEntity<AchievementProgressResponse> progress(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(achievementService.progress(requireUserId(principal)));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
