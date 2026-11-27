package com.autocare.user.dto;

import com.autocare.branch.dto.BranchDto;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;

import java.time.Instant;
import java.util.List;

public record UserDto(
        Long id,
        String name,
        String email,
        String phone,
        UserRole role,
        UserStatus status,
        List<BranchDto> branches,
        Instant createdAt
) {
    public static UserDto fromEntity(User user) {
        if (user == null) {
            return null;
        }
        List<BranchDto> branchDtos = user.getBranches() != null
                ? user.getBranches().stream().map(BranchDto::fromEntity).toList()
                : List.of();

        return new UserDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                branchDtos,
                user.getCreatedAt()
        );
    }
}
