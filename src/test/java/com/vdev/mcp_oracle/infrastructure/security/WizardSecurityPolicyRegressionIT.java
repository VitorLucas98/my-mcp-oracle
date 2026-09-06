package com.vdev.mcp_oracle.infrastructure.security;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.application.port.in.setup.CompleteSetupUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.SaveOracleConnectionUseCase;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@DisplayName("WizardSecurityPolicyRegressionIT - Security Policy Enforcement on Wizard DB")
class WizardSecurityPolicyRegressionIT {

    @Container
    static OracleContainer oracle = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("secuser")
            .withPassword("secpass");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("oracle.security.allowed-schemas", () -> "SECUSER");
        registry.add("oracle.security.denied-tables", () -> "SECUSER.CREDIT_CARDS");
    }

    @Autowired
    private SaveOracleConnectionUseCase saveOracleConnectionUseCase;

    @Autowired
    private CompleteSetupUseCase completeSetupUseCase;

    @Autowired
    private ExecuteQueryTool executeQueryTool;

    @BeforeAll
    static void setupSchema() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                oracle.getJdbcUrl(), oracle.getUsername(), oracle.getPassword());
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("CREATE TABLE sec_items (id NUMBER, val VARCHAR2(50))");
        jdbcTemplate.execute("CREATE TABLE credit_cards (id NUMBER, card_num VARCHAR2(50))");
        jdbcTemplate.execute("INSERT INTO sec_items VALUES (1, 'Secret Document')");
    }

    @BeforeAll
    static void initWizardConnection(@Autowired SaveOracleConnectionUseCase saveOracleConnectionUseCase,
                                     @Autowired CompleteSetupUseCase completeSetupUseCase) {
        OracleConnectionProfile profile = new OracleConnectionProfile(
                "sec-wizard-profile",
                "Security Wizard DB",
                oracle.getHost(),
                oracle.getOraclePort(),
                OracleConnectionType.DIRECT_URL,
                null,
                null,
                oracle.getJdbcUrl(),
                oracle.getUsername(),
                Secret.of(oracle.getPassword()),
                "SECUSER"
        );
        saveOracleConnectionUseCase.saveOracleConnection(profile);
        completeSetupUseCase.completeSetup();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "DROP TABLE secuser.sec_items",
            "UPDATE secuser.sec_items SET val = 'Hacked' WHERE id = 1",
            "DELETE FROM secuser.sec_items WHERE id = 1",
            "INSERT INTO secuser.sec_items VALUES (2, 'Malicious')",
            "ALTER TABLE secuser.sec_items ADD (col2 VARCHAR2(10))",
            "TRUNCATE TABLE secuser.sec_items"
    })
    @DisplayName("Prohibited DML/DDL statements are strictly rejected before DB execution")
    void shouldRejectProhibitedSqlOperations(String sql) {
        ExecuteQueryResponse response = executeQueryTool.executeQuery(new ExecuteQueryRequest(sql, null));
        assertNotNull(response.error());
        assertThat(response.error().errorCode().name()).isIn("INVALID_SQL", "UNSUPPORTED_SQL_COMMAND");
    }

    @Test
    @DisplayName("Denied table access is blocked by AccessPolicy")
    void shouldBlockAccessToDeniedTable() {
        ExecuteQueryResponse response = executeQueryTool.executeQuery(
                new ExecuteQueryRequest("SELECT id, card_num FROM secuser.credit_cards", null));
        assertNotNull(response.error());
        assertThat(response.error().errorCode().name()).isEqualTo("UNAUTHORIZED_TABLE");
    }

    @Test
    @DisplayName("Unauthorized schema access is blocked")
    void shouldBlockAccessToUnauthorizedSchema() {
        ExecuteQueryResponse response = executeQueryTool.executeQuery(
                new ExecuteQueryRequest("SELECT * FROM sys.all_users", null));
        assertNotNull(response.error());
        assertThat(response.error().errorCode().name()).isEqualTo("UNAUTHORIZED_SCHEMA");
    }

    @Test
    @DisplayName("Permitted read-only SELECT query succeeds")
    void shouldAllowPermittedSelectQuery() {
        ExecuteQueryResponse response = executeQueryTool.executeQuery(
                new ExecuteQueryRequest("SELECT id, val FROM secuser.sec_items WHERE id = 1", null));
        assertNull(response.error());
        assertEquals(1, response.rowCount());
        assertEquals("Secret Document", response.rows().get(0).get("VAL"));
    }
}
