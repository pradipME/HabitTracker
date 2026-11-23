package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.DailyProgressResponse;
import com.habitflow.habitflow.dto.TrackingHistoryResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.TrackingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/** Daily progress and calendar-ready history. All routes are JWT-protected and user-scoped. */
@RestController
@RequestMapping("/api/v1/tracking")
public class TrackingController {

    private final TrackingService trackingService;

    public TrackingController(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    @GetMapping("/today")
    public ResponseEntity<DailyProgressResponse> today(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(trackingService.today(requireUserId(principal)));
    }

    @GetMapping("/date")
    public ResponseEntity<DailyProgressResponse> date(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam LocalDate date
    ) {
        return ResponseEntity.ok(trackingService.date(requireUserId(principal), date));
    }

    @GetMapping("/history")
    public ResponseEntity<TrackingHistoryResponse> history(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to
    ) {
        return ResponseEntity.ok(trackingService.history(requireUserId(principal), from, to));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
