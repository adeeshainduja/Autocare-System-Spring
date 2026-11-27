package com.autocare.branch.dto;

import com.autocare.branch.entity.Branch;

public record BranchDto(
        Long id,
        String branchCode,
        String branchName,
        String address,
        String phone,
        String email,
        boolean isMainBranch,
        boolean isActive
) {
    public static BranchDto fromEntity(Branch branch) {
        if (branch == null) {
            return null;
        }
        return new BranchDto(
                branch.getId(),
                branch.getBranchCode(),
                branch.getBranchName(),
                branch.getAddress(),
                branch.getPhone(),
                branch.getEmail(),
                branch.isMainBranch(),
                branch.isActive()
        );
    }
}
