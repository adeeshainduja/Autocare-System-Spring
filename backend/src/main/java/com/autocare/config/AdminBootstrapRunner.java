package com.autocare.config;

import com.autocare.audit.service.AuditService;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Value("${app.bootstrap.admin.email:${ADMIN_EMAIL:admin@autocare.local}}")
    private String adminEmail;

    @Value("${app.bootstrap.admin.password:${ADMIN_PASSWORD:Admin@12345}}")
    private String adminPassword;

    public AdminBootstrapRunner(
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

    @Override
    public void run(String... args) {
        if (!userRepository.existsByRole(UserRole.ADMIN)) {
            log.info("No administrative accounts found. Initializing bootstrap administrator: {}", adminEmail);

            User admin = new User(
                    "System Administrator",
                    adminEmail.toLowerCase().trim(),
                    passwordEncoder.encode(adminPassword),
                    UserRole.ADMIN,
                    UserStatus.ACTIVE
            );

            // Assign to main branch if present
            branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                    .ifPresent(branch -> admin.getBranches().add(branch));

            userRepository.save(admin);

            auditService.log(
                    admin,
                    "BOOTSTRAP",
                    "Security",
                    "Initial administrator account created during startup bootstrap.",
                    "127.0.0.1",
                    "SystemBootstrap"
            );

            log.info("Bootstrap administrator account created successfully.");
        }
    }
}
