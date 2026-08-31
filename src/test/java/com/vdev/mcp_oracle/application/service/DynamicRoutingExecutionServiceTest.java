package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.model.*;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import com.vdev.mcp_oracle.infrastructure.security.IdentifierValidator;
import com.vdev.mcp_oracle.infrastructure.security.SqlValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DynamicRoutingExecutionServiceTest {

    private ConnectionManagementPort connectionManagementPort;
    private MetadataPort metadataPort;
    private QueryExecutionPort queryExecutionPort;
    private AccessPolicyProvider accessPolicyProvider;
    private AuditPort auditPort;
    private SqlValidator sqlValidator;
    private OracleSecurityProperties securityProperties;
    private IdentifierValidator identifierValidator;

    private ListTablesService listTablesService;
    private DescribeTableService describeTableService;
    private FindColumnsService findColumnsService;
    private ExecuteQueryService executeQueryService;

    @BeforeEach
    void setUp() {
        connectionManagementPort = mock(ConnectionManagementPort.class);
        metadataPort = mock(MetadataPort.class);
        queryExecutionPort = mock(QueryExecutionPort.class);
        accessPolicyProvider = mock(AccessPolicyProvider.class);
        auditPort = mock(AuditPort.class);
        sqlValidator = mock(SqlValidator.class);
        securityProperties = new OracleSecurityProperties();
        identifierValidator = new IdentifierValidator();

        AccessPolicy allowAll = new AccessPolicy(Set.of("APP", "HR"), Set.of(), Set.of());
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(allowAll);

        listTablesService = new ListTablesService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort);
        describeTableService = new DescribeTableService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, identifierValidator);
        findColumnsService = new FindColumnsService(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, identifierValidator);
        executeQueryService = new ExecuteQueryService(sqlValidator, queryExecutionPort, accessPolicyProvider, securityProperties, auditPort, connectionManagementPort);
    }

    @Test
    @DisplayName("Explicit connectionId is routed to MetadataPort and logged in audit")
    void testExplicitConnectionRouting() {
        when(connectionManagementPort.exists("prod-db")).thenReturn(true);
        when(connectionManagementPort.get("prod-db")).thenReturn(Optional.of(
                new ConnectionSummary(new ConnectionProfile("prod-db", "Prod", "host", 1521, "srv", null, null, "user", null, null),
                        ConnectionRuntimeStatus.AVAILABLE, false)));
        when(metadataPort.findTables(any(), any())).thenReturn(List.of(new TableInfo("APP", "USERS")));

        List<TableInfo> result = listTablesService.listTables("prod-db");

        assertThat(result).hasSize(1);
        ArgumentCaptor<ConnectionContext> contextCaptor = ArgumentCaptor.forClass(ConnectionContext.class);
        verify(metadataPort).findTables(contextCaptor.capture(), eq(Set.of("APP", "HR")));
        assertThat(contextCaptor.getValue().connectionId()).isEqualTo("prod-db");

        ArgumentCaptor<QueryAuditEvent> auditCaptor = ArgumentCaptor.forClass(QueryAuditEvent.class);
        verify(auditPort).logEvent(auditCaptor.capture());
        assertThat(auditCaptor.getValue().connectionId()).isEqualTo("prod-db");
    }

    @Test
    @DisplayName("Active fallback routes to active connection when explicit connectionId is null")
    void testActiveConnectionFallback() {
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.of("active-db"));
        when(connectionManagementPort.exists("active-db")).thenReturn(true);
        when(connectionManagementPort.get("active-db")).thenReturn(Optional.of(
                new ConnectionSummary(new ConnectionProfile("active-db", "Active", "host", 1521, "srv", null, null, "user", null, null),
                        ConnectionRuntimeStatus.AVAILABLE, true)));
        when(metadataPort.findTablesByColumn(any(), anyString())).thenReturn(List.of(new TableInfo("APP", "USERS")));

        List<TableInfo> result = findColumnsService.findColumns(null, "USER_ID");

        assertThat(result).hasSize(1);
        ArgumentCaptor<ConnectionContext> contextCaptor = ArgumentCaptor.forClass(ConnectionContext.class);
        verify(metadataPort).findTablesByColumn(contextCaptor.capture(), eq("USER_ID"));
        assertThat(contextCaptor.getValue().connectionId()).isEqualTo("active-db");

        ArgumentCaptor<QueryAuditEvent> auditCaptor = ArgumentCaptor.forClass(QueryAuditEvent.class);
        verify(auditPort).logEvent(auditCaptor.capture());
        assertThat(auditCaptor.getValue().connectionId()).isEqualTo("active-db");
    }

    @Test
    @DisplayName("Throws ConnectionNotAvailableException with null id (NO_ACTIVE_CONNECTION) when no active connection exists")
    void testNoActiveConnectionThrows() {
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> listTablesService.listTables(null))
                .isInstanceOf(ConnectionNotAvailableException.class)
                .satisfies(ex -> assertThat(((ConnectionNotAvailableException) ex).connectionId()).isNull());

        assertThatThrownBy(() -> describeTableService.describeTable(null, "APP", "USERS"))
                .isInstanceOf(ConnectionNotAvailableException.class)
                .satisfies(ex -> assertThat(((ConnectionNotAvailableException) ex).connectionId()).isNull());

        assertThatThrownBy(() -> findColumnsService.findColumns(null, "ID"))
                .isInstanceOf(ConnectionNotAvailableException.class)
                .satisfies(ex -> assertThat(((ConnectionNotAvailableException) ex).connectionId()).isNull());

        assertThatThrownBy(() -> executeQueryService.execute(new Query("SELECT * FROM APP.USERS"), null))
                .isInstanceOf(ConnectionNotAvailableException.class)
                .satisfies(ex -> assertThat(((ConnectionNotAvailableException) ex).connectionId()).isNull());
    }

    @Test
    @DisplayName("Throws ConnectionNotFoundException when explicit connectionId does not exist")
    void testUnknownConnectionThrows() {
        when(connectionManagementPort.exists("non-existent")).thenReturn(false);

        assertThatThrownBy(() -> listTablesService.listTables("non-existent"))
                .isInstanceOf(ConnectionNotFoundException.class)
                .hasMessageContaining("non-existent");
    }

    @Test
    @DisplayName("Throws ConnectionNotAvailableException when connection status is UNAVAILABLE")
    void testUnavailableConnectionThrows() {
        when(connectionManagementPort.exists("broken-db")).thenReturn(true);
        when(connectionManagementPort.get("broken-db")).thenReturn(Optional.of(
                new ConnectionSummary(new ConnectionProfile("broken-db", "Broken", "host", 1521, "srv", null, null, "user", null, null),
                        ConnectionRuntimeStatus.UNAVAILABLE, false)));

        assertThatThrownBy(() -> listTablesService.listTables("broken-db"))
                .isInstanceOf(ConnectionNotAvailableException.class)
                .satisfies(ex -> assertThat(((ConnectionNotAvailableException) ex).connectionId()).isEqualTo("broken-db"));
    }

    @Test
    @DisplayName("ExecuteQueryService resolves connection and routes to QueryExecutionPort")
    void testExecuteQueryRouting() {
        when(connectionManagementPort.exists("analytics-db")).thenReturn(true);
        when(connectionManagementPort.get("analytics-db")).thenReturn(Optional.of(
                new ConnectionSummary(new ConnectionProfile("analytics-db", "Analytics", "host", 1521, "srv", null, null, "user", null, null),
                        ConnectionRuntimeStatus.AVAILABLE, false)));

        QueryResult mockResult = new QueryResult(List.of(), List.of(), new QueryExecutionMetadata(0, false, 10));
        when(queryExecutionPort.execute(any(), anyString(), anyInt(), anyInt(), any())).thenReturn(mockResult);

        QueryResult result = executeQueryService.execute(new Query("SELECT 1 FROM APP.USERS"), "analytics-db");

        assertThat(result).isNotNull();
        ArgumentCaptor<ConnectionContext> contextCaptor = ArgumentCaptor.forClass(ConnectionContext.class);
        verify(queryExecutionPort).execute(contextCaptor.capture(), eq("SELECT 1 FROM APP.USERS"), anyInt(), anyInt(), any());
        assertThat(contextCaptor.getValue().connectionId()).isEqualTo("analytics-db");

        ArgumentCaptor<QueryAuditEvent> auditCaptor = ArgumentCaptor.forClass(QueryAuditEvent.class);
        verify(auditPort).logEvent(auditCaptor.capture());
        assertThat(auditCaptor.getValue().connectionId()).isEqualTo("analytics-db");
    }
}
