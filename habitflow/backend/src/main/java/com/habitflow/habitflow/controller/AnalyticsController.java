package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.AnalyticsHabitsResponse;
import com.habitflow.habitflow.dto.AnalyticsOverviewResponse;
import com.habitflow.habitflow.dto.AnalyticsSummaryResponse;
import com.habitflow.habitflow.dto.AnalyticsTrendsResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/** Analytics calculated from real tracking records. JWT-protected and user-scoped. */
@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AnalyticsOverviewResponse> overview(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(analyticsService.overview(requireUserId(principal), from, to, period));
    }

    @GetMapping("/trends")
    public ResponseEntity<AnalyticsTrendsResponse> trends(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(analyticsService.trends(requireUserId(principal), from, to, period));
    }

    @GetMapping("/habits")
    public ResponseEntity<AnalyticsHabitsResponse> habits(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(analyticsService.habits(requireUserId(principal), from, to, period));
    }

    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryResponse> summary(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(analyticsService.summary(requireUserId(principal), from, to, period));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
