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
        boolean isExecuteQuery = joinPoint.getTarget() instanceof ExecuteQueryService;
        long startNanos = System.nanoTime();

        try {
            Object result = joinPoint.proceed();
            meterRegistry.counter("mcp.tool.invocations", "tool", tool, "outcome", "success").increment();
            if (isExecuteQuery && result instanceof QueryResult queryResult) {
                recordQuerySuccess(queryResult, startNanos);
            }
            return result;
        } catch (RuntimeException e) {
            meterRegistry.counter("mcp.tool.invocations", "tool", tool, "outcome", "failure").increment();
            if (isExecuteQuery) {
                recordQueryFailure(e);
            }
            throw e;
        }
    }

    private void recordQuerySuccess(QueryResult result, long startNanos) {
        meterRegistry.counter("query.executions").increment();
        meterRegistry.timer("query.execution.time")
                .record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
        meterRegistry.summary("query.rows.returned").record(result.metadata().rowCount());
    }

    private void recordQueryFailure(RuntimeException e) {
        if (e instanceof QueryTimeoutException) {
            meterRegistry.counter("query.timeouts").increment();
        } else if (isRejection(e)) {
            meterRegistry.counter("query.rejections", "reason", e.getClass().getSimpleName()).increment();
        } else {
            meterRegistry.counter("query.errors", "type", e.getClass().getSimpleName()).increment();
        }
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
            default -> simpleClassName;
        };
    }
}
