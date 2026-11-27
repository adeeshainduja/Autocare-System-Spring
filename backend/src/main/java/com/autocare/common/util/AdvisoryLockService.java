package com.autocare.common.util;

import com.autocare.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;

/**
 * Multi-instance database advisory locking using MySQL GET_LOCK / RELEASE_LOCK
 * on a dedicated session connection so transactions commit before locks are released.
 */
@Service
public class AdvisoryLockService {

    private static final int LOCK_TIMEOUT_SECONDS = 10;

    private final DataSource dataSource;

    public AdvisoryLockService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <T> T executeWithLocks(List<String> rawKeys, Supplier<T> action) {
        List<String> lockNames = rawKeys.stream()
                .filter(k -> k != null && !k.isBlank())
                .map(this::hashLockName)
                .distinct()
                .sorted()
                .toList();

        if (lockNames.isEmpty()) {
            return action.get();
        }

        List<String> acquired = new ArrayList<>();
        try (Connection conn = dataSource.getConnection()) {
            for (String lockName : lockNames) {
                acquireLock(conn, lockName);
                acquired.add(lockName);
            }
            try {
                return action.get();
            } finally {
                // Release in reverse order after action/transaction commits
                Collections.reverse(acquired);
                for (String lockName : acquired) {
                    releaseLockQuietly(conn, lockName);
                }
            }
        } catch (SQLException ex) {
            throw new ApiException("Unable to coordinate concurrent registration lock.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private void acquireLock(Connection conn, String lockName) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT GET_LOCK(?, ?)")) {
            ps.setString(1, lockName);
            ps.setInt(2, LOCK_TIMEOUT_SECONDS);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) {
                    throw new ApiException(
                            "System is busy processing a matching registration. Please retry.",
                            HttpStatus.CONFLICT
                    );
                }
            }
        }
    }

    private void releaseLockQuietly(Connection conn, String lockName) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            ps.setString(1, lockName);
            ps.executeQuery();
        } catch (SQLException ignored) {
            // Connection close also releases MySQL session locks
        }
    }

    private String hashLockName(String rawKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawKey.getBytes(StandardCharsets.UTF_8));
            // MySQL 8 limits GET_LOCK names to 64 characters
            return "ac_" + HexFormat.of().formatHex(hash).substring(0, 56);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
