package com.autocare.auth.dto;

import com.autocare.branch.dto.BranchDto;
import com.autocare.user.dto.UserDto;

public record AuthResponse(
        UserDto user,
        BranchDto activeBranch
) {
}
