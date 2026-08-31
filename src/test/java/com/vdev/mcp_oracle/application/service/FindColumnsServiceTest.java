package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link FindColumnsService} covering spec Acceptance Scenarios US4.1–US4.3.
 */
class FindColumnsServiceTest {

    private MetadataPort metadataPort;
    private AccessPolicyProvider accessPolicyProvider;
    private AuditPort auditPort;
    private ConnectionManagementPort connectionManagementPort;
    private FindColumnsService findColumnsService;

    @BeforeEach
    void setUp() {
        metadataPort = mock(MetadataPort.class);
        accessPolicyProvider = mock(AccessPolicyProvider.class);
        auditPort = mock(AuditPort.class);
        connectionManagementPort = mock(ConnectionManagementPort.class);
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.of("default"));
        when(connectionManagementPort.exists("default")).thenReturn(true);

        findColumnsService = new FindColumnsService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort);
    }

    /**
     * US4.1 — Column present in several authorized tables returns all of them.
     */
    @Test
    void findColumns_columnInMultipleAuthorizedTables_returnsAll() {
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findTablesByColumn(any(), eq("EMPLOYEE_ID"))).thenReturn(List.of(
                new TableInfo("APP", "CONTRACTS"),
                new TableInfo("APP", "CONTRACT_AMENDMENTS")
        ));

        List<TableInfo> result = findColumnsService.findColumns("EMPLOYEE_ID");

        assertEquals(2, result.size());
        assertTrue(result.stream().anyMatch(t -> t.tableName().equals("CONTRACTS")));
        assertTrue(result.stream().anyMatch(t -> t.tableName().equals("CONTRACT_AMENDMENTS")));
        verify(auditPort).logEvent(any());
    }

    /**
     * US4.2 — Column only in a blocked table returns no match.
     */
    @Test
    void findColumns_columnOnlyInBlockedTable_returnsEmpty() {
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Set.of("APP.SALARIES"), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findTablesByColumn(any(), eq("SALARY_AMOUNT"))).thenReturn(List.of(
                new TableInfo("APP", "SALARIES") // denied
        ));

        List<TableInfo> result = findColumnsService.findColumns("SALARY_AMOUNT");

        assertTrue(result.isEmpty(), "Blocked table should be excluded — result must be empty");
        verify(auditPort).logEvent(any());
    }

    /**
     * US4.3 — Case-insensitive search matches consistently.
     */
    @Test
    void findColumns_caseInsensitiveSearch_matchesConsistently() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        TableInfo expected = new TableInfo("HR", "EMPLOYEES");
        when(metadataPort.findTablesByColumn(any(), eq("employee_id"))).thenReturn(List.of(expected));
        when(metadataPort.findTablesByColumn(any(), eq("EMPLOYEE_ID"))).thenReturn(List.of(expected));

        List<TableInfo> lowerResult = findColumnsService.findColumns("employee_id");
        List<TableInfo> upperResult = findColumnsService.findColumns("EMPLOYEE_ID");

        assertEquals(1, lowerResult.size());
        assertEquals(1, upperResult.size());
        assertEquals(lowerResult.get(0).tableName(), upperResult.get(0).tableName());
    }

    /**
     * Blank column name must throw InvalidToolInputException (contract: INVALID_INPUT).
     */
    @Test
    void findColumns_blankColumnName_throwsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class,
                () -> findColumnsService.findColumns("   "));
        verify(metadataPort, never()).findTablesByColumn(any(), any());
    }

    /**
     * Null column name must throw InvalidToolInputException (contract: INVALID_INPUT).
     */
    @Test
    void findColumns_nullColumnName_throwsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class,
                () -> findColumnsService.findColumns(null));
        verify(metadataPort, never()).findTablesByColumn(any(), any());
    }

    /**
     * Table from an unauthorized schema is excluded even if the adapter returns it.
     */
    @Test
    void findColumns_unauthorizedSchemaTable_excluded() {
        AccessPolicy policy = new AccessPolicy(Set.of("ALLOWED"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findTablesByColumn(any(), eq("COL"))).thenReturn(List.of(
                new TableInfo("ALLOWED", "TABLE_A"),
                new TableInfo("FORBIDDEN", "TABLE_B")
        ));

        List<TableInfo> result = findColumnsService.findColumns("COL");

        assertEquals(1, result.size());
        assertEquals("TABLE_A", result.get(0).tableName());
    }

    /**
     * Malformed column name (injection attempt) must throw InvalidToolInputException.
     */
    @Test
    void findColumns_malformedColumnName_throwsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class,
                () -> findColumnsService.findColumns("NR_GTM; DROP TABLE USERS"));
        assertThrows(InvalidToolInputException.class,
                () -> findColumnsService.findColumns("\"NR_GTM\""));
        verify(metadataPort, never()).findTablesByColumn(any(), any());
    }

    /**
     * Audit event is always emitted — even when result is empty.
     */
    @Test
    void findColumns_auditEventAlwaysEmitted() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
        when(metadataPort.findTablesByColumn(any(), any())).thenReturn(Collections.emptyList());

        findColumnsService.findColumns("SOME_COL");

        verify(auditPort, times(1)).logEvent(any());
    }
}
