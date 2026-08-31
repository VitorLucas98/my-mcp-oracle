package com.vdev.mcp_oracle.application;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.application.service.DescribeTableService;
import com.vdev.mcp_oracle.application.service.ExecuteQueryService;
import com.vdev.mcp_oracle.application.service.FindColumnsService;
import com.vdev.mcp_oracle.application.service.ListTablesService;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.model.ColumnMetadata;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import com.vdev.mcp_oracle.infrastructure.security.IdentifierValidator;
import com.vdev.mcp_oracle.infrastructure.security.SqlValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cross-tool verification test for AccessPolicy enforcement across all four tools:
 * list_tables, describe_table, find_columns, and execute_query (User Story 5, US5.1–US5.2).
 */
class AccessPolicyEnforcementTest {

    private MetadataPort metadataPort;
    private QueryExecutionPort queryExecutionPort;
    private AccessPolicyProvider accessPolicyProvider;
    private AuditPort auditPort;
    private ConnectionManagementPort connectionManagementPort;
    private OracleSecurityProperties securityProperties;
    private IdentifierValidator identifierValidator;
    private SqlValidator sqlValidator;

    private ListTablesService listTablesService;
    private DescribeTableService describeTableService;
    private FindColumnsService findColumnsService;
    private ExecuteQueryService executeQueryService;

    @BeforeEach
    void setUp() {
        metadataPort = mock(MetadataPort.class);
        queryExecutionPort = mock(QueryExecutionPort.class);
        accessPolicyProvider = mock(AccessPolicyProvider.class);
        auditPort = mock(AuditPort.class);
        connectionManagementPort = mock(ConnectionManagementPort.class);
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.of("default"));
        when(connectionManagementPort.exists("default")).thenReturn(true);

        securityProperties = new OracleSecurityProperties();
        identifierValidator = new IdentifierValidator();
        sqlValidator = new SqlValidator();

        listTablesService = new ListTablesService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort);
        describeTableService = new DescribeTableService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, identifierValidator);
        findColumnsService = new FindColumnsService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, identifierValidator);
        executeQueryService = new ExecuteQueryService(sqlValidator, queryExecutionPort, accessPolicyProvider, securityProperties, auditPort, connectionManagementPort);
    }

    @Nested
    @DisplayName("list_tables Access Policy Enforcement")
    class ListTablesEnforcement {

        @Test
        @DisplayName("Filters out tables from unauthorized schemas")
        void listTables_unauthorizedSchema_excluded() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTables(any(), eq(Set.of("HR")))).thenReturn(List.of(
                    new TableInfo("HR", "EMPLOYEES"),
                    new TableInfo("FINANCE", "PAYROLL") // Unauthorized schema returned by port
            ));

            List<TableInfo> result = listTablesService.listTables();

            assertEquals(1, result.size());
            assertEquals("EMPLOYEES", result.get(0).tableName());
            assertEquals("HR", result.get(0).schema());
        }

        @Test
        @DisplayName("Deny-over-allow: Denied table is excluded even when its schema is allowed")
        void listTables_deniedTable_excludedEvenWhenSchemaAllowed() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTables(any(), eq(Set.of("HR")))).thenReturn(List.of(
                    new TableInfo("HR", "EMPLOYEES"),
                    new TableInfo("HR", "SALARIES") // Denied table in allowed schema
            ));

            List<TableInfo> result = listTablesService.listTables();

            assertEquals(1, result.size());
            assertEquals("EMPLOYEES", result.get(0).tableName());
            assertFalse(result.stream().anyMatch(t -> t.tableName().equalsIgnoreCase("SALARIES")));
        }

        @Test
        @DisplayName("Fail-closed: Returns empty list when allowedSchemas is empty")
        void listTables_emptyAllowedSchemas_returnsEmptyList() {
            AccessPolicy policy = new AccessPolicy(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            List<TableInfo> result = listTablesService.listTables();

            assertTrue(result.isEmpty());
            verify(metadataPort, never()).findTables(any(), any());
        }
    }

    @Nested
    @DisplayName("describe_table Access Policy Enforcement")
    class DescribeTableEnforcement {

        @Test
        @DisplayName("Explicit unauthorized schema throws UnauthorizedSchemaException and logs audit failure")
        void describeTable_explicitUnauthorizedSchema_throwsException() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            UnauthorizedSchemaException ex = assertThrows(
                    UnauthorizedSchemaException.class,
                    () -> describeTableService.describeTable("FINANCE", "PAYROLL")
            );
            assertEquals("FINANCE", ex.schema());
            verify(metadataPort, never()).describeTable(any(), any(), any());

            ArgumentCaptor<QueryAuditEvent> auditCaptor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(auditCaptor.capture());
            assertFalse(auditCaptor.getValue().allowed());
        }

        @Test
        @DisplayName("Deny-over-allow: Denied table throws UnauthorizedTableException even when schema is allowed")
        void describeTable_deniedTableInAllowedSchema_throwsException() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            UnauthorizedTableException ex = assertThrows(
                    UnauthorizedTableException.class,
                    () -> describeTableService.describeTable("HR", "SALARIES")
            );
            assertEquals("HR", ex.schema());
            assertEquals("SALARIES", ex.table());
            verify(metadataPort, never()).describeTable(any(), any(), any());

            ArgumentCaptor<QueryAuditEvent> auditCaptor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(auditCaptor.capture());
            assertFalse(auditCaptor.getValue().allowed());
        }

        @Test
        @DisplayName("Omitted schema resolving only to denied table returns empty (fail-closed, no leak)")
        void describeTable_omittedSchemaDeniedTable_returnsEmpty() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findSchemasContaining(any(), eq("SALARIES"))).thenReturn(List.of("HR"));

            Optional<TableMetadata> result = describeTableService.describeTable(null, "SALARIES");

            assertTrue(result.isEmpty());
            verify(metadataPort, never()).describeTable(any(), any(), any());
        }

        @Test
        @DisplayName("Omitted schema resolving only to unauthorized schema returns empty (fail-closed, no leak)")
        void describeTable_omittedSchemaUnauthorizedSchema_returnsEmpty() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findSchemasContaining(any(), eq("PAYROLL"))).thenReturn(List.of("FINANCE"));

            Optional<TableMetadata> result = describeTableService.describeTable(null, "PAYROLL");

            assertTrue(result.isEmpty());
            verify(metadataPort, never()).describeTable(any(), any(), any());
        }

        @Test
        @DisplayName("Fail-closed: Returns empty / throws when allowedSchemas is empty")
        void describeTable_emptyAllowedSchemas_failsClosed() {
            AccessPolicy policy = new AccessPolicy(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            assertThrows(UnauthorizedSchemaException.class,
                    () -> describeTableService.describeTable("HR", "EMPLOYEES"));

            when(metadataPort.findSchemasContaining(any(), eq("EMPLOYEES"))).thenReturn(List.of("HR"));
            Optional<TableMetadata> result = describeTableService.describeTable(null, "EMPLOYEES");
            assertTrue(result.isEmpty());
        }
    }

    @Nested
    @DisplayName("find_columns Access Policy Enforcement")
    class FindColumnsEnforcement {

        @Test
        @DisplayName("Excludes matches belonging to unauthorized schemas")
        void findColumns_unauthorizedSchema_excluded() {
            AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTablesByColumn(any(), eq("USER_ID"))).thenReturn(List.of(
                    new TableInfo("APP", "USERS"),
                    new TableInfo("SECRET_SCHEMA", "INTERNAL_USERS")
            ));

            List<TableInfo> result = findColumnsService.findColumns("USER_ID");

            assertEquals(1, result.size());
            assertEquals("USERS", result.get(0).tableName());
            assertEquals("APP", result.get(0).schema());
        }

        @Test
        @DisplayName("Deny-over-allow: Excludes denied tables even if schema is allowed")
        void findColumns_deniedTable_excludedEvenWhenSchemaAllowed() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTablesByColumn(any(), eq("SALARY"))).thenReturn(List.of(
                    new TableInfo("HR", "SALARIES"),
                    new TableInfo("HR", "COMPENSATION_RANGES")
            ));

            List<TableInfo> result = findColumnsService.findColumns("SALARY");

            assertEquals(1, result.size());
            assertEquals("COMPENSATION_RANGES", result.get(0).tableName());
            assertFalse(result.stream().anyMatch(t -> t.tableName().equalsIgnoreCase("SALARIES")));
        }

        @Test
        @DisplayName("Fail-closed: Returns empty list when allowedSchemas is empty")
        void findColumns_emptyAllowedSchemas_returnsEmptyList() {
            AccessPolicy policy = new AccessPolicy(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTablesByColumn(any(), eq("ID"))).thenReturn(List.of(new TableInfo("HR", "EMPLOYEES")));

            List<TableInfo> result = findColumnsService.findColumns("ID");

            assertTrue(result.isEmpty());
        }
    }

    @Nested
    @DisplayName("execute_query Access Policy Enforcement")
    class ExecuteQueryEnforcement {

        @Test
        @DisplayName("Rejects query referencing unauthorized schema")
        void executeQuery_unauthorizedSchema_throwsUnauthorizedSchemaException() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            UnauthorizedSchemaException ex = assertThrows(
                    UnauthorizedSchemaException.class,
                    () -> executeQueryService.execute(new Query("SELECT * FROM finance.payroll"))
            );
            assertEquals("FINANCE", ex.schema().toUpperCase());
            verify(queryExecutionPort, never()).execute(any(), any(), anyInt(), anyInt(), any());

            ArgumentCaptor<QueryAuditEvent> auditCaptor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(auditCaptor.capture());
            assertFalse(auditCaptor.getValue().allowed());
        }

        @Test
        @DisplayName("Deny-over-allow: Rejects query referencing denied table in allowed schema")
        void executeQuery_deniedTable_throwsUnauthorizedTableException() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            UnauthorizedTableException ex = assertThrows(
                    UnauthorizedTableException.class,
                    () -> executeQueryService.execute(new Query("SELECT * FROM hr.salaries"))
            );
            assertEquals("HR", ex.schema().toUpperCase());
            assertEquals("SALARIES", ex.table().toUpperCase());
            verify(queryExecutionPort, never()).execute(any(), any(), anyInt(), anyInt(), any());

            ArgumentCaptor<QueryAuditEvent> auditCaptor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(auditCaptor.capture());
            assertFalse(auditCaptor.getValue().allowed());
        }

        @Test
        @DisplayName("Deny-over-allow: Rejects complex query when any joined table is denied")
        void executeQuery_joinedDeniedTable_throwsUnauthorizedTableException() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            assertThrows(
                    UnauthorizedTableException.class,
                    () -> executeQueryService.execute(new Query(
                            "SELECT e.name, s.amount FROM hr.employees e JOIN hr.salaries s ON e.id = s.emp_id"
                    ))
            );
            verify(queryExecutionPort, never()).execute(any(), any(), anyInt(), anyInt(), any());
        }

        @Test
        @DisplayName("Fail-closed: Rejects query when allowedSchemas is empty")
        void executeQuery_emptyAllowedSchemas_throwsUnauthorizedSchemaException() {
            AccessPolicy policy = new AccessPolicy(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            assertThrows(
                    UnauthorizedSchemaException.class,
                    () -> executeQueryService.execute(new Query("SELECT * FROM hr.employees"))
            );
            verify(queryExecutionPort, never()).execute(any(), any(), anyInt(), anyInt(), any());
        }

        @Test
        @DisplayName("Rejects unqualified table references as unauthorized schema")
        void executeQuery_unqualifiedTableReference_rejected() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            assertThrows(
                    UnauthorizedSchemaException.class,
                    () -> executeQueryService.execute(new Query("SELECT * FROM employees"))
            );
            verify(queryExecutionPort, never()).execute(any(), any(), anyInt(), anyInt(), any());
        }
    }
}
