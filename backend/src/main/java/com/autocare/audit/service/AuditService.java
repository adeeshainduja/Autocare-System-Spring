package com.autocare.audit.service;

import com.autocare.audit.entity.ActivityLog;
import com.autocare.audit.repository.ActivityLogRepository;
import com.autocare.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final ActivityLogRepository activityLogRepository;

    public AuditService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional
    public void log(User user, String action, String module, String description, String ipAddress, String userAgent) {
        try {
            ActivityLog entry = new ActivityLog(user, action, module, description, ipAddress, userAgent);
            activityLogRepository.save(entry);
        } catch (Exception e) {
            log.error("Failed to persist audit log entry: action={}, description={}. Error: {}", action, description, e.getMessage());
        }
    }

    public void log(User user, String action, String module, String description, HttpServletRequest request) {
        String ip = extractClientIp(request);
        String userAgent = request != null ? request.getHeader("User-Agent") : "Unknown";
        log(user, action, module, description, ip, userAgent);
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "0.0.0.0";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
