package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnsupportedSqlCommandException;
import com.vdev.mcp_oracle.domain.model.ColumnMetadata;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryExecutionMetadata;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.QueryRow;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import com.vdev.mcp_oracle.infrastructure.security.IdentifierValidator;
import com.vdev.mcp_oracle.infrastructure.security.SqlTableReference;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies every allowed and blocked invocation of each tool produces a
 * {@link QueryAuditEvent} carrying the required fields (FR-027–FR-029, spec
 * Acceptance Scenario US6.6) — using {@code queryHash} instead of full SQL
 * text, and never a sensitive column value.
 */
class AuditContentTest {

    private static final String SENSITIVE_VALUE = "top-secret-salary-figure";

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
        sqlValidator = mock(SqlValidator.class);

        listTablesService = new ListTablesService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort);
        describeTableService = new DescribeTableService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, identifierValidator);
        findColumnsService = new FindColumnsService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, identifierValidator);
        executeQueryService = new ExecuteQueryService(sqlValidator, queryExecutionPort, accessPolicyProvider, securityProperties, auditPort, connectionManagementPort);
    }

    private void assertRequiredFieldsPresent(QueryAuditEvent event, String expectedTool) {
        assertNotNull(event.timestamp());
        assertEquals(expectedTool, event.tool());
        assertEquals("default", event.connectionId());
    }

    @Nested
    @DisplayName("list_tables audit content")
    class ListTablesAudit {

        @Test
        void allowedInvocation_emitsAuditEventWithRequiredFields() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTables(any(), eq(Set.of("HR")))).thenReturn(List.of(new TableInfo("HR", "EMPLOYEES")));

            listTablesService.listTables();

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "list_tables");
            assertTrue(event.success());
            assertNull(event.errorType());
            assertEquals(1, event.rowCount());
            assertNull(event.queryHash(), "list_tables has no SQL text to hash");
        }

        @Test
        void failClosedInvocation_stillEmitsAuditEvent() {
            AccessPolicy policy = new AccessPolicy(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            listTablesService.listTables();

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "list_tables");
            assertEquals(0, event.rowCount());
        }
    }

    @Nested
    @DisplayName("find_columns audit content")
    class FindColumnsAudit {

        @Test
        void allowedInvocation_emitsAuditEventWithRequiredFields() {
            AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTablesByColumn(any(), eq("EMAIL"))).thenReturn(List.of(new TableInfo("APP", "USERS")));

            findColumnsService.findColumns("EMAIL");

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "find_columns");
            assertTrue(event.success());
            assertEquals(1, event.rowCount());
            assertNull(event.queryHash());
        }

        @Test
        void blockedInvocation_deniedTable_stillEmitsAuditEvent() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.SALARIES"), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            when(metadataPort.findTablesByColumn(any(), eq("SALARY"))).thenReturn(List.of(new TableInfo("HR", "SALARIES")));

            findColumnsService.findColumns("SALARY");

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "find_columns");
            assertEquals(0, event.rowCount());
        }
    }

    @Nested
    @DisplayName("describe_table audit content")
    class DescribeTableAudit {

        @Test
        void allowedInvocation_emitsAuditEventWithRequiredFields() {
            AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
            TableMetadata metadata = new TableMetadata("APP", "CUSTOMERS",
                    List.of(new ColumnMetadata("ID", "NUMBER", 22, false, 1)));
            when(metadataPort.describeTable(any(), eq("APP"), eq("CUSTOMERS"))).thenReturn(java.util.Optional.of(metadata));

            describeTableService.describeTable("APP", "CUSTOMERS");

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "describe_table");
            assertTrue(event.allowed());
            assertTrue(event.success());
            assertNull(event.errorType());
            assertEquals(1, event.rowCount());
            assertNull(event.queryHash());
        }

        @Test
        void blockedInvocation_unauthorizedSchema_emitsAuditEventWithAllowedFalse() {
            AccessPolicy policy = new AccessPolicy(Set.of("HR"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            assertThrows(UnauthorizedSchemaException.class,
                    () -> describeTableService.describeTable("FINANCE", "PAYROLL"));

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "describe_table");
            assertFalse(event.allowed());
            assertFalse(event.success());
            assertEquals("UnauthorizedSchemaException", event.errorType());
            assertEquals(0, event.rowCount());
        }
    }

    @Nested
    @DisplayName("execute_query audit content")
    class ExecuteQueryAudit {

        @Test
        void allowedInvocation_emitsAuditEventWithQueryHashInsteadOfSql() {
            String sql = "SELECT id, salary FROM app.employees";
            when(sqlValidator.validate(sql)).thenReturn(List.of(new SqlTableReference("APP", "EMPLOYEES")));
            AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
            when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

            QueryResult result = new QueryResult(
                    List.of(new QueryColumn("SALARY", "VARCHAR")),
                    List.of(new QueryRow(Collections.singletonMap("SALARY", SENSITIVE_VALUE))),
                    new QueryExecutionMetadata(1, false, 7L)
            );
            when(queryExecutionPort.execute(any(), eq(sql), eq(securityProperties.getMaxRows()), eq(securityProperties.getTimeoutSeconds()), eq(policy)))
                    .thenReturn(result);

            executeQueryService.execute(new Query(sql));

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "execute_query");
            assertTrue(event.allowed());
            assertTrue(event.success());
            assertNull(event.errorType());
            assertEquals(1, event.rowCount());

            assertNotNull(event.queryHash());
            assertTrue(event.queryHash().matches("^[0-9a-f]{64}$"), "queryHash must be a SHA-256 hex digest");
            assertNotEqualsIgnoringCase(sql, event.queryHash());
            assertFalse(event.toString().contains(sql), "audit event must never carry the raw SQL text");
            assertFalse(event.toString().contains(SENSITIVE_VALUE), "audit event must never carry a row's sensitive value");
        }

        @Test
        void blockedInvocation_unsupportedCommand_emitsAuditEventWithAllowedFalseAndHashedSql() {
            String sql = "DROP TABLE app.employees";
            when(sqlValidator.validate(sql)).thenThrow(new UnsupportedSqlCommandException("DROP"));

            assertThrows(UnsupportedSqlCommandException.class, () -> executeQueryService.execute(new Query(sql)));

            ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
            verify(auditPort).logEvent(captor.capture());
            QueryAuditEvent event = captor.getValue();

            assertRequiredFieldsPresent(event, "execute_query");
            assertFalse(event.allowed());
            assertFalse(event.success());
            assertEquals("UnsupportedSqlCommandException", event.errorType());
            assertEquals(0, event.rowCount());

            assertNotNull(event.queryHash());
            assertTrue(event.queryHash().matches("^[0-9a-f]{64}$"));
            assertFalse(event.toString().contains(sql));
        }

        private void assertNotEqualsIgnoringCase(String sql, String queryHash) {
            assertFalse(queryHash.equalsIgnoreCase(sql));
        }
    }
}
