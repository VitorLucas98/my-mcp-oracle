package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ListTablesServiceTest {

    private MetadataPort metadataPort;
    private AccessPolicyProvider accessPolicyProvider;
    private AuditPort auditPort;
    private ListTablesService listTablesService;

    @BeforeEach
    void setUp() {
        metadataPort = mock(MetadataPort.class);
        accessPolicyProvider = mock(AccessPolicyProvider.class);
        auditPort = mock(AuditPort.class);
        listTablesService = new ListTablesService(metadataPort, accessPolicyProvider, auditPort);
    }

    @Test
    void listTables_onlyAllowedSchemaTablesReturned() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findTables(Set.of("HR"))).thenReturn(List.of(
                new TableInfo("HR", "EMPLOYEES"),
                new TableInfo("FINANCE", "INVOICES") // Should be filtered out by policy, though port shouldn't return it
        ));

        List<TableInfo> result = listTablesService.listTables();

        assertEquals(1, result.size());
        assertEquals("HR", result.get(0).schema());
        assertEquals("EMPLOYEES", result.get(0).tableName());
        
        verify(auditPort).logEvent(any());
    }

    @Test
    void listTables_deniedTableExcluded() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findTables(Set.of("HR"))).thenReturn(List.of(
                new TableInfo("HR", "EMPLOYEES"),
                new TableInfo("HR", "SALARIES") // Denied
        ));

        List<TableInfo> result = listTablesService.listTables();

        assertEquals(1, result.size());
        assertEquals("EMPLOYEES", result.get(0).tableName());
    }

    @Test
    void listTables_emptyAllowedSchemas_returnsEmptyResult() {
        AccessPolicy policy = new AccessPolicy(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        List<TableInfo> result = listTablesService.listTables();

        assertTrue(result.isEmpty());
        verify(metadataPort, never()).findTables(any());
    }
}
