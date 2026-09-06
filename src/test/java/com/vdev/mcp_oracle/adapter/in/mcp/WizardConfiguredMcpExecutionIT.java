package com.vdev.mcp_oracle.adapter.in.mcp;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListTablesRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListTablesResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListTablesTool;
import com.vdev.mcp_oracle.application.port.in.setup.CompleteSetupUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.SaveOracleConnectionUseCase;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
import com.vdev.mcp_oracle.domain.model.Secret;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@DisplayName("WizardConfiguredMcpExecutionIT - Wizard Active Connection Integration Test")
class WizardConfiguredMcpExecutionIT {

    @Container
    static OracleContainer oracle = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("wizarduser")
            .withPassword("wizardpass");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("oracle.security.allowed-schemas", () -> "WIZARDUSER");
    }

    @Autowired
    private SaveOracleConnectionUseCase saveOracleConnectionUseCase;

    @Autowired
    private CompleteSetupUseCase completeSetupUseCase;

    @Autowired
    private ListTablesTool listTablesTool;

    @Autowired
    private ExecuteQueryTool executeQueryTool;

    @BeforeAll
    static void setupSchema() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                oracle.getJdbcUrl(), oracle.getUsername(), oracle.getPassword());
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("CREATE TABLE wizard_products (product_id NUMBER, product_name VARCHAR2(100))");
        jdbcTemplate.execute("INSERT INTO wizard_products VALUES (101, 'Autonomous AI Agent')");
    }

    @Test
    @DisplayName("MCP tools execute queries against database configured via setup wizard")
    void shouldExecuteMcpToolsAgainstWizardConfiguredDatabase() {
        // 1. Simulate saving Oracle connection via Wizard
        OracleConnectionProfile profile = new OracleConnectionProfile(
                "wizard-oracle-profile",
                "Wizard Database",
                oracle.getHost(),
                oracle.getOraclePort(),
                OracleConnectionType.DIRECT_URL,
                null,
                null,
                oracle.getJdbcUrl(),
                oracle.getUsername(),
                Secret.of(oracle.getPassword()),
                "WIZARDUSER"
        );
        saveOracleConnectionUseCase.saveOracleConnection(profile);
        completeSetupUseCase.completeSetup();

        // 2. Invoke list_tables MCP tool
        ListTablesResponse tablesResponse = listTablesTool.listTables(new ListTablesRequest(null));
        assertNull(tablesResponse.error());
        List<String> tableNames = tablesResponse.tables().stream().map(TableInfo::tableName).toList();
        assertThat(tableNames).contains("WIZARD_PRODUCTS");

        // 3. Invoke execute_query MCP tool
        ExecuteQueryResponse queryResponse = executeQueryTool.executeQuery(
                new ExecuteQueryRequest("SELECT product_id, product_name FROM wizarduser.wizard_products", null));
        assertNull(queryResponse.error());
        assertEquals(1, queryResponse.rowCount());
        assertEquals("Autonomous AI Agent", queryResponse.rows().get(0).get("PRODUCT_NAME"));
    }
}
