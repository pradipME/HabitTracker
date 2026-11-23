package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.GamificationProfileResponse;
import com.habitflow.habitflow.dto.LeaderboardResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.gamification.GamificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** JWT-protected gamification profile and privacy-safe leaderboard APIs. */
@RestController
@RequestMapping("/api/v1/gamification")
public class GamificationController {

    private final GamificationService gamificationService;

    public GamificationController(GamificationService gamificationService) {
        this.gamificationService = gamificationService;
    }

    @GetMapping("/profile")
    public ResponseEntity<GamificationProfileResponse> profile(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(gamificationService.getProfile(requireUserId(principal)));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<LeaderboardResponse> leaderboard(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(required = false) Integer limit
    ) {
        requireUserId(principal);
        return ResponseEntity.ok(gamificationService.getLeaderboard(limit));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
