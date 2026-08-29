package com.vdev.mcp_oracle.adapter.out.oracle.metadata;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.service.FindColumnsService;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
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
 *
 * <p>Scenarios tested:
 * <ul>
 *   <li><b>Multi-table match</b>: {@code EMPLOYEE_ID} exists in both {@code EMPLOYEES} and
 *       {@code CONTRACTS} → adapter returns both; service returns both when policy allows.</li>
 *   <li><b>Blocked-table exclusion</b>: {@code SALARY_AMOUNT} exists only in {@code SALARIES}
 *       (which is on the deny list) → service returns an empty list.</li>
 *   <li><b>Case-insensitivity</b>: searching for {@code employee_id} (lower-case) returns the
 *       same set of tables as {@code EMPLOYEE_ID} (upper-case).</li>
 * </ul>
 *
 * <p>The database schema is initialized from {@code init.sql} (classpath resource).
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

    private static final AuditPort auditPort = Mockito.mock(AuditPort.class);

    // -------------------------------------------------------------------------
    // Adapter-level tests
    // -------------------------------------------------------------------------

    /**
     * Adapter returns all tables containing the column, regardless of policy.
     * Both TESTUSER.EMPLOYEES and TESTUSER.CONTRACTS have EMPLOYEE_ID.
     */
    @Test
    void adapter_findTablesByColumn_returnsAllMatchingTables() {
        List<TableInfo> result = adapter.findTablesByColumn("EMPLOYEE_ID");

        boolean hasEmployees = result.stream()
                .anyMatch(t -> "TESTUSER".equals(t.schema()) && "EMPLOYEES".equals(t.tableName()));
        boolean hasContracts = result.stream()
                .anyMatch(t -> "TESTUSER".equals(t.schema()) && "CONTRACTS".equals(t.tableName()));

        assertTrue(hasEmployees, "Adapter should find TESTUSER.EMPLOYEES for EMPLOYEE_ID");
        assertTrue(hasContracts, "Adapter should find TESTUSER.CONTRACTS for EMPLOYEE_ID");
    }

    /**
     * US4.3 — Case-insensitive: searching in lower-case yields the same rows as upper-case.
     */
    @Test
    void adapter_findTablesByColumn_caseInsensitive() {
        List<TableInfo> upperResult = adapter.findTablesByColumn("EMPLOYEE_ID");
        List<TableInfo> lowerResult = adapter.findTablesByColumn("employee_id");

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

    /**
     * US4.1 — Multi-table match: column in several authorized tables returns all of them.
     */
    @Test
    void service_findColumns_multiTableMatch_returnsAll() {
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        FindColumnsService service = new FindColumnsService(adapter, policyProvider, auditPort);

        List<TableInfo> result = service.findColumns("EMPLOYEE_ID");

        boolean hasEmployees = result.stream()
                .anyMatch(t -> "EMPLOYEES".equals(t.tableName()));
        boolean hasContracts = result.stream()
                .anyMatch(t -> "CONTRACTS".equals(t.tableName()));

        assertTrue(hasEmployees, "Service should return EMPLOYEES for EMPLOYEE_ID");
        assertTrue(hasContracts, "Service should return CONTRACTS for EMPLOYEE_ID");
    }

    /**
     * US4.2 — Blocked-table exclusion: column only in a denied table → empty result.
     */
    @Test
    void service_findColumns_columnOnlyInBlockedTable_returnsEmpty() {
        // SALARY_AMOUNT exists only in TESTUSER.SALARIES, which is denied
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Set.of("TESTUSER.SALARIES"),
                Collections.emptySet()
        );
        FindColumnsService service = new FindColumnsService(adapter, policyProvider, auditPort);

        List<TableInfo> result = service.findColumns("SALARY_AMOUNT");

        assertTrue(result.isEmpty(),
                "SALARY_AMOUNT exists only in a denied table; result must be empty");
    }

    /**
     * US4.3 — Case-insensitive search at the service level: lower-case column name
     * returns the same tables as upper-case.
     */
    @Test
    void service_findColumns_caseInsensitive_sameResult() {
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        FindColumnsService service = new FindColumnsService(adapter, policyProvider, auditPort);

        List<TableInfo> upper = service.findColumns("EMPLOYEE_ID");
        List<TableInfo> lower = service.findColumns("employee_id");

        assertEquals(upper.size(), lower.size(),
                "Case-insensitive search must return the same number of tables");
    }
}
