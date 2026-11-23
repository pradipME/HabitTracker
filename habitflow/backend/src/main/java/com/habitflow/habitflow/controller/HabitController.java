package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.HabitLogResponse;
import com.habitflow.habitflow.dto.HabitPageResponse;
import com.habitflow.habitflow.dto.HabitStreakResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.dto.HabitResponse;
import com.habitflow.habitflow.entity.HabitStatus;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.HabitService;
import com.habitflow.habitflow.service.StreakService;
import com.habitflow.habitflow.service.TrackingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Habit CRUD. Every route uses the JWT principal; no caller-supplied user id is accepted. */
@RestController
@RequestMapping("/api/v1/habits")
public class HabitController {

    private final HabitService habitService;
    private final TrackingService trackingService;
    private final StreakService streakService;

    public HabitController(HabitService habitService, TrackingService trackingService, StreakService streakService) {
        this.habitService = habitService;
        this.trackingService = trackingService;
        this.streakService = streakService;
    }

    @PostMapping
    public ResponseEntity<HabitResponse> create(
            @AuthenticationPrincipal UserProfileResponse principal,
            @Valid @RequestBody HabitRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(habitService.createHabit(requireUserId(principal), request));
    }

    @GetMapping
    public ResponseEntity<HabitPageResponse> list(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) HabitStatus status,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        return ResponseEntity.ok(habitService.listHabits(
                requireUserId(principal), page, size, search, category, status, sortBy, direction
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<HabitResponse> getOne(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(habitService.getHabit(requireUserId(principal), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<HabitResponse> update(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id,
            @Valid @RequestBody HabitRequest request
    ) {
        return ResponseEntity.ok(habitService.updateHabit(requireUserId(principal), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        habitService.deleteHabit(requireUserId(principal), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<HabitResponse> archive(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(habitService.archiveHabit(requireUserId(principal), id));
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<HabitResponse> restore(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(habitService.restoreHabit(requireUserId(principal), id));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<HabitLogResponse> complete(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id,
            @RequestParam(required = false) LocalDate date
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(trackingService.completeHabit(requireUserId(principal), id, date));
    }

    @DeleteMapping("/{id}/complete")
    public ResponseEntity<HabitLogResponse> undoComplete(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id,
            @RequestParam(required = false) LocalDate date
    ) {
        return ResponseEntity.ok(trackingService.undoCompletion(requireUserId(principal), id, date));
    }

    @GetMapping("/{id}/logs")
    public ResponseEntity<List<HabitLogResponse>> logs(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(trackingService.listLogs(requireUserId(principal), id));
    }

    @GetMapping("/{id}/streak")
    public ResponseEntity<HabitStreakResponse> streak(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(streakService.getHabitStreak(requireUserId(principal), id));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
