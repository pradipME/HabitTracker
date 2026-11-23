package com.habitflow.habitflow.controller;

import com.habitflow.habitflow.dto.NotificationResponse;
import com.habitflow.habitflow.dto.UnreadCountResponse;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** JWT-protected notification inbox. The service scopes every operation to the principal id. */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> list(
            @AuthenticationPrincipal UserProfileResponse principal,
            @RequestParam(defaultValue = "50") int limit
    ) {
        return ResponseEntity.ok(notificationService.list(requireUserId(principal), limit));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> unreadCount(
            @AuthenticationPrincipal UserProfileResponse principal
    ) {
        return ResponseEntity.ok(new UnreadCountResponse(
                notificationService.unreadCount(requireUserId(principal))
        ));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markRead(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(notificationService.markRead(requireUserId(principal), id));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Integer> markAllRead(@AuthenticationPrincipal UserProfileResponse principal) {
        return ResponseEntity.ok(notificationService.markAllRead(requireUserId(principal)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserProfileResponse principal,
            @PathVariable UUID id
    ) {
        notificationService.delete(requireUserId(principal), id);
        return ResponseEntity.noContent().build();
    }

    private UUID requireUserId(UserProfileResponse principal) {
        if (principal == null) {
            throw new UnauthenticatedException();
        }
        return principal.id();
    }
}
