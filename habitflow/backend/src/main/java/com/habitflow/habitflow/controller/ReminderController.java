package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.ReminderRequest;
import com.habitflow.habitflow.dto.ReminderResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.ReminderService;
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

/** JWT-protected reminder CRUD. Every service lookup is scoped to the principal id. */
@RestController
@RequestMapping("/api/v1/reminders")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @GetMapping
    public ResponseEntity<List<ReminderResponse>> list(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(reminderService.list(requireUserId(principal)));
    }

    @PostMapping
    public ResponseEntity<ReminderResponse> create(
            @AuthenticationPrincipal UserProfileResponse principal,
            @Valid @RequestBody ReminderRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reminderService.create(requireUserId(principal), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReminderResponse> update(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id,
            @Valid @RequestBody ReminderRequest request
    ) {
        return ResponseEntity.ok(reminderService.update(requireUserId(principal), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        reminderService.delete(requireUserId(principal), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ReminderResponse> toggle(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id,
            @RequestParam boolean enabled
    ) {
        return ResponseEntity.ok(reminderService.toggle(requireUserId(principal), id, enabled));
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
