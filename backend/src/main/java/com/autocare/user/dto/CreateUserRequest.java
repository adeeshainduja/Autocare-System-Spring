package com.autocare.user.dto;

import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "Full name is required.")
        String name,

        @NotBlank(message = "Email address is required.")
        @Email(message = "Please provide a valid email address.")
        String email,

        String phone,

        @NotNull(message = "Role is required.")
        UserRole role,

        @NotNull(message = "Status is required.")
        UserStatus status,

        Long branchId,

        @NotBlank(message = "Password is required.")
        @Size(min = 8, message = "Password must be at least 8 characters long.")
        String password
) {
}
