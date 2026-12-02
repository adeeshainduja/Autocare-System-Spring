package com.autocare.workshop.jobcard.dto;

import com.autocare.user.entity.User;

public record TechnicianOptionDto(
        Long id,
        String name,
        String role
) {
    public static TechnicianOptionDto fromEntity(User user) {
        return new TechnicianOptionDto(
                user.getId(),
                user.getName(),
                user.getRole() != null ? user.getRole().name().toLowerCase() : null
        );
    }
}
