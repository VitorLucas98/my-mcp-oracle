package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.ExecuteQueryUseCase;
import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.exception.InvalidSqlException;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.QueryLimitExceededException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.exception.UnsupportedSqlCommandException;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionRuntimeStatus;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import com.vdev.mcp_oracle.infrastructure.security.SqlTableReference;
import com.vdev.mcp_oracle.infrastructure.security.SqlValidator;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;

/**
 * Executes the normative {@code execute_query} pipeline (contracts/execute_query.md):
 * connection resolution -> input validation -> max-length check -> structural parse/statement-type check
 * -> schema/table authorization -> execution -> result mapping/masking, with an
 * audit event emitted regardless of which stage the request stopped at.
 */
@Service
public class ExecuteQueryService implements ExecuteQueryUseCase {

    private final SqlValidator sqlValidator;
    private final QueryExecutionPort queryExecutionPort;
    private final AccessPolicyProvider accessPolicyProvider;
    private final OracleSecurityProperties securityProperties;
    private final AuditPort auditPort;
    private final ConnectionManagementPort connectionManagementPort;

    public ExecuteQueryService(SqlValidator sqlValidator,
                               QueryExecutionPort queryExecutionPort,
                               AccessPolicyProvider accessPolicyProvider,
                               OracleSecurityProperties securityProperties,
                               AuditPort auditPort,
                               ConnectionManagementPort connectionManagementPort) {
        this.sqlValidator = sqlValidator;
        this.queryExecutionPort = queryExecutionPort;
        this.accessPolicyProvider = accessPolicyProvider;
        this.securityProperties = securityProperties;
        this.auditPort = auditPort;
        this.connectionManagementPort = connectionManagementPort;
    }

    @Override
    public QueryResult execute(Query query, String connectionId) {
        long startTime = System.currentTimeMillis();
        boolean allowed = true;
        boolean success = false;
        String errorType = null;
        String resolvedConnectionId = null;
        QueryResult result = null;
        String sql = query != null ? query.sql() : null;

        try {
            ConnectionContext context = resolveConnectionContext(connectionId);
            resolvedConnectionId = context.connectionId();

            if (sql == null || sql.isBlank()) {
                throw new InvalidToolInputException("sql", "SQL statement must be non-blank");
            }

            int maxSqlLength = securityProperties.getMaxSqlLength();
            if (sql.length() > maxSqlLength) {
                throw new QueryLimitExceededException(sql.length(), maxSqlLength);
            }

            List<SqlTableReference> tableReferences = sqlValidator.validate(sql);

            AccessPolicy policy = accessPolicyProvider.getAccessPolicy();
            for (SqlTableReference reference : tableReferences) {
                String schema = reference.schema();
                if (schema == null || schema.isBlank()) {
                    throw new UnauthorizedSchemaException("<unqualified>." + reference.tableName());
                }
                if (!policy.isSchemaAllowed(schema)) {
                    throw new UnauthorizedSchemaException(schema);
                }
                if (policy.isTableDenied(schema, reference.tableName())) {
                    throw new UnauthorizedTableException(schema, reference.tableName());
                }
            }

            result = queryExecutionPort.execute(context, sql, securityProperties.getMaxRows(),
                    securityProperties.getTimeoutSeconds(), policy);
            success = true;
            return result;
        } catch (InvalidToolInputException | QueryLimitExceededException | InvalidSqlException
                | UnsupportedSqlCommandException | UnauthorizedSchemaException | UnauthorizedTableException e) {
            allowed = false;
            errorType = e.getClass().getSimpleName();
            throw e;
        } catch (Exception e) {
            errorType = e.getClass().getSimpleName();
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            int rowCount = result != null ? result.metadata().rowCount() : 0;
            auditPort.logEvent(new QueryAuditEvent(
                    Instant.now(),
                    "execute_query",
                    resolvedConnectionId,
                    allowed,
                    queryHash(sql),
                    duration,
                    rowCount,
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

    private String queryHash(String sql) {
        if (sql == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(sql.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }
}
