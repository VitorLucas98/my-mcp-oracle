package com.vdev.mcp_oracle.adapter.out.oracle.query;

import com.vdev.mcp_oracle.domain.exception.QueryTimeoutException;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.connection.ConnectionManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
public class OracleQueryAdapterIT {

    @Container
    static OracleContainer oracle = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("testuser")
            .withPassword("testpass");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", oracle::getJdbcUrl);
        registry.add("spring.datasource.username", oracle::getUsername);
        registry.add("spring.datasource.password", oracle::getPassword);
    }

    @Autowired
    private OracleQueryAdapter adapter;

    @Autowired
    private ConnectionManager connectionManager;

    private final ConnectionContext context = new ConnectionContext("default");

    private static final AccessPolicy POLICY =
            new AccessPolicy(Set.of("TESTUSER"), Collections.emptySet(), Collections.emptySet());

    @BeforeAll
    static void setup(@Autowired JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute("CREATE TABLE query_adapter_it (id NUMBER, name VARCHAR2(50))");
        jdbcTemplate.execute("INSERT INTO query_adapter_it VALUES (1, 'Alice')");
        jdbcTemplate.execute("INSERT INTO query_adapter_it VALUES (2, 'Bob')");
        jdbcTemplate.execute("INSERT INTO query_adapter_it VALUES (3, 'Carol')");
        jdbcTemplate.execute("INSERT INTO query_adapter_it VALUES (4, 'Dave')");
        jdbcTemplate.execute("INSERT INTO query_adapter_it VALUES (5, 'Erin')");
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
    void execute_validSelect_returnsStructuredRows() {
        QueryResult result = adapter.execute(
                context, "SELECT id, name FROM query_adapter_it ORDER BY id", 100, 30, POLICY);

        assertEquals(2, result.columns().size());
        assertEquals(5, result.rows().size());
        assertEquals(5, result.metadata().rowCount());
        assertFalse(result.metadata().resultLimited());

        BigDecimal firstId = (BigDecimal) result.rows().get(0).values().get("ID");
        assertEquals(0, firstId.compareTo(BigDecimal.ONE));
        assertEquals("Alice", result.rows().get(0).values().get("NAME"));
    }

    @Test
    void execute_resultExceedingMaxRows_truncatedWithResultLimitedTrue() {
        QueryResult result = adapter.execute(
                context, "SELECT id, name FROM query_adapter_it ORDER BY id", 3, 30, POLICY);

        assertEquals(3, result.rows().size());
        assertEquals(3, result.metadata().rowCount());
        assertTrue(result.metadata().resultLimited());
    }

    @Test
    void execute_slowQuery_throwsQueryTimeoutException() {
        String slowSql = "SELECT COUNT(*) FROM "
                + "(SELECT 1 FROM DUAL CONNECT BY LEVEL <= 100000) a, "
                + "(SELECT 1 FROM DUAL CONNECT BY LEVEL <= 100000) b";

        assertThrows(QueryTimeoutException.class, () -> adapter.execute(context, slowSql, 100, 1, POLICY));
    }
}
