package com.habitflow.habitflow.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Simple liveness endpoint for the HabitFlow backend; deliberately exposes no environment details. */
@RestController
@RequestMapping("/api/v1")
public class HealthController {

    public record HealthResponse(
            String status,
            String service
    ) {
    }

    @GetMapping("/health")
    public ResponseEntity<HealthResponse> health() {
        return ResponseEntity.ok(new HealthResponse("UP", "habitflow-backend"));
    }
}
