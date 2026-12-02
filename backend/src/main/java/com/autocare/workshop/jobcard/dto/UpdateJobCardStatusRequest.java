package com.autocare.workshop.jobcard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateJobCardStatusRequest(
        @NotBlank(message = "Transition action is required.")
        @Pattern(
                regexp = "^(start_work|complete_job|mark_delivered)$",
                message = "Action must be start_work, complete_job, or mark_delivered."
        )
        String action,

        Long expectedVersion
) {
}
