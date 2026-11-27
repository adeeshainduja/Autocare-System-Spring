package com.autocare.user.service;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.dto.CreateUserRequest;
import com.autocare.user.dto.UpdateUserRequest;
import com.autocare.user.dto.UserDto;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            BranchRepository branchRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.branchRepository = branchRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<UserDto> listUsers(String search, UserRole role, UserStatus status, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate nameLike = cb.like(cb.lower(root.get("name")), pattern);
                Predicate emailLike = cb.like(cb.lower(root.get("email")), pattern);
                Predicate phoneLike = cb.like(cb.lower(root.get("phone")), pattern);
                predicates.add(cb.or(nameLike, emailLike, phoneLike));
            }

            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return userRepository.findAll(spec, pageable).map(UserDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(Long id) {
        User user = userRepository.findByIdWithBranches(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        return UserDto.fromEntity(user);
    }

    @Transactional
    public UserDto createUser(CreateUserRequest request, HttpServletRequest httpRequest) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ApiException("This email is already in use by another account.", HttpStatus.BAD_REQUEST);
        }

        if (request.role() == UserRole.STAFF && request.branchId() == null) {
            throw new ApiException("Please select an assigned branch for this staff account.", HttpStatus.BAD_REQUEST);
        }

        User user = new User(
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.role(),
                request.status()
        );

        if (request.phone() != null) {
            user.setPhone(request.phone().trim());
        }

        if (request.branchId() != null) {
            Branch branch = branchRepository.findByIdAndIsActiveTrue(request.branchId())
                    .orElseThrow(() -> new ApiException("The selected branch is invalid or inactive.", HttpStatus.BAD_REQUEST));
            user.getBranches().add(branch);
        }

        User saved = userRepository.save(user);

        auditService.log(
                saved,
                "USER_CREATED",
                "Staff Management",
                String.format("Created new user account: %s (%s, Role: %s)", saved.getName(), saved.getEmail(), saved.getRole().getValue()),
                httpRequest
        );

        return UserDto.fromEntity(saved);
    }

    @Transactional
    public UserDto updateUser(Long id, UpdateUserRequest request, CustomUserDetails currentUser, HttpServletRequest httpRequest) {
        User user = userRepository.findByIdWithBranches(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        String normalizedEmail = request.email().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(normalizedEmail) && userRepository.existsByEmail(normalizedEmail)) {
            throw new ApiException("This email is already in use by another account.", HttpStatus.BAD_REQUEST);
        }

        // Prevent self-demotion or self-deactivation
        if (user.getId().equals(currentUser.getId())) {
            if (request.role() != UserRole.ADMIN) {
                throw new ApiException("You cannot remove your own administrator privileges.", HttpStatus.BAD_REQUEST);
            }
            if (request.status() != UserStatus.ACTIVE) {
                throw new ApiException("You cannot deactivate your own account.", HttpStatus.BAD_REQUEST);
            }
        }

        user.setName(request.name().trim());
        user.setEmail(normalizedEmail);
        user.setRole(request.role());
        user.setStatus(request.status());
        user.setPhone(request.phone() != null ? request.phone().trim() : null);

        if (request.password() != null && !request.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }

        if (request.branchId() != null) {
            Branch branch = branchRepository.findByIdAndIsActiveTrue(request.branchId())
                    .orElseThrow(() -> new ApiException("The selected branch is invalid or inactive.", HttpStatus.BAD_REQUEST));
            if (user.isStaff()) {
                user.getBranches().clear();
            }
            user.getBranches().add(branch);
        }

        User updated = userRepository.save(user);

        auditService.log(
                updated,
                "USER_UPDATED",
                "Staff Management",
                String.format("Updated user account: %s (%s, Role: %s)", updated.getName(), updated.getEmail(), updated.getRole().getValue()),
                httpRequest
        );

        return UserDto.fromEntity(updated);
    }

    @Transactional
    public UserDto toggleUserStatus(Long id, CustomUserDetails currentUser, HttpServletRequest httpRequest) {
        User user = userRepository.findByIdWithBranches(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (user.getId().equals(currentUser.getId())) {
            throw new ApiException("You cannot deactivate your own logged-in account.", HttpStatus.BAD_REQUEST);
        }

        UserStatus newStatus = (user.getStatus() == UserStatus.ACTIVE) ? UserStatus.INACTIVE : UserStatus.ACTIVE;
        user.setStatus(newStatus);
        User updated = userRepository.save(user);

        auditService.log(
                updated,
                "STATUS_CHANGED",
                "Staff Management",
                String.format("Changed user status for %s to %s.", updated.getName(), newStatus.getValue()),
                httpRequest
        );

        return UserDto.fromEntity(updated);
    }
}
