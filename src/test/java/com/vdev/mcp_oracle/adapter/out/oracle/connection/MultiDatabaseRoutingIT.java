package com.vdev.mcp_oracle.adapter.out.oracle.connection;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.*;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.*;
import com.vdev.mcp_oracle.domain.model.TableInfo;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test verifying dynamic routing and isolation across multiple Oracle database profiles (User Story 2, T030).
 * Uses two independent Testcontainers Oracle instances to verify that activating a connection or passing explicit connectionId
 * correctly isolates metadata discovery, description, and query execution without cross-contamination.
 */
@SpringBootTest
@Testcontainers
class MultiDatabaseRoutingIT {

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
        // Dummy default properties; profiles are dynamically registered and used
        registry.add("spring.datasource.url", oracleA::getJdbcUrl);
        registry.add("spring.datasource.username", oracleA::getUsername);
        registry.add("spring.datasource.password", oracleA::getPassword);
        registry.add("oracle.security.allowed-schemas", () -> "TESTUSER");
    }

    @Autowired
    private RegisterConnectionTool registerTool;

    @Autowired
    private ActivateConnectionTool activateTool;

    @Autowired
    private ListTablesTool listTablesTool;

    @Autowired
    private DescribeTableTool describeTableTool;

    @Autowired
    private FindColumnsTool findColumnsTool;

    @Autowired
    private ExecuteQueryTool executeQueryTool;

    @BeforeAll
    static void setupDatabases() {
        // Initialize Schema in Oracle A
        DriverManagerDataSource dsA = new DriverManagerDataSource(
                oracleA.getJdbcUrl(), oracleA.getUsername(), oracleA.getPassword());
        JdbcTemplate jdbcA = new JdbcTemplate(dsA);
        jdbcA.execute("CREATE TABLE db_a_orders (order_id NUMBER, order_desc VARCHAR2(100))");
        jdbcA.execute("INSERT INTO db_a_orders VALUES (101, 'Order from Database A')");

        // Initialize Schema in Oracle B
        DriverManagerDataSource dsB = new DriverManagerDataSource(
                oracleB.getJdbcUrl(), oracleB.getUsername(), oracleB.getPassword());
        JdbcTemplate jdbcB = new JdbcTemplate(dsB);
        jdbcB.execute("CREATE TABLE db_b_invoices (invoice_id NUMBER, invoice_desc VARCHAR2(100))");
        jdbcB.execute("INSERT INTO db_b_invoices VALUES (202, 'Invoice from Database B')");
    }

    @Test
    @DisplayName("Verify isolation and dynamic routing between two Oracle database instances")
    void testMultiDatabaseDynamicRoutingAndIsolation() {
        // 1. Register Profile A and Profile B
        RegisterConnectionResponse regA = registerTool.registerConnection(new RegisterConnectionRequest(
                "oracle-a", "Oracle A Instance", null, null, null, null,
                oracleA.getJdbcUrl(), oracleA.getUsername(), oracleA.getPassword(), "TESTUSER", null
        ));
        assertNull(regA.error());
        assertEquals("oracle-a", regA.id());

        RegisterConnectionResponse regB = registerTool.registerConnection(new RegisterConnectionRequest(
                "oracle-b", "Oracle B Instance", null, null, null, null,
                oracleB.getJdbcUrl(), oracleB.getUsername(), oracleB.getPassword(), "TESTUSER", null
        ));
        assertNull(regB.error());
        assertEquals("oracle-b", regB.id());

        // 2. Activate Profile A and verify active-fallback routing
        ActivateConnectionResponse actA = activateTool.activateConnection(new ActivateConnectionRequest("oracle-a"));
        assertNull(actA.error());
        assertTrue(actA.active());

        // 2a. list_tables routes to Oracle A
        ListTablesResponse tablesA = listTablesTool.listTables(new ListTablesRequest(null));
        assertNull(tablesA.error());
        List<String> tableNamesA = tablesA.tables().stream().map(TableInfo::tableName).toList();
        assertTrue(tableNamesA.contains("DB_A_ORDERS"), "Oracle A must contain DB_A_ORDERS");
        assertFalse(tableNamesA.contains("DB_B_INVOICES"), "Oracle A must NOT contain DB_B_INVOICES");

        // 2b. execute_query routes to Oracle A
        ExecuteQueryResponse queryA = executeQueryTool.executeQuery(new ExecuteQueryRequest(
                "SELECT order_id, order_desc FROM testuser.db_a_orders", null));
        assertNull(queryA.error());
        assertEquals(1, queryA.rowCount());
        assertEquals("Order from Database A", queryA.rows().get(0).get("ORDER_DESC"));

        // 2c. find_columns routes to Oracle A
        FindColumnsResponse columnsA = findColumnsTool.findColumns(new FindColumnsRequest("order_id", null));
        assertNull(columnsA.error());
        assertTrue(columnsA.tables().stream().anyMatch(t -> "DB_A_ORDERS".equals(t.tableName())));

        // 2d. describe_table routes to Oracle A
        DescribeTableResponse describeA = describeTableTool.describeTable(new DescribeTableRequest("TESTUSER", "DB_A_ORDERS", null));
        assertNull(describeA.error());
        assertEquals("DB_A_ORDERS", describeA.tableName());

        // 3. Activate Profile B and verify immediate switch (no restart, no cross-contamination)
        ActivateConnectionResponse actB = activateTool.activateConnection(new ActivateConnectionRequest("oracle-b"));
        assertNull(actB.error());
        assertTrue(actB.active());

        // 3a. list_tables now routes to Oracle B
        ListTablesResponse tablesB = listTablesTool.listTables(new ListTablesRequest(null));
        assertNull(tablesB.error());
        List<String> tableNamesB = tablesB.tables().stream().map(TableInfo::tableName).toList();
        assertTrue(tableNamesB.contains("DB_B_INVOICES"), "Oracle B must contain DB_B_INVOICES");
        assertFalse(tableNamesB.contains("DB_A_ORDERS"), "Oracle B must NOT contain DB_A_ORDERS");

        // 3b. execute_query now routes to Oracle B
        ExecuteQueryResponse queryB = executeQueryTool.executeQuery(new ExecuteQueryRequest(
                "SELECT invoice_id, invoice_desc FROM testuser.db_b_invoices", null));
        assertNull(queryB.error());
        assertEquals(1, queryB.rowCount());
        assertEquals("Invoice from Database B", queryB.rows().get(0).get("INVOICE_DESC"));

        // 4. Override active connection with explicit connectionId
        // Active is Profile B, but explicit request asks for Profile A
        ExecuteQueryResponse overrideQuery = executeQueryTool.executeQuery(new ExecuteQueryRequest(
                "SELECT order_id, order_desc FROM testuser.db_a_orders", "oracle-a"));
        assertNull(overrideQuery.error());
        assertEquals(1, overrideQuery.rowCount());
        assertEquals("Order from Database A", overrideQuery.rows().get(0).get("ORDER_DESC"));

        ListTablesResponse overrideTables = listTablesTool.listTables(new ListTablesRequest("oracle-a"));
        assertNull(overrideTables.error());
        assertTrue(overrideTables.tables().stream().anyMatch(t -> "DB_A_ORDERS".equals(t.tableName())));
    }
}
