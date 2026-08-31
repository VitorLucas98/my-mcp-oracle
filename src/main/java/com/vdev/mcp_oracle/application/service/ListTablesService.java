package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.ListTablesUseCase;
import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionRuntimeStatus;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ListTablesService implements ListTablesUseCase {

    private final MetadataPort metadataPort;
    private final AccessPolicyProvider accessPolicyProvider;
    private final AuditPort auditPort;
    private final ConnectionManagementPort connectionManagementPort;

    public ListTablesService(MetadataPort metadataPort,
                             AccessPolicyProvider accessPolicyProvider,
                             AuditPort auditPort,
                             ConnectionManagementPort connectionManagementPort) {
        this.metadataPort = metadataPort;
        this.accessPolicyProvider = accessPolicyProvider;
        this.auditPort = auditPort;
        this.connectionManagementPort = connectionManagementPort;
    }

    @Override
    public List<TableInfo> listTables(String connectionId) {
        long startTime = System.currentTimeMillis();
        boolean success = false;
        String errorType = null;
        String resolvedConnectionId = null;
        List<TableInfo> result = Collections.emptyList();

        try {
            ConnectionContext context = resolveConnectionContext(connectionId);
            resolvedConnectionId = context.connectionId();

            AccessPolicy policy = accessPolicyProvider.getAccessPolicy();
            Set<String> allowedSchemas = policy.allowedSchemas();

            if (allowedSchemas == null || allowedSchemas.isEmpty()) {
                success = true;
                return result;
            }

            List<TableInfo> candidateTables = metadataPort.findTables(context, allowedSchemas);

            result = candidateTables.stream()
                .filter(t -> policy.isSchemaAllowed(t.schema()))
                .filter(t -> !policy.isTableDenied(t.schema(), t.tableName()))
                .collect(Collectors.toList());
            
            success = true;
            return result;
        } catch (Exception e) {
            errorType = e.getClass().getSimpleName();
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            auditPort.logEvent(new QueryAuditEvent(
                Instant.now(),
                "list_tables",
                resolvedConnectionId,
                true,
                null,
                duration,
                result.size(),
                success,
                errorType
            ));
        }
    }

    private ConnectionContext resolveConnectionContext(String explicitConnectionId) {
        String targetId = explicitConnectionId;
        if (targetId == null || targetId.isBlank()) {
            targetId = connectionManagementPort.getActiveConnectionId()
                    .orElseThrow(() -> new ConnectionNotAvailableException("No active Oracle connection is configured. Please activate a connection or specify a connectionId."));
        }
        final String resolvedId = targetId;
        if (!connectionManagementPort.exists(resolvedId)) {
            throw new ConnectionNotFoundException(resolvedId);
        }
        connectionManagementPort.get(resolvedId).ifPresent(summary -> {
            if (summary.status() == ConnectionRuntimeStatus.UNAVAILABLE) {
                throw new ConnectionNotAvailableException(resolvedId, "Connection '" + resolvedId + "' is currently unavailable.");
            }
        });
        return new ConnectionContext(resolvedId);
    }
}
