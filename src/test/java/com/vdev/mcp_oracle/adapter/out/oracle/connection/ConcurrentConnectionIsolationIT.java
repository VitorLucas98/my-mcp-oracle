package com.vdev.mcp_oracle.adapter.out.oracle.connection;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.RegisterConnectionRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.RegisterConnectionResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.RegisterConnectionTool;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test verifying thread-safe concurrent profile isolation, metrics tagging,
 * and zero secret leakage under high concurrency with virtual threads (User Story 4, T046).
 */
@SpringBootTest
@Testcontainers
class ConcurrentConnectionIsolationIT {

    @Container
    static OracleContainer oracleA = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("testuser")
            .withPassword("testpassA");

    @Container
    static OracleContainer oracleB = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("testuser")
            .withPassword("testpassB");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", oracleA::getJdbcUrl);
        registry.add("spring.datasource.username", oracleA::getUsername);
        registry.add("spring.datasource.password", oracleA::getPassword);
        registry.add("oracle.security.allowed-schemas", () -> "TESTUSER");
    }

    @Autowired
    private RegisterConnectionTool registerTool;

    @Autowired
    private ExecuteQueryTool executeQueryTool;

    @Autowired
    private MeterRegistry meterRegistry;

    @BeforeAll
    static void setupDatabases() {
        DriverManagerDataSource dsA = new DriverManagerDataSource(
                oracleA.getJdbcUrl(), oracleA.getUsername(), oracleA.getPassword());
        JdbcTemplate jdbcA = new JdbcTemplate(dsA);
        jdbcA.execute("CREATE TABLE concurrent_a (id NUMBER, name VARCHAR2(50))");
        jdbcA.execute("INSERT INTO concurrent_a VALUES (100, 'Profile-A-Data')");

        DriverManagerDataSource dsB = new DriverManagerDataSource(
                oracleB.getJdbcUrl(), oracleB.getUsername(), oracleB.getPassword());
        JdbcTemplate jdbcB = new JdbcTemplate(dsB);
        jdbcB.execute("CREATE TABLE concurrent_b (id NUMBER, name VARCHAR2(50))");
        jdbcB.execute("INSERT INTO concurrent_b VALUES (200, 'Profile-B-Data')");
    }

    @Test
    @DisplayName("Verify concurrent isolation and metric tagging using virtual threads across multiple profiles")
    void testConcurrentProfileIsolationAndMetrics() throws Exception {
        // 1. Register profiles
        RegisterConnectionResponse regA = registerTool.registerConnection(new RegisterConnectionRequest(
                "profile-a", "Profile A", null, null, null, null,
                oracleA.getJdbcUrl(), oracleA.getUsername(), oracleA.getPassword(), "TESTUSER", null
        ));
        assertNull(regA.error());

        RegisterConnectionResponse regB = registerTool.registerConnection(new RegisterConnectionRequest(
                "profile-b", "Profile B", null, null, null, null,
                oracleB.getJdbcUrl(), oracleB.getUsername(), oracleB.getPassword(), "TESTUSER", null
        ));
        assertNull(regB.error());

        // 2. Issue concurrent queries targeting distinct profiles simultaneously using virtual threads
        int concurrency = 40;
        List<Callable<Boolean>> tasks = new ArrayList<>();

        for (int i = 0; i < concurrency; i++) {
            final int index = i;
            if (index % 2 == 0) {
                tasks.add(() -> {
                    ExecuteQueryResponse resp = executeQueryTool.executeQuery(new ExecuteQueryRequest(
                            "SELECT id, name FROM testuser.concurrent_a", "profile-a"));
                    assertNull(resp.error(), "Query to profile-a should not error");
                    assertEquals(1, resp.rowCount());
                    assertEquals("Profile-A-Data", resp.rows().get(0).get("NAME"));
                    return true;
                });
            } else {
                tasks.add(() -> {
                    ExecuteQueryResponse resp = executeQueryTool.executeQuery(new ExecuteQueryRequest(
                            "SELECT id, name FROM testuser.concurrent_b", "profile-b"));
                    assertNull(resp.error(), "Query to profile-b should not error");
                    assertEquals(1, resp.rowCount());
                    assertEquals("Profile-B-Data", resp.rows().get(0).get("NAME"));
                    return true;
                });
            }
        }

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> futures = executor.invokeAll(tasks);
            for (Future<Boolean> future : futures) {
                assertTrue(future.get(), "Each concurrent query task must complete successfully");
            }
        }

        // 3. Verify Metric tags reflect profile-a and profile-b with no secret leakage
        double invocationsA = meterRegistry.find("mcp.tool.invocations")
                .tag("connection", "profile-a")
                .counters().stream().mapToDouble(c -> c.count()).sum();
        double invocationsB = meterRegistry.find("mcp.tool.invocations")
                .tag("connection", "profile-b")
                .counters().stream().mapToDouble(c -> c.count()).sum();

        assertTrue(invocationsA >= concurrency / 2, "profile-a metrics should record invocations");
        assertTrue(invocationsB >= concurrency / 2, "profile-b metrics should record invocations");

        // Verify query executions metrics
        double executionsA = meterRegistry.find("query.executions")
                .tag("connection", "profile-a")
                .counters().stream().mapToDouble(c -> c.count()).sum();
        double executionsB = meterRegistry.find("query.executions")
                .tag("connection", "profile-b")
                .counters().stream().mapToDouble(c -> c.count()).sum();

        assertTrue(executionsA >= concurrency / 2, "profile-a query.executions recorded");
        assertTrue(executionsB >= concurrency / 2, "profile-b query.executions recorded");

        // 4. Verify no password or secret leaks in metric tags
        meterRegistry.getMeters().forEach(meter -> {
            for (Tag tag : meter.getId().getTags()) {
                assertFalse(tag.getValue().contains("testpassA"), "Password A must not appear in metric tags");
                assertFalse(tag.getValue().contains("testpassB"), "Password B must not appear in metric tags");
            }
        });
    }
}
