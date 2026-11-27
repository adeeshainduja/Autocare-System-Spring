package com.autocare.masterdata.service.dto;

import com.autocare.masterdata.service.entity.ServiceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for updating an existing workshop service.
 */
public record UpdateServiceRequest(
        @NotBlank(message = "Service Code is required.")
        @Size(max = 50, message = "Service Code must not exceed 50 characters.")
        String code,

        @NotBlank(message = "Service Name is required.")
        @Size(max = 150, message = "Service Name must not exceed 150 characters.")
        String name,

        @Size(max = 1000, message = "Description must not exceed 1000 characters.")
        String description,

        @NotNull(message = "Please select whether the service is Active or Inactive.")
        ServiceStatus status
) {
}
