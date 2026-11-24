package com.autocare.health.controller;

import com.autocare.common.util.AppConstants;
import com.autocare.health.dto.HealthResponse;
import com.autocare.health.service.HealthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public health check controller.
 * Read-only status endpoint.
 */
@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/health")
public class HealthController {

    private final HealthService healthService;

    // Constructor-based dependency injection
    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping
    public ResponseEntity<HealthResponse> getHealth() {
        HealthResponse response = healthService.getHealthStatus();
        return ResponseEntity.ok(response);
    }
}
