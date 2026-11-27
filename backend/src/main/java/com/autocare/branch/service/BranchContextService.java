package com.autocare.branch.service;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class BranchContextService {

    public static final String ACTIVE_BRANCH_SESSION_KEY = "active_branch_id";

    private final BranchRepository branchRepository;

    public BranchContextService(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Transactional(readOnly = true)
    public List<Branch> getAccessibleBranches(User user) {
        if (user == null) {
            return List.of();
        }
        if (user.isAdmin()) {
            return branchRepository.findByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc();
        }
        return branchRepository.findActiveBranchesByUserId(user.getId());
    }

    @Transactional(readOnly = true)
    public boolean canAccessBranch(User user, Long branchId) {
        if (user == null || branchId == null) {
            return false;
        }
        if (user.isAdmin()) {
            return branchRepository.findByIdAndIsActiveTrue(branchId).isPresent();
        }
        return branchRepository.findActiveBranchesByUserId(user.getId()).stream()
                .anyMatch(b -> b.getId().equals(branchId));
    }

    @Transactional(readOnly = true)
    public Branch initializeActiveBranch(User user, HttpSession session) {
        if (user == null || session == null) {
            return null;
        }

        List<Branch> accessible = getAccessibleBranches(user);
        if (accessible.isEmpty()) {
            session.removeAttribute(ACTIVE_BRANCH_SESSION_KEY);
            return null;
        }

        // Pick first accessible (which will have main branch first if accessible)
        Branch defaultBranch = accessible.get(0);
        session.setAttribute(ACTIVE_BRANCH_SESSION_KEY, defaultBranch.getId());
        return defaultBranch;
    }

    @Transactional(readOnly = true)
    public Branch getActiveBranch(User user, HttpServletRequest request) {
        if (user == null || request == null) {
            return null;
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }

        Object branchIdObj = session.getAttribute(ACTIVE_BRANCH_SESSION_KEY);
        if (branchIdObj instanceof Long branchId) {
            if (canAccessBranch(user, branchId)) {
                return branchRepository.findByIdAndIsActiveTrue(branchId).orElse(null);
            }
        }

        // If stored branch is no longer valid, re-initialize
        return initializeActiveBranch(user, session);
    }

    @Transactional(readOnly = true)
    public Branch switchActiveBranch(User user, Long branchId, HttpServletRequest request) {
        if (!canAccessBranch(user, branchId)) {
            throw new ApiException("Unauthorized access to this branch.", HttpStatus.FORBIDDEN);
        }

        Branch branch = branchRepository.findByIdAndIsActiveTrue(branchId)
                .orElseThrow(() -> new ApiException("Selected branch is inactive or does not exist.", HttpStatus.BAD_REQUEST));

        HttpSession session = request.getSession(true);
        session.setAttribute(ACTIVE_BRANCH_SESSION_KEY, branch.getId());
        return branch;
    }
}
