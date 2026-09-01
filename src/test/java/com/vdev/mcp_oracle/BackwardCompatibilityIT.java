package com.vdev.mcp_oracle;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListConnectionsResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListTablesRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListTablesResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListConnectionsTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListTablesTool;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import org.junit.jupiter.api.BeforeAll;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies User Story 5: a Spec 001-era MCP client that never sends {@code connectionId}
 * keeps working unmodified because the legacy {@code spring.datasource.*} properties
 * (backed by {@code ORACLE_URL}/{@code ORACLE_USERNAME}/{@code ORACLE_PASSWORD}) are
 * automatically bootstrapped into an active {@code "default"} connection profile at startup.
 */
@SpringBootTest
@Testcontainers
class BackwardCompatibilityIT {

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
    }

    @Autowired
    private ListConnectionsTool listConnectionsTool;

    @Autowired
    private ListTablesTool listTablesTool;

    @Autowired
    private ExecuteQueryTool executeQueryTool;

    @BeforeAll
    static void setupSchema() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                oracle.getJdbcUrl(), oracle.getUsername(), oracle.getPassword());
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("CREATE TABLE legacy_orders (order_id NUMBER, order_desc VARCHAR2(100))");
        jdbcTemplate.execute("INSERT INTO legacy_orders VALUES (1, 'Legacy order')");
    }

    @Test
    void defaultConnectionIsBootstrappedAndActiveAtStartup() {
        ListConnectionsResponse connections = listConnectionsTool.listConnections();
        assertNull(connections.error());
        assertTrue(connections.connections().stream()
                .anyMatch(c -> "default".equals(c.id()) && c.active()));
    }

    @Test
    void legacyToolCallsWithoutConnectionIdRouteToDefaultProfile() {
        ListTablesResponse tables = listTablesTool.listTables(new ListTablesRequest(null));
        assertNull(tables.error());
        List<String> tableNames = tables.tables().stream().map(TableInfo::tableName).toList();
        assertTrue(tableNames.contains("LEGACY_ORDERS"));

        ExecuteQueryResponse query = executeQueryTool.executeQuery(
                new ExecuteQueryRequest("SELECT order_id, order_desc FROM testuser.legacy_orders", null));
        assertNull(query.error());
        assertEquals(1, query.rowCount());
        assertEquals("Legacy order", query.rows().get(0).get("ORDER_DESC"));
    }
}
