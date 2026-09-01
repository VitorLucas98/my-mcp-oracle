package com.vdev.mcp_oracle.infrastructure.observability;

import com.vdev.mcp_oracle.application.service.ExecuteQueryService;
import com.vdev.mcp_oracle.domain.exception.InvalidSqlException;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.QueryLimitExceededException;
import com.vdev.mcp_oracle.domain.exception.QueryTimeoutException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.exception.UnsupportedSqlCommandException;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import io.micrometer.core.instrument.MeterRegistry;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Wraps every application service method with the {@code mcp.tool.invocations}
 * counter, and {@link ExecuteQueryService#execute} specifically with the
 * {@code query.*} meters from research.md §9 — without either service
 * importing Micrometer (constitution Principle II: application/domain stay
 * framework-free, instrumentation lives entirely in infrastructure).
 */
@Aspect
@Component
public class MetricsAspect {

    private final MeterRegistry meterRegistry;

    public MetricsAspect(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Around("execution(public * com.vdev.mcp_oracle.application.service.*Service.*(..))")
    public Object recordToolInvocation(ProceedingJoinPoint joinPoint) throws Throwable {
        String tool = toolNameFor(joinPoint.getTarget().getClass().getSimpleName());
        String connectionId = extractConnectionId(joinPoint);
        boolean isExecuteQuery = joinPoint.getTarget() instanceof ExecuteQueryService;
        long startNanos = System.nanoTime();

        try {
            Object result = joinPoint.proceed();
            meterRegistry.counter("mcp.tool.invocations", "tool", tool, "outcome", "success", "connection", connectionId).increment();
            if (isExecuteQuery && result instanceof QueryResult queryResult) {
                recordQuerySuccess(queryResult, startNanos, connectionId);
            }
            return result;
        } catch (RuntimeException e) {
            meterRegistry.counter("mcp.tool.invocations", "tool", tool, "outcome", "failure", "connection", connectionId).increment();
            if (isExecuteQuery) {
                recordQueryFailure(e, connectionId);
            }
            throw e;
        }
    }

    private void recordQuerySuccess(QueryResult result, long startNanos, String connectionId) {
        meterRegistry.counter("query.executions", "connection", connectionId).increment();
        meterRegistry.timer("query.execution.time", "connection", connectionId)
                .record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
        meterRegistry.summary("query.rows.returned", "connection", connectionId).record(result.metadata().rowCount());
    }

    private void recordQueryFailure(RuntimeException e, String connectionId) {
        if (e instanceof QueryTimeoutException) {
            meterRegistry.counter("query.timeouts", "connection", connectionId).increment();
        } else if (isRejection(e)) {
            meterRegistry.counter("query.rejections", "reason", e.getClass().getSimpleName(), "connection", connectionId).increment();
        } else {
            meterRegistry.counter("query.errors", "type", e.getClass().getSimpleName(), "connection", connectionId).increment();
        }
    }

    private String extractConnectionId(ProceedingJoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        if (args == null) {
            return "none";
        }
        for (Object arg : args) {
            if (arg instanceof com.vdev.mcp_oracle.domain.model.ConnectionContext context) {
                if (context.connectionId() != null && !context.connectionId().isBlank()) {
                    return context.connectionId();
                }
            }
            if (arg instanceof com.vdev.mcp_oracle.domain.model.ConnectionProfile profile) {
                if (profile.id() != null && !profile.id().isBlank()) {
                    return profile.id();
                }
            }
        }
        // Several *Service methods (ListTablesService, DescribeTableService, FindColumnsService,
        // ExecuteQueryService) take a plain `String connectionId` rather than a ConnectionContext —
        // match by parameter name since there is no type to key off of.
        if (joinPoint.getSignature() instanceof MethodSignature methodSignature) {
            String[] paramNames = methodSignature.getParameterNames();
            if (paramNames != null) {
                for (int i = 0; i < paramNames.length && i < args.length; i++) {
                    if ("connectionId".equals(paramNames[i]) && args[i] instanceof String value && !value.isBlank()) {
                        return value;
                    }
                }
            }
        }
        return "none";
    }

    private boolean isRejection(RuntimeException e) {
        return e instanceof InvalidSqlException
                || e instanceof UnsupportedSqlCommandException
                || e instanceof UnauthorizedSchemaException
                || e instanceof UnauthorizedTableException
                || e instanceof QueryLimitExceededException
                || e instanceof InvalidToolInputException;
    }

    private String toolNameFor(String simpleClassName) {
        return switch (simpleClassName) {
            case "ListTablesService" -> "list_tables";
            case "DescribeTableService" -> "describe_table";
            case "FindColumnsService" -> "find_columns";
            case "ExecuteQueryService" -> "execute_query";
            case "ConnectionManagementService" -> "connection_management";
            case "LlmProviderManagementService" -> "llm_provider_management";
            default -> simpleClassName;
        };
    }
}
