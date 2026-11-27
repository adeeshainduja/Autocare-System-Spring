package com.autocare.auth.service;

import com.autocare.audit.service.AuditService;
import com.autocare.auth.dto.AuthResponse;
import com.autocare.auth.dto.LoginRequest;
import com.autocare.branch.dto.BranchDto;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.service.BranchContextService;
import com.autocare.common.exception.ApiException;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.security.authentication.LoginRateLimiter;
import com.autocare.user.dto.UserDto;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final BranchContextService branchContextService;
    private final AuditService auditService;
    private final LoginRateLimiter loginRateLimiter;
    private final SecurityContextRepository securityContextRepository;

    public AuthService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            BranchContextService branchContextService,
            AuditService auditService,
            LoginRateLimiter loginRateLimiter,
            SecurityContextRepository securityContextRepository
    ) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.branchContextService = branchContextService;
        this.auditService = auditService;
        this.loginRateLimiter = loginRateLimiter;
        this.securityContextRepository = securityContextRepository;
    }

    @Transactional
    public AuthResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String rateLimitKey = loginRateLimiter.buildKey(request.email(), httpRequest);
        loginRateLimiter.checkRateLimit(rateLimitKey);

        String normalizedEmail = request.email().trim().toLowerCase();

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );

            User user = userRepository.findByEmailWithBranches(normalizedEmail)
                    .orElseThrow(() -> new ApiException("The provided credentials do not match our records.", HttpStatus.UNAUTHORIZED));

            if (!user.isActive()) {
                auditService.log(
                        user,
                        "FAILED_LOGIN",
                        "Authentication",
                        "Deactivated account attempted login: " + user.getEmail(),
                        httpRequest
                );
                throw new ApiException("Your account is deactivated. Please contact your administrator.", HttpStatus.FORBIDDEN);
            }

            // Clear any prior rate limit attempts
            loginRateLimiter.clearRateLimit(rateLimitKey);

            // Establish and persist SecurityContext
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);

            // Rotate session ID to prevent session fixation
            httpRequest.changeSessionId();
            HttpSession session = httpRequest.getSession(true);

            // Initialize active branch in session
            Branch activeBranch = branchContextService.initializeActiveBranch(user, session);

            // Audit log
            auditService.log(
                    user,
                    "LOGIN",
                    "Authentication",
                    String.format("User %s (%s) logged in.", user.getName(), user.getRole().getValue()),
                    httpRequest
            );

            return new AuthResponse(
                    UserDto.fromEntity(user),
                    BranchDto.fromEntity(activeBranch)
            );

        } catch (org.springframework.security.authentication.AccountStatusException e) {
            userRepository.findByEmail(normalizedEmail).ifPresent(u ->
                    auditService.log(
                            u,
                            "FAILED_LOGIN",
                            "Authentication",
                            "Deactivated account attempted login: " + normalizedEmail,
                            httpRequest
                    )
            );
            throw new ApiException("Your account is deactivated. Please contact your administrator.", HttpStatus.FORBIDDEN);
        } catch (BadCredentialsException | UsernameNotFoundException e) {
            loginRateLimiter.recordFailedAttempt(rateLimitKey);
            userRepository.findByEmail(normalizedEmail).ifPresent(u ->
                    auditService.log(
                            u,
                            "FAILED_LOGIN",
                            "Authentication",
                            "Failed login attempt: incorrect credentials for " + normalizedEmail,
                            httpRequest
                    )
            );
            throw new ApiException("The provided credentials do not match our records.", HttpStatus.UNAUTHORIZED);
        }
    }

    @Transactional
    public void logout(HttpServletRequest httpRequest) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() && authentication.getPrincipal() instanceof CustomUserDetails userDetails) {
            userRepository.findById(userDetails.getId()).ifPresent(user ->
                    auditService.log(
                            user,
                            "LOGOUT",
                            "Authentication",
                            String.format("User %s logged out.", user.getName()),
                            httpRequest
                    )
            );
        }

        SecurityContextHolder.clearContext();
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse getCurrentUser(HttpServletRequest httpRequest) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new ApiException("Not authenticated", HttpStatus.UNAUTHORIZED);
        }

        User user = userRepository.findByIdWithBranches(userDetails.getId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.UNAUTHORIZED));

        if (!user.isActive()) {
            throw new ApiException("Your account is deactivated.", HttpStatus.FORBIDDEN);
        }

        Branch activeBranch = branchContextService.getActiveBranch(user, httpRequest);

        return new AuthResponse(
                UserDto.fromEntity(user),
                BranchDto.fromEntity(activeBranch)
        );
    }
}
