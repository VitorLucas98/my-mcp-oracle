package com.vdev.mcp_oracle.adapter.out.oracle;

import com.vdev.mcp_oracle.application.port.out.setup.OracleConnectivityPort;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Adapter implementing isolated Oracle database connectivity checks.
 */
@Component
public class OracleConnectivityAdapter implements OracleConnectivityPort {

    private static final Logger log = LoggerFactory.getLogger(OracleConnectivityAdapter.class);
    private static final int TIMEOUT_SECONDS = 5;

    @Override
    public ConnectionTestOutcome testConnectivity(OracleConnectionProfile profile) {
        if (profile == null) {
            return ConnectionTestOutcome.of(false, "Connection profile must not be null", 0L);
        }

        String jdbcUrl = profile.buildJdbcUrl();
        String username = profile.username();
        Secret passwordSecret = profile.password();
        String password = (passwordSecret != null && !passwordSecret.isEmpty())
                ? new String(passwordSecret.reveal())
                : "";

        long startTime = System.currentTimeMillis();
        DriverManager.setLoginTimeout(TIMEOUT_SECONDS);

        try (Connection conn = DriverManager.getConnection(jdbcUrl, username, password);
             Statement stmt = conn.createStatement()) {

            stmt.setQueryTimeout(TIMEOUT_SECONDS);
            stmt.execute("SELECT 1 FROM DUAL");

            long latencyMs = System.currentTimeMillis() - startTime;
            String product = conn.getMetaData().getDatabaseProductName();
            String version = conn.getMetaData().getDatabaseProductVersion();
            String dbInfo = (product != null ? product : "Oracle Database")
                    + (version != null && !version.isBlank() ? " (" + version + ")" : "");

            log.info("Oracle connectivity test succeeded in {}ms for profile '{}'", latencyMs, profile.profileId());
            return ConnectionTestOutcome.of(true, "Successfully connected to " + dbInfo, latencyMs);

        } catch (SQLException ex) {
            long latencyMs = System.currentTimeMillis() - startTime;
            String safeMessage = sanitizeOracleError(ex);
            log.warn("Oracle connectivity test failed after {}ms: {}", latencyMs, safeMessage);
            return ConnectionTestOutcome.of(false, "Connection failed: " + safeMessage, latencyMs);
        } catch (Exception ex) {
            long latencyMs = System.currentTimeMillis() - startTime;
            log.warn("Unexpected error during Oracle connectivity test after {}ms", latencyMs, ex);
            return ConnectionTestOutcome.of(false, "Connection failed: An unexpected error occurred while connecting to database", latencyMs);
        }
    }

    private String sanitizeOracleError(SQLException ex) {
        int errorCode = ex.getErrorCode();
        String message = ex.getMessage() != null ? ex.getMessage() : "";

        if (errorCode == 1017 || message.contains("ORA-01017")) {
            return "Invalid username or password (ORA-01017)";
        }
        if (errorCode == 12514 || message.contains("ORA-12514")) {
            return "Service name not recognized by listener (ORA-12514)";
        }
        if (errorCode == 12505 || message.contains("ORA-12505")) {
            return "SID not recognized by listener (ORA-12505)";
        }
        if (errorCode == 12170 || errorCode == 17002 || message.contains("ORA-12170") || message.contains("The Network Adapter could not establish the connection")) {
            return "Connection timed out or network adapter could not establish connection";
        }
        if (errorCode == 28000 || message.contains("ORA-28000")) {
            return "The account is locked (ORA-28000)";
        }
        if (errorCode == 28001 || message.contains("ORA-28001")) {
            return "The password has expired (ORA-28001)";
        }

        // Strip any potential sensitive text, return concise summary
        if (message.startsWith("ORA-")) {
            int endOfCode = message.indexOf(':');
            if (endOfCode > 0) {
                return message.substring(0, Math.min(message.length(), endOfCode + 80)).trim();
            }
        }
        return "Database error (" + (errorCode != 0 ? "Code: " + errorCode : "General SQL error") + ")";
    }
}
