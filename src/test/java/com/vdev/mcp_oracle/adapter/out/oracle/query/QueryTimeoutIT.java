package com.vdev.mcp_oracle.adapter.out.oracle.query;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.infrastructure.connection.ConnectionManager;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorCode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Verifies the configured query timeout (FR-015, spec Acceptance Scenario
 * US6.4) end-to-end through the full {@code execute_query} pipeline — the
 * {@link ExecuteQueryTool} response, not just the raw {@link OracleQueryAdapter}
 * exception — comes back as a safe {@code QUERY_TIMEOUT} error instead of the
 * request hanging or an exception escaping the tool boundary.
 */
@SpringBootTest
@Testcontainers
class QueryTimeoutIT {

    @Container
    static OracleContainer oracle = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("testuser")
            .withPassword("testpass");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", oracle::getJdbcUrl);
        registry.add("spring.datasource.username", oracle::getUsername);
        registry.add("spring.datasource.password", oracle::getPassword);
        registry.add("oracle.security.allowed-schemas", () -> "TESTUSER");
        registry.add("oracle.security.timeout-seconds", () -> "1");
    }

    @Autowired
    private ExecuteQueryTool executeQueryTool;

    @Autowired
    private ConnectionManager connectionManager;

    @BeforeAll
    static void setup(@Autowired JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute("CREATE TABLE query_timeout_it (id NUMBER)");
        jdbcTemplate.execute("INSERT INTO query_timeout_it VALUES (1)");
    }

    @BeforeEach
    void initProfile() {
        if (!connectionManager.exists("default")) {
            connectionManager.register(
                    new ConnectionProfile("default", "Default", null, null, null, null,
                            oracle.getJdbcUrl(), oracle.getUsername(), "TESTUSER", null),
                    Secret.of(oracle.getPassword())
            );
            connectionManager.activate("default");
        }
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void executeQuery_slowQuery_returnsQueryTimeoutErrorWithoutHangingOrCrashing() {
        String slowSql = "SELECT COUNT(*) FROM "
                + "(SELECT 1 FROM testuser.query_timeout_it CONNECT BY LEVEL <= 100000) a, "
                + "(SELECT 1 FROM testuser.query_timeout_it CONNECT BY LEVEL <= 100000) b";

        ExecuteQueryResponse response = executeQueryTool.executeQuery(new ExecuteQueryRequest(slowSql));

        assertNull(response.rows());
        assertNotNull(response.error());
        assertEquals(ErrorCode.QUERY_TIMEOUT, response.error().errorCode());
    }
}
