package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.domain.exception.InvalidSqlException;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.QueryLimitExceededException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.exception.UnsupportedSqlCommandException;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryExecutionMetadata;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.QueryRow;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import com.vdev.mcp_oracle.infrastructure.security.SqlTableReference;
import com.vdev.mcp_oracle.infrastructure.security.SqlValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ExecuteQueryServiceTest {

    private SqlValidator sqlValidator;
    private QueryExecutionPort queryExecutionPort;
    private AccessPolicyProvider accessPolicyProvider;
    private OracleSecurityProperties securityProperties;
    private AuditPort auditPort;
    private ConnectionManagementPort connectionManagementPort;
    private ExecuteQueryService executeQueryService;

    @BeforeEach
    void setUp() {
        sqlValidator = mock(SqlValidator.class);
        queryExecutionPort = mock(QueryExecutionPort.class);
        accessPolicyProvider = mock(AccessPolicyProvider.class);
        auditPort = mock(AuditPort.class);
        connectionManagementPort = mock(ConnectionManagementPort.class);
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.of("default"));
        when(connectionManagementPort.exists("default")).thenReturn(true);

        securityProperties = new OracleSecurityProperties();
        securityProperties.setMaxSqlLength(1000);
        securityProperties.setMaxRows(100);
        securityProperties.setTimeoutSeconds(30);

        executeQueryService = new ExecuteQueryService(
                sqlValidator, queryExecutionPort, accessPolicyProvider, securityProperties, auditPort, connectionManagementPort);
    }

    private AccessPolicy allowingPolicy() {
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
        return policy;
    }

    @Test
    void execute_blankSql_throwsInvalidToolInputException_beforeAnyValidation() {
        assertThrows(InvalidToolInputException.class, () -> executeQueryService.execute(new Query("   ")));

        verifyNoInteractions(sqlValidator);
        verifyNoInteractions(queryExecutionPort);
        verify(auditPort).logEvent(any());
    }

    @Test
    void execute_nullSql_throwsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class, () -> executeQueryService.execute(new Query(null)));

        verifyNoInteractions(queryExecutionPort);
    }

    @Test
    void execute_sqlExceedsMaxLength_throwsQueryLimitExceededException_beforeParsing() {
        String longSql = "SELECT * FROM app.customers WHERE " + "x".repeat(1000);

        assertThrows(QueryLimitExceededException.class, () -> executeQueryService.execute(new Query(longSql)));

        verifyNoInteractions(sqlValidator);
        verifyNoInteractions(queryExecutionPort);
    }

    @Test
    void execute_invalidSql_propagatesAndNeverReachesExecutionPort() {
        String sql = "not even sql";
        when(sqlValidator.validate(sql)).thenThrow(new InvalidSqlException("failed to parse"));

        assertThrows(InvalidSqlException.class, () -> executeQueryService.execute(new Query(sql)));

        verifyNoInteractions(queryExecutionPort);
    }

    @Test
    void execute_unsupportedSqlCommand_propagatesAndNeverReachesExecutionPort() {
        String sql = "DELETE FROM app.customers";
        when(sqlValidator.validate(sql)).thenThrow(new UnsupportedSqlCommandException("DELETE"));

        assertThrows(UnsupportedSqlCommandException.class, () -> executeQueryService.execute(new Query(sql)));

        verifyNoInteractions(queryExecutionPort);
    }

    @Test
    void execute_unauthorizedSchema_throwsAndNeverReachesExecutionPort() {
        String sql = "SELECT * FROM sales.customers";
        when(sqlValidator.validate(sql)).thenReturn(List.of(new SqlTableReference("SALES", "CUSTOMERS")));
        allowingPolicy();

        assertThrows(UnauthorizedSchemaException.class, () -> executeQueryService.execute(new Query(sql)));

        verifyNoInteractions(queryExecutionPort);
    }

    @Test
    void execute_deniedTable_throwsAndNeverReachesExecutionPort() {
        String sql = "SELECT * FROM app.salaries";
        when(sqlValidator.validate(sql)).thenReturn(List.of(new SqlTableReference("APP", "SALARIES")));
        when(accessPolicyProvider.getAccessPolicy())
                .thenReturn(new AccessPolicy(Set.of("APP"), Set.of("APP.SALARIES"), Collections.emptySet()));

        assertThrows(UnauthorizedTableException.class, () -> executeQueryService.execute(new Query(sql)));

        verifyNoInteractions(queryExecutionPort);
    }

    @Test
    void execute_unqualifiedTable_failsClosed_throwsUnauthorizedSchemaException() {
        String sql = "SELECT * FROM customers";
        when(sqlValidator.validate(sql)).thenReturn(List.of(new SqlTableReference(null, "CUSTOMERS")));
        allowingPolicy();

        assertThrows(UnauthorizedSchemaException.class, () -> executeQueryService.execute(new Query(sql)));

        verifyNoInteractions(queryExecutionPort);
    }

    @Test
    void execute_validAuthorizedQuery_delegatesToExecutionPortAndReturnsResult() {
        String sql = "SELECT id, name FROM app.customers";
        when(sqlValidator.validate(sql)).thenReturn(List.of(new SqlTableReference("APP", "CUSTOMERS")));
        AccessPolicy policy = allowingPolicy();

        QueryResult expected = new QueryResult(
                List.of(new QueryColumn("ID", "NUMBER"), new QueryColumn("NAME", "VARCHAR")),
                List.of(new QueryRow(Collections.emptyMap())),
                new QueryExecutionMetadata(1, false, 5L)
        );
        when(queryExecutionPort.execute(any(), eq(sql), eq(100), eq(30), eq(policy))).thenReturn(expected);

        QueryResult result = executeQueryService.execute(new Query(sql));

        assertSame(expected, result);
        verify(queryExecutionPort).execute(any(), eq(sql), eq(100), eq(30), eq(policy));

        ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
        verify(auditPort).logEvent(captor.capture());
        QueryAuditEvent event = captor.getValue();
        assertTrue(event.allowed());
        assertTrue(event.success());
        assertEquals("execute_query", event.tool());
        assertEquals(1, event.rowCount());
    }

    @Test
    void execute_rejectedRequest_stillEmitsAuditEventWithAllowedFalse() {
        String sql = "DROP TABLE app.customers";
        when(sqlValidator.validate(sql)).thenThrow(new UnsupportedSqlCommandException("DROP"));

        assertThrows(UnsupportedSqlCommandException.class, () -> executeQueryService.execute(new Query(sql)));

        ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
        verify(auditPort).logEvent(captor.capture());
        QueryAuditEvent event = captor.getValue();
        assertFalse(event.allowed());
        assertFalse(event.success());
        assertEquals("UnsupportedSqlCommandException", event.errorType());
    }
}
