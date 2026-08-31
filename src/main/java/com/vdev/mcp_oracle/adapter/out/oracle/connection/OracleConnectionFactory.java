package com.vdev.mcp_oracle.adapter.out.oracle.connection;

import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

/**
 * Factory responsible for building Hikari connection pools and executing
 * temporary connectivity probes for Oracle databases.
 */
@Component
public class OracleConnectionFactory {

    private static final Logger log = LoggerFactory.getLogger(OracleConnectionFactory.class);

    private static final String ORACLE_DRIVER_CLASS_NAME = "oracle.jdbc.OracleDriver";
    private static final int DEFAULT_PORT = 1521;
    private static final int DEFAULT_MAX_POOL_SIZE = 10;
    private static final int DEFAULT_PROBE_TIMEOUT_SECONDS = 5;

    /**
     * Builds a HikariDataSource pool for the given profile and secret.
     *
     * @param profile the connection profile
     * @param secret the secret containing password credentials
     * @return a configured HikariDataSource
     */
    public HikariDataSource createDataSource(ConnectionProfile profile, Secret secret) {
        String jdbcUrl = resolveJdbcUrl(profile);
        HikariConfig config = new HikariConfig();
        config.setPoolName("mcp-oracle-pool-" + profile.id());
        config.setDriverClassName(ORACLE_DRIVER_CLASS_NAME);
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(profile.username());
        if (secret != null && !secret.isEmpty()) {
            config.setPassword(new String(secret.reveal()));
        }
        config.setMaximumPoolSize(DEFAULT_MAX_POOL_SIZE);
        config.setConnectionTimeout(30000);
        config.setValidationTimeout(5000);

        if (profile.connectionProperties() != null) {
            for (Map.Entry<String, String> entry : profile.connectionProperties().entrySet()) {
                config.addDataSourceProperty(entry.getKey(), entry.getValue());
            }
        }

        return new HikariDataSource(config);
    }

    /**
     * Executes an isolated, temporary connectivity probe against the target database.
     *
     * @param profile the connection profile to test
     * @param secret the secret containing password credentials
     * @return the test outcome
     */
    public ConnectionTestOutcome testConnection(ConnectionProfile profile, Secret secret) {
        String jdbcUrl = resolveJdbcUrl(profile);
        String username = profile.username();
        String password = (secret != null && !secret.isEmpty()) ? new String(secret.reveal()) : null;

        DriverManager.setLoginTimeout(DEFAULT_PROBE_TIMEOUT_SECONDS);
        try (Connection conn = DriverManager.getConnection(jdbcUrl, username, password);
             Statement stmt = conn.createStatement()) {

            stmt.setQueryTimeout(DEFAULT_PROBE_TIMEOUT_SECONDS);
            stmt.execute("SELECT 1 FROM DUAL");

            String databaseProduct = conn.getMetaData().getDatabaseProductName();
            String databaseVersion = conn.getMetaData().getDatabaseProductVersion();
            String dbIdentifier = (databaseProduct != null ? databaseProduct : "Oracle Database");
            if (databaseVersion != null && !databaseVersion.isBlank()) {
                dbIdentifier += " " + databaseVersion;
            }

            return new ConnectionTestOutcome(true, dbIdentifier, null);
        } catch (SQLException ex) {
            log.warn("Oracle connection probe failed for profile '{}': {}", profile.id(), ex.getMessage());
            String errorType = categorizeSqlException(ex);
            return new ConnectionTestOutcome(false, null, errorType);
        } catch (Exception ex) {
            log.warn("Unexpected error during Oracle connection probe for profile '{}'", profile.id(), ex);
            return new ConnectionTestOutcome(false, null, "DATABASE_ERROR");
        }
    }

    /**
     * Resolves the Oracle JDBC URL from profile fields.
     */
    public String resolveJdbcUrl(ConnectionProfile profile) {
        if (profile.connectionUrl() != null && !profile.connectionUrl().isBlank()) {
            return profile.connectionUrl().trim();
        }

        String host = profile.host() != null ? profile.host().trim() : "localhost";
        int port = (profile.port() != null && profile.port() > 0) ? profile.port() : DEFAULT_PORT;

        if (profile.serviceName() != null && !profile.serviceName().isBlank()) {
            return "jdbc:oracle:thin:@//" + host + ":" + port + "/" + profile.serviceName().trim();
        } else if (profile.sid() != null && !profile.sid().isBlank()) {
            return "jdbc:oracle:thin:@" + host + ":" + port + ":" + profile.sid().trim();
        } else {
            return "jdbc:oracle:thin:@//" + host + ":" + port + "/";
        }
    }

    private String categorizeSqlException(SQLException ex) {
        int errorCode = ex.getErrorCode();
        String sqlState = ex.getSQLState();
        String message = ex.getMessage() != null ? ex.getMessage() : "";

        // ORA-01017: invalid username/password
        if (errorCode == 1017 || message.contains("ORA-01017")) {
            return "INVALID_CREDENTIALS";
        }
        // ORA-12514, ORA-12505: listener does not know service/SID
        if (errorCode == 12514 || errorCode == 12505 || message.contains("ORA-12514") || message.contains("ORA-12505")) {
            return "SERVICE_NOT_FOUND";
        }
        // Network / I/O errors
        if (errorCode == 12170 || errorCode == 17002 || message.contains("ORA-12170") || message.contains("The Network Adapter could not establish the connection") || "08006".equals(sqlState) || "08001".equals(sqlState)) {
            return "NETWORK_ERROR";
        }

        return "DATABASE_ERROR";
    }
}
