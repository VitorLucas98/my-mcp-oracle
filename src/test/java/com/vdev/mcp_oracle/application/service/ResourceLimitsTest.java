package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.domain.exception.QueryLimitExceededException;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryExecutionMetadata;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.QueryRow;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorCode;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Verifies the two resource limits enforced around {@code execute_query}
 * (spec Acceptance Scenarios US6.2–US6.3): SQL text longer than the
 * configured maximum length is rejected before parsing, and a result set
 * exceeding the configured maximum row count comes back truncated with
 * {@code resultLimited=true}.
 */
class ResourceLimitsTest {

    private SqlValidator sqlValidator;
    private QueryExecutionPort queryExecutionPort;
    private AccessPolicyProvider accessPolicyProvider;
    private ConnectionManagementPort connectionManagementPort;
    private OracleSecurityProperties securityProperties;
    private AuditPort auditPort;
    private ExceptionToErrorMapper errorMapper;
    private ExecuteQueryService executeQueryService;

    @BeforeEach
    void setUp() {
        sqlValidator = mock(SqlValidator.class);
        queryExecutionPort = mock(QueryExecutionPort.class);
        accessPolicyProvider = mock(AccessPolicyProvider.class);
        connectionManagementPort = mock(ConnectionManagementPort.class);
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.of("default"));
        when(connectionManagementPort.exists("default")).thenReturn(true);

        auditPort = mock(AuditPort.class);
        errorMapper = new ExceptionToErrorMapper();

        securityProperties = new OracleSecurityProperties();
        securityProperties.setMaxSqlLength(50);
        securityProperties.setMaxRows(3);
        securityProperties.setTimeoutSeconds(30);

        executeQueryService = new ExecuteQueryService(
                sqlValidator, queryExecutionPort, accessPolicyProvider, securityProperties, auditPort, connectionManagementPort);
    }

    @Test
    void execute_sqlLongerThanMaxLength_rejectedWithQueryLimitExceeded_beforeParsing() {
        String tooLong = "SELECT * FROM app.customers WHERE id = " + "1".repeat(50);
        assertTrue(tooLong.length() > securityProperties.getMaxSqlLength());

        QueryLimitExceededException ex = assertThrows(QueryLimitExceededException.class,
                () -> executeQueryService.execute(new Query(tooLong)));

        assertEquals(tooLong.length(), ex.actualLength());
        assertEquals(50, ex.maxLength());
        verifyNoInteractions(sqlValidator);
        verifyNoInteractions(queryExecutionPort);

        assertEquals(ErrorCode.QUERY_LIMIT_EXCEEDED, errorMapper.map(ex).errorCode());

        ArgumentCaptor<QueryAuditEvent> captor = ArgumentCaptor.forClass(QueryAuditEvent.class);
        verify(auditPort).logEvent(captor.capture());
        assertFalse(captor.getValue().allowed());
        assertFalse(captor.getValue().success());
        assertEquals("QueryLimitExceededException", captor.getValue().errorType());
    }

    @Test
    void execute_sqlAtExactlyMaxLength_isNotRejectedByTheLengthGate() {
        String exactLength = "x".repeat(securityProperties.getMaxSqlLength());
        when(sqlValidator.validate(exactLength)).thenReturn(List.of(new SqlTableReference("APP", "CUSTOMERS")));
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);
        QueryResult expected = new QueryResult(
                List.of(new QueryColumn("ID", "NUMBER")),
                List.of(new QueryRow(Collections.singletonMap("ID", 1))),
                new QueryExecutionMetadata(1, false, 1L)
        );
        when(queryExecutionPort.execute(any(), eq(exactLength), eq(securityProperties.getMaxRows()), eq(securityProperties.getTimeoutSeconds()), eq(policy)))
                .thenReturn(expected);

        QueryResult result = executeQueryService.execute(new Query(exactLength));

        assertEquals(expected, result);
        verify(sqlValidator).validate(exactLength);
    }

    @Test
    void execute_resultExceedingMaxRows_returnsExactlyMaxRowsWithResultLimitedTrue() {
        String sql = "SELECT id FROM app.customers";
        when(sqlValidator.validate(sql)).thenReturn(List.of(new SqlTableReference("APP", "CUSTOMERS")));
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        int maxRows = securityProperties.getMaxRows();
        List<QueryRow> truncatedRows = List.of(
                new QueryRow(Collections.singletonMap("ID", 1)),
                new QueryRow(Collections.singletonMap("ID", 2)),
                new QueryRow(Collections.singletonMap("ID", 3))
        );
        QueryResult truncatedResult = new QueryResult(
                List.of(new QueryColumn("ID", "NUMBER")),
                truncatedRows,
                new QueryExecutionMetadata(maxRows, true, 12L)
        );
        when(queryExecutionPort.execute(any(), eq(sql), eq(maxRows), eq(securityProperties.getTimeoutSeconds()), eq(policy)))
                .thenReturn(truncatedResult);

        QueryResult result = executeQueryService.execute(new Query(sql));

        assertEquals(maxRows, result.rows().size());
        assertEquals(maxRows, result.metadata().rowCount());
        assertTrue(result.metadata().resultLimited());
        verify(queryExecutionPort).execute(any(), eq(sql), eq(maxRows), eq(securityProperties.getTimeoutSeconds()), eq(policy));
    }

    @Test
    void execute_resultWithinMaxRows_reportsResultLimitedFalse() {
        String sql = "SELECT id FROM app.customers";
        when(sqlValidator.validate(sql)).thenReturn(List.of(new SqlTableReference("APP", "CUSTOMERS")));
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        QueryResult smallResult = new QueryResult(
                List.of(new QueryColumn("ID", "NUMBER")),
                List.of(new QueryRow(Collections.singletonMap("ID", 1))),
                new QueryExecutionMetadata(1, false, 3L)
        );
        when(queryExecutionPort.execute(any(), eq(sql), eq(securityProperties.getMaxRows()), eq(securityProperties.getTimeoutSeconds()), eq(policy)))
                .thenReturn(smallResult);

        QueryResult result = executeQueryService.execute(new Query(sql));

        assertFalse(result.metadata().resultLimited());
        assertEquals(1, result.rows().size());
    }
}
