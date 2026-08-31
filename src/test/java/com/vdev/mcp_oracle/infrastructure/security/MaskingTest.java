package com.vdev.mcp_oracle.infrastructure.security;

import com.vdev.mcp_oracle.adapter.out.oracle.mapping.QueryResultMapper;
import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.application.service.ExecuteQueryService;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryExecutionMetadata;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.QueryRow;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.domain.policy.FixedPlaceholderMaskingStrategy;
import com.vdev.mcp_oracle.domain.policy.MaskingStrategy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies a configured masked column (spec Acceptance Scenario US6.1) never
 * returns its original value, at both the mapping layer ({@link QueryResultMapper},
 * where masking is applied) and the service layer ({@link ExecuteQueryService},
 * which must not undo or bypass masking already applied by the adapter).
 */
class MaskingTest {

    private static final String SENSITIVE_VALUE = "secret.user@example.com";

    @Test
    void mapRow_maskedColumn_neverReturnsOriginalValue() throws SQLException {
        QueryResultMapper mapper = new QueryResultMapper(new FixedPlaceholderMaskingStrategy());
        List<QueryColumn> columns = List.of(new QueryColumn("EMAIL", "VARCHAR"));
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Set.of("EMAIL"));

        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString(1)).thenReturn(SENSITIVE_VALUE);
        when(resultSet.wasNull()).thenReturn(false);

        QueryRow row = mapper.mapRow(resultSet, columns, policy);

        assertEquals(FixedPlaceholderMaskingStrategy.PLACEHOLDER, row.values().get("EMAIL"));
        assertNotEquals(SENSITIVE_VALUE, row.values().get("EMAIL"));
    }

    @Test
    void mapRow_unmaskedColumn_returnsOriginalValue() throws SQLException {
        QueryResultMapper mapper = new QueryResultMapper(new FixedPlaceholderMaskingStrategy());
        List<QueryColumn> columns = List.of(new QueryColumn("EMAIL", "VARCHAR"));
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Collections.emptySet());

        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString(1)).thenReturn(SENSITIVE_VALUE);
        when(resultSet.wasNull()).thenReturn(false);

        QueryRow row = mapper.mapRow(resultSet, columns, policy);

        assertEquals(SENSITIVE_VALUE, row.values().get("EMAIL"));
    }

    @Test
    void mapRow_caseInsensitiveMaskedColumnConfiguration_stillMasks() throws SQLException {
        QueryResultMapper mapper = new QueryResultMapper(new FixedPlaceholderMaskingStrategy());
        List<QueryColumn> columns = List.of(new QueryColumn("Email", "VARCHAR"));
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Set.of("EMAIL"));

        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString(1)).thenReturn(SENSITIVE_VALUE);
        when(resultSet.wasNull()).thenReturn(false);

        QueryRow row = mapper.mapRow(resultSet, columns, policy);

        assertEquals(FixedPlaceholderMaskingStrategy.PLACEHOLDER, row.values().get("Email"));
    }

    @Test
    void mapRow_customMaskingStrategy_isHonoredWithoutMapperChanges() throws SQLException {
        MaskingStrategy lastFourDigitsOnly = (columnName, originalValue) -> "***" + String.valueOf(originalValue)
                .substring(Math.max(0, String.valueOf(originalValue).length() - 4));
        QueryResultMapper mapper = new QueryResultMapper(lastFourDigitsOnly);
        List<QueryColumn> columns = List.of(new QueryColumn("SSN", "VARCHAR"));
        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Set.of("SSN"));

        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString(1)).thenReturn("123456789");
        when(resultSet.wasNull()).thenReturn(false);

        QueryRow row = mapper.mapRow(resultSet, columns, policy);

        assertEquals("***6789", row.values().get("SSN"));
        assertNotEquals("123456789", row.values().get("SSN"));
    }

    @Test
    void executeQueryService_neverUnmasksAValueAlreadyMaskedByTheAdapter() {
        SqlValidator sqlValidator = new SqlValidator();
        QueryExecutionPort queryExecutionPort = mock(QueryExecutionPort.class);
        AccessPolicyProvider accessPolicyProvider = mock(AccessPolicyProvider.class);
        AuditPort auditPort = mock(AuditPort.class);
        ConnectionManagementPort connectionManagementPort = mock(ConnectionManagementPort.class);
        when(connectionManagementPort.getActiveConnectionId()).thenReturn(Optional.of("default"));
        when(connectionManagementPort.exists("default")).thenReturn(true);
        OracleSecurityProperties securityProperties = new OracleSecurityProperties();

        AccessPolicy policy = new AccessPolicy(Set.of("APP"), Collections.emptySet(), Set.of("EMAIL"));
        when(accessPolicyProvider.getAccessPolicy()).thenReturn(policy);

        QueryResult alreadyMasked = new QueryResult(
                List.of(new QueryColumn("EMAIL", "VARCHAR")),
                List.of(new QueryRow(Collections.singletonMap("EMAIL", FixedPlaceholderMaskingStrategy.PLACEHOLDER))),
                new QueryExecutionMetadata(1, false, 5L)
        );
        String sql = "SELECT email FROM app.customers";
        when(queryExecutionPort.execute(any(), eq(sql), eq(securityProperties.getMaxRows()), eq(securityProperties.getTimeoutSeconds()), eq(policy)))
                .thenReturn(alreadyMasked);

        ExecuteQueryService service = new ExecuteQueryService(
                sqlValidator, queryExecutionPort, accessPolicyProvider, securityProperties, auditPort, connectionManagementPort);

        QueryResult result = service.execute(new Query(sql));

        assertSame(alreadyMasked, result);
        assertEquals(FixedPlaceholderMaskingStrategy.PLACEHOLDER, result.rows().get(0).values().get("EMAIL"));
    }
}
