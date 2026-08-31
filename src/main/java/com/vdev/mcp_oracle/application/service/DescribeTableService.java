package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.DescribeTableUseCase;
import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionRuntimeStatus;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.security.IdentifierValidator;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class DescribeTableService implements DescribeTableUseCase {

    private final MetadataPort metadataPort;
    private final AccessPolicyProvider accessPolicyProvider;
    private final AuditPort auditPort;
    private final ConnectionManagementPort connectionManagementPort;
    private final IdentifierValidator identifierValidator;

    @org.springframework.beans.factory.annotation.Autowired
    public DescribeTableService(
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

    public DescribeTableService(MetadataPort metadataPort,
                                AccessPolicyProvider accessPolicyProvider,
                                AuditPort auditPort,
                                ConnectionManagementPort connectionManagementPort) {
        this(metadataPort, accessPolicyProvider, auditPort, connectionManagementPort, new IdentifierValidator());
    }

    @Override
    public Optional<TableMetadata> describeTable(String connectionId, String schema, String table) {
        long startTime = System.currentTimeMillis();
        boolean success = false;
        boolean allowed = true;
        String errorType = null;
        String resolvedConnectionId = null;
        Optional<TableMetadata> result = Optional.empty();

        try {
            ConnectionContext context = resolveConnectionContext(connectionId);
            resolvedConnectionId = context.connectionId();

            identifierValidator.validate("table", table);
            if (schema != null && !schema.isBlank()) {
                identifierValidator.validate("schema", schema);
            }

            AccessPolicy policy = accessPolicyProvider.getAccessPolicy();

            String resolvedSchema;
            if (schema != null && !schema.trim().isEmpty()) {
                resolvedSchema = schema.trim();
                
                if (!policy.isSchemaAllowed(resolvedSchema)) {
                    allowed = false;
                    throw new UnauthorizedSchemaException(resolvedSchema);
                }
                if (policy.isTableDenied(resolvedSchema, table)) {
                    allowed = false;
                    throw new UnauthorizedTableException(resolvedSchema, table);
                }
            } else {
                List<String> containingSchemas = metadataPort.findSchemasContaining(context, table);
                
                List<String> authorizedSchemas = containingSchemas.stream()
                        .filter(policy::isSchemaAllowed)
                        .filter(s -> !policy.isTableDenied(s, table))
                        .toList();

                if (authorizedSchemas.isEmpty()) {
                    result = Optional.empty();
                    success = true;
                    return result;
                } else if (authorizedSchemas.size() > 1) {
                    throw new InvalidToolInputException("table", 
                        "Table '" + table + "' was found in multiple allowed schemas: " + authorizedSchemas + ". Please specify the schema parameter to disambiguate.");
                } else {
                    resolvedSchema = authorizedSchemas.get(0);
                }
            }

            result = metadataPort.describeTable(context, resolvedSchema, table);
            success = true;
            return result;
        } catch (UnauthorizedSchemaException | UnauthorizedTableException e) {
            allowed = false;
            errorType = e.getClass().getSimpleName();
            throw e;
        } catch (Exception e) {
            errorType = e.getClass().getSimpleName();
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            int columnsCount = result.map(meta -> meta.columns().size()).orElse(0);
            auditPort.logEvent(new QueryAuditEvent(
                Instant.now(),
                "describe_table",
                resolvedConnectionId,
                allowed,
                null,
                duration,
                columnsCount,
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
