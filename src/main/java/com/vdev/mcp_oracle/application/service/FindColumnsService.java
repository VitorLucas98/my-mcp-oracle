package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.FindColumnsUseCase;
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
import com.vdev.mcp_oracle.infrastructure.security.IdentifierValidator;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Application service implementing {@link FindColumnsUseCase}.
 */
@Service
public class FindColumnsService implements FindColumnsUseCase {

    private final MetadataPort metadataPort;
    private final AccessPolicyProvider accessPolicyProvider;
    private final AuditPort auditPort;
    private final ConnectionManagementPort connectionManagementPort;
    private final IdentifierValidator identifierValidator;

    @org.springframework.beans.factory.annotation.Autowired
    public FindColumnsService(
            MetadataPort metadataPort,
            AccessPolicyProvider accessPolicyProvider,
            AuditPort auditPort,
            ConnectionManagementPort connectionManagementPort,
            IdentifierValidator identifierValidator) {
        this.metadataPort = metadataPort;
        this.accessPolicyProvider = accessPolicyProvider;
        this.auditPort = auditPort;
        this.connectionManagementPort = connectionManagementPort;
        this.identifierValidator = identifierValidator;
    }

    public FindColumnsService(
            MetadataPort metadataPort,
            AccessPolicyProvider accessPolicyProvider,
            AuditPort auditPort,
            ConnectionManagementPort connectionManagementPort) {
        this(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, new IdentifierValidator());
    }

    @Override
    public List<TableInfo> findColumns(String connectionId, String columnName) {
        long startTime = System.currentTimeMillis();
        boolean success = false;
        String errorType = null;
        String resolvedConnectionId = null;
        List<TableInfo> result = Collections.emptyList();

        try {
            ConnectionContext context = resolveConnectionContext(connectionId);
            resolvedConnectionId = context.connectionId();

            // Stage 1: validate input structurally before any AccessPolicy or DB access
            identifierValidator.validate("columnName", columnName);

            // Stage 2: obtain policy
            AccessPolicy policy = accessPolicyProvider.getAccessPolicy();

            // Stage 3: discover via adapter (case-insensitive match done at DB level)
            List<TableInfo> candidates = metadataPort.findTablesByColumn(context, columnName);

            // Stage 4: apply AccessPolicy filtering (schema allowed + not denied)
            result = candidates.stream()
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
            // Audit event always emitted — even on rejection (FR-027)
            auditPort.logEvent(new QueryAuditEvent(
                    Instant.now(),
                    "find_columns",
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
