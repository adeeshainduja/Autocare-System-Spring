package com.autocare.branch.dto;

import jakarta.validation.constraints.NotNull;

public record SwitchBranchRequest(
        @NotNull(message = "Branch ID is required.")
        Long branchId
) {
}
