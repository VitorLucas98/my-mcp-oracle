package com.vdev.mcp_oracle.adapter.out.oracle.metadata;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.service.FindColumnsService;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.connection.ConnectionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testcontainers integration test for {@link OracleMetadataAdapter#findTablesByColumn}
 * (task T049, spec Acceptance Scenarios US4.1–US4.3).
 */
@SpringBootTest
@Testcontainers
public class OracleMetadataAdapterFindColumnsIT {

    @Container
    static OracleContainer oracle = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("testuser")
            .withPassword("testpass")
            .withCopyFileToContainer(
                    MountableFile.forClasspathResource("init.sql"),
                    "/container-entrypoint-initdb.d/init.sql"
            );

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", oracle::getJdbcUrl);
        registry.add("spring.datasource.username", oracle::getUsername);
        registry.add("spring.datasource.password", oracle::getPassword);
    }

    @Autowired
    private OracleMetadataAdapter adapter;

    @Autowired
    private ConnectionManager connectionManager;

    private static final AuditPort auditPort = Mockito.mock(AuditPort.class);
    private final ConnectionContext context = new ConnectionContext("default");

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

    // -------------------------------------------------------------------------
    // Adapter-level tests
    // -------------------------------------------------------------------------

    @Test
    void adapter_findTablesByColumn_returnsAllMatchingTables() {
        List<TableInfo> result = adapter.findTablesByColumn(context, "EMPLOYEE_ID");

        boolean hasEmployees = result.stream()
                .anyMatch(t -> "TESTUSER".equals(t.schema()) && "EMPLOYEES".equals(t.tableName()));
        boolean hasContracts = result.stream()
                .anyMatch(t -> "TESTUSER".equals(t.schema()) && "CONTRACTS".equals(t.tableName()));

        assertTrue(hasEmployees, "Adapter should find TESTUSER.EMPLOYEES for EMPLOYEE_ID");
        assertTrue(hasContracts, "Adapter should find TESTUSER.CONTRACTS for EMPLOYEE_ID");
    }

    @Test
    void adapter_findTablesByColumn_caseInsensitive() {
        List<TableInfo> upperResult = adapter.findTablesByColumn(context, "EMPLOYEE_ID");
        List<TableInfo> lowerResult = adapter.findTablesByColumn(context, "employee_id");

        assertFalse(upperResult.isEmpty(), "Upper-case search should return results");
        assertEquals(upperResult.size(), lowerResult.size(),
                "Lower-case and upper-case searches should return the same number of tables");

        upperResult.forEach(upper ->
                assertTrue(lowerResult.stream().anyMatch(
                        lower -> lower.schema().equals(upper.schema())
                                && lower.tableName().equals(upper.tableName())
                ), "Every table from upper-case search must appear in lower-case search"));
    }

    // -------------------------------------------------------------------------
    // Service-level tests (adapter + AccessPolicy filter)
    // -------------------------------------------------------------------------

    @Test
    void service_findColumns_multiTableMatch_returnsAll() {
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        FindColumnsService service = new FindColumnsService(adapter, policyProvider, auditPort, connectionManager);

        List<TableInfo> result = service.findColumns("EMPLOYEE_ID");

        boolean hasEmployees = result.stream()
                .anyMatch(t -> "EMPLOYEES".equals(t.tableName()));
        boolean hasContracts = result.stream()
                .anyMatch(t -> "CONTRACTS".equals(t.tableName()));

        assertTrue(hasEmployees, "Service should return EMPLOYEES for EMPLOYEE_ID");
        assertTrue(hasContracts, "Service should return CONTRACTS for EMPLOYEE_ID");
    }

    @Test
    void service_findColumns_columnOnlyInBlockedTable_returnsEmpty() {
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Set.of("TESTUSER.SALARIES"),
                Collections.emptySet()
        );
        FindColumnsService service = new FindColumnsService(adapter, policyProvider, auditPort, connectionManager);

        List<TableInfo> result = service.findColumns("SALARY_AMOUNT");

        assertTrue(result.isEmpty(),
                "SALARY_AMOUNT exists only in a denied table; result must be empty");
    }

    @Test
    void service_findColumns_caseInsensitive_sameResult() {
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        FindColumnsService service = new FindColumnsService(adapter, policyProvider, auditPort, connectionManager);

        List<TableInfo> upper = service.findColumns("EMPLOYEE_ID");
        List<TableInfo> lower = service.findColumns("employee_id");

        assertEquals(upper.size(), lower.size(),
                "Case-insensitive search must return the same number of tables");
    }
}
