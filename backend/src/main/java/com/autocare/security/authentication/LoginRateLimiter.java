package com.autocare.security.authentication;

import com.autocare.common.exception.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory thread-safe login rate limiter with sliding window and automatic cleanup.
 * Preserves the 5-attempt limit matching the Laravel reference.
 * Designed with a clean interface that can easily transition to Redis in future distributed phases.
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_SECONDS = 60;
    private static final int MAX_CACHE_ENTRIES = 5000;

    private final Map<String, AttemptRecord> attempts = new ConcurrentHashMap<>();

    public String buildKey(String email, HttpServletRequest request) {
        String normalizedEmail = (email != null) ? email.trim().toLowerCase() : "unknown";
        String clientIp = extractClientIp(request);
        return normalizedEmail + "|" + clientIp;
    }

    public void checkRateLimit(String key) {
        cleanExpiredEntriesIfOverCapacity();

        AttemptRecord record = attempts.get(key);
        if (record != null && record.attempts >= MAX_ATTEMPTS) {
            long elapsedSeconds = Instant.now().getEpochSecond() - record.firstAttemptEpochSeconds;
            if (elapsedSeconds < WINDOW_SECONDS) {
                long retryAfter = WINDOW_SECONDS - elapsedSeconds;
                throw new RateLimitExceededException(retryAfter);
            } else {
                // Window expired, clear record
                attempts.remove(key);
            }
        }
    }

    public void recordFailedAttempt(String key) {
        long currentEpochSeconds = Instant.now().getEpochSecond();
        attempts.compute(key, (k, existing) -> {
            if (existing == null) {
                return new AttemptRecord(1, currentEpochSeconds);
            }
            long elapsed = currentEpochSeconds - existing.firstAttemptEpochSeconds;
            if (elapsed >= WINDOW_SECONDS) {
                return new AttemptRecord(1, currentEpochSeconds);
            }
            return new AttemptRecord(existing.attempts + 1, existing.firstAttemptEpochSeconds);
        });
    }

    public void clearRateLimit(String key) {
        attempts.remove(key);
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "0.0.0.0";
        }
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void cleanExpiredEntriesIfOverCapacity() {
        if (attempts.size() > MAX_CACHE_ENTRIES) {
            long currentEpoch = Instant.now().getEpochSecond();
            Iterator<Map.Entry<String, AttemptRecord>> iterator = attempts.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, AttemptRecord> entry = iterator.next();
                if (currentEpoch - entry.getValue().firstAttemptEpochSeconds >= WINDOW_SECONDS) {
                    iterator.remove();
                }
            }
        }
    }

    private record AttemptRecord(int attempts, long firstAttemptEpochSeconds) {
    }
}
