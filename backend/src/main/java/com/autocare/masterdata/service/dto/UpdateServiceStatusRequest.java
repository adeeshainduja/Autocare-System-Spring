package com.autocare.masterdata.service.dto;

import com.autocare.masterdata.service.entity.ServiceStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Validated request payload for explicitly updating a service's status.
 */
public record UpdateServiceStatusRequest(
        @NotNull(message = "Status must be either active or inactive.")
        ServiceStatus status
) {
}
