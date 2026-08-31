package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.model.ColumnMetadata;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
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

class DescribeTableServiceTest {

    private MetadataPort metadataPort;
    private AccessPolicyProvider accessPolicyProvider;
    private AuditPort auditPort;
    private ConnectionManagementPort connectionManagementPort;
    private DescribeTableService describeTableService;

    @BeforeEach
    void setUp() {
        metadataPort = mock(MetadataPort.class);
        accessPolicyProvider = mock(AccessPolicyProvider.class);
        auditPort = mock(AuditPort.class);
        connectionManagementPort = mock(ConnectionManagementPort.class);
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.of("default"));
        when(connectionManagementPort.exists("default")).thenReturn(true);

        describeTableService = new DescribeTableService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort);
    }

    @Test
    void describeTable_authorizedTable_returnsColumns() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        TableMetadata mockMetadata = new TableMetadata("HR", "EMPLOYEES", List.of(
                new ColumnMetadata("EMPLOYEE_ID", "NUMBER", 6, false, 1),
                new ColumnMetadata("FIRST_NAME", "VARCHAR2", 20, true, 2)
        ));
        when(metadataPort.describeTable(any(), eq("HR"), eq("EMPLOYEES"))).thenReturn(Optional.of(mockMetadata));

        Optional<TableMetadata> result = describeTableService.describeTable("HR", "EMPLOYEES");

        assertTrue(result.isPresent());
        assertEquals("HR", result.get().schema());
        assertEquals("EMPLOYEES", result.get().tableName());
        assertEquals(2, result.get().columns().size());
        assertEquals("EMPLOYEE_ID", result.get().columns().get(0).name());
        assertEquals(1, result.get().columns().get(0).ordinalPosition());

        verify(auditPort).logEvent(any());
    }

    @Test
    void describeTable_unqualifiedNameResolvedAcrossAllowedSchemas() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR", "FINANCE"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findSchemasContaining(any(), eq("EMPLOYEES"))).thenReturn(List.of("HR"));
        TableMetadata mockMetadata = new TableMetadata("HR", "EMPLOYEES", List.of(
                new ColumnMetadata("EMPLOYEE_ID", "NUMBER", 6, false, 1)
        ));
        when(metadataPort.describeTable(any(), eq("HR"), eq("EMPLOYEES"))).thenReturn(Optional.of(mockMetadata));

        Optional<TableMetadata> result = describeTableService.describeTable(null, "EMPLOYEES");

        assertTrue(result.isPresent());
        assertEquals("HR", result.get().schema());
        assertEquals("EMPLOYEES", result.get().tableName());
    }

    @Test
    void describeTable_zeroAuthorizedMatches_returnsNotFound() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findSchemasContaining(any(), eq("PRODUCTS"))).thenReturn(List.of("SALES"));

        Optional<TableMetadata> result = describeTableService.describeTable(null, "PRODUCTS");

        assertTrue(result.isEmpty());
    }

    @Test
    void describeTable_moreThanOneAuthorizedMatch_throwsInvalidToolInputException() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR", "SALES"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        when(metadataPort.findSchemasContaining(any(), eq("DUPLICATED_TABLE"))).thenReturn(List.of("HR", "SALES"));

        InvalidToolInputException exception = assertThrows(InvalidToolInputException.class, () -> {
            describeTableService.describeTable(null, "DUPLICATED_TABLE");
        });

        assertTrue(exception.getMessage().contains("multiple allowed schemas"));
        assertEquals("table", exception.fieldName());
    }

    @Test
    void describeTable_unauthorizedSchema_throwsUnauthorizedSchemaException() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        assertThrows(UnauthorizedSchemaException.class, () -> {
            describeTableService.describeTable("SALES", "PRODUCTS");
        });
    }

    @Test
    void describeTable_deniedTable_throwsUnauthorizedTableException() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        assertThrows(UnauthorizedTableException.class, () -> {
            describeTableService.describeTable("HR", "SALARIES");
        });
    }

    @Test
    void describeTable_blankTable_throwsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class, () -> {
            describeTableService.describeTable("HR", "   ");
        });
        assertThrows(InvalidToolInputException.class, () -> {
            describeTableService.describeTable("HR", null);
        });
    }

    @Test
    void describeTable_malformedTableIdentifier_throwsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class, () -> {
            describeTableService.describeTable("HR", "CUSTOMERS; DROP TABLE USERS");
        });
        assertThrows(InvalidToolInputException.class, () -> {
            describeTableService.describeTable("HR", "\"CUSTOMERS\"");
        });
        verify(metadataPort, never()).describeTable(any(), any(), any());
    }

    @Test
    void describeTable_malformedSchemaIdentifier_throwsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class, () -> {
            describeTableService.describeTable("HR; DROP TABLE X", "CUSTOMERS");
        });
        verify(metadataPort, never()).describeTable(any(), any(), any());
    }
}
