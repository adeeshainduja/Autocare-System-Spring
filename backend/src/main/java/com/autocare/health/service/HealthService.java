package com.autocare.health.service;

import com.autocare.common.util.AppConstants;
import com.autocare.health.dto.HealthResponse;
import org.springframework.stereotype.Service;

/**
 * Service for checking and reporting application health status.
 */
@Service
public class HealthService {

    public HealthResponse getHealthStatus() {
        return new HealthResponse(
                AppConstants.STATUS_UP,
                AppConstants.APPLICATION_NAME
        );
    }
}
