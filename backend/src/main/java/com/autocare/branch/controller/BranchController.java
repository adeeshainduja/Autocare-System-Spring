package com.autocare.branch.controller;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.dto.BranchDto;
import com.autocare.branch.dto.SwitchBranchRequest;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.dto.ApiResponse;
import com.autocare.common.exception.ApiException;
import com.autocare.common.util.AppConstants;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1_PREFIX + "/branches")
public class BranchController {

    private final BranchContextService branchContextService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public BranchController(
            BranchContextService branchContextService,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.branchContextService = branchContextService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @GetMapping("/accessible")
    public ResponseEntity<ApiResponse<List<BranchDto>>> getAccessibleBranches(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        User user = userRepository.findByIdWithBranches(currentUser.getId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.UNAUTHORIZED));

        List<BranchDto> branches = branchContextService.getAccessibleBranches(user).stream()
                .map(BranchDto::fromEntity)
                .toList();

        return ResponseEntity.ok(ApiResponse.success(branches));
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<BranchDto>> getActiveBranch(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest request
    ) {
        User user = userRepository.findByIdWithBranches(currentUser.getId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.UNAUTHORIZED));

        Branch active = branchContextService.getActiveBranch(user, request);
        return ResponseEntity.ok(ApiResponse.success(BranchDto.fromEntity(active)));
    }

    @PostMapping("/switch")
    public ResponseEntity<ApiResponse<BranchDto>> switchActiveBranch(
            @Valid @RequestBody SwitchBranchRequest switchRequest,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest request
    ) {
        User user = userRepository.findByIdWithBranches(currentUser.getId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.UNAUTHORIZED));

        Branch switched = branchContextService.switchActiveBranch(user, switchRequest.branchId(), request);

        auditService.log(
                user,
                "BRANCH_SWITCHED",
                "Branch Context",
                String.format("User %s switched active branch to %s (%s).", user.getName(), switched.getBranchName(), switched.getBranchCode()),
                request
        );

        return ResponseEntity.ok(ApiResponse.success(
                String.format("Switched active branch to %s.", switched.getBranchName()),
                BranchDto.fromEntity(switched)
        ));
    }
}
