package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.HabitStreakResponse;
import com.habitflow.habitflow.dto.StreakSummaryResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.StreakService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Streak statistics calculated from real HabitLog records. JWT-protected and user-scoped. */
@RestController
@RequestMapping("/api/v1/streaks")
public class StreakController {

    private final StreakService streakService;

    public StreakController(StreakService streakService) {
        this.streakService = streakService;
    }

    @GetMapping
    public ResponseEntity<List<HabitStreakResponse>> getAllStreaks(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(streakService.getAllStreaks(requireUserId(principal)));
    }

    @GetMapping("/summary")
    public ResponseEntity<StreakSummaryResponse> getSummary(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(streakService.getSummary(requireUserId(principal)));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
