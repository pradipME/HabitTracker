package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.GoalRequest;
import com.habitflow.habitflow.dto.GoalResponse;
import com.habitflow.habitflow.dto.GoalSummaryResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.entity.GoalStatus;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.GoalService;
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

import java.util.List;
import java.util.UUID;

/** JWT-protected, user-scoped goals and targets API. */
@RestController
@RequestMapping("/api/v1/goals")
public class GoalController {

    private final GoalService goalService;

    public GoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @PostMapping
    public ResponseEntity<GoalResponse> create(
            @AuthenticationPrincipal UserProfileResponse principal,
            @Valid @RequestBody GoalRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(goalService.create(requireUserId(principal), request));
    }

    @GetMapping
    public ResponseEntity<List<GoalResponse>> list(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(required = false) GoalStatus status
    ) {
        return ResponseEntity.ok(goalService.list(requireUserId(principal), status));
    }

    @GetMapping("/summary")
    public ResponseEntity<GoalSummaryResponse> summary(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(goalService.summary(requireUserId(principal)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GoalResponse> get(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(goalService.get(requireUserId(principal), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<GoalResponse> update(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id,
            @Valid @RequestBody GoalRequest request
    ) {
        return ResponseEntity.ok(goalService.update(requireUserId(principal), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        goalService.delete(requireUserId(principal), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<GoalResponse> cancel(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(goalService.cancel(requireUserId(principal), id));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
