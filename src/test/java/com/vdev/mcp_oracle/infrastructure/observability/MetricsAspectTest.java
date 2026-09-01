package com.vdev.mcp_oracle.infrastructure.observability;

import com.vdev.mcp_oracle.application.service.ExecuteQueryService;
import com.vdev.mcp_oracle.application.service.ListTablesService;
import com.vdev.mcp_oracle.domain.exception.QueryTimeoutException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryExecutionMetadata;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MetricsAspectTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MetricsAspect aspect = new MetricsAspect(registry);

    @Test
    void recordsSuccessfulToolInvocationAndQueryMeters() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ExecuteQueryService target = mock(ExecuteQueryService.class);
        QueryResult result = new QueryResult(
                List.of(new QueryColumn("ID", "NUMBER")),
                List.of(),
                new QueryExecutionMetadata(3, false, 10));
        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.proceed()).thenReturn(result);

        Object returned = aspect.recordToolInvocation(joinPoint);

        assertThat(returned).isSameAs(result);
        assertThat(registry.counter("mcp.tool.invocations", "tool", "execute_query", "outcome", "success", "connection", "none").count())
                .isEqualTo(1.0);
        assertThat(registry.counter("query.executions", "connection", "none").count()).isEqualTo(1.0);
        assertThat(registry.get("query.execution.time").tag("connection", "none").timer().count()).isEqualTo(1);
        assertThat(registry.get("query.rows.returned").tag("connection", "none").summary().totalAmount()).isEqualTo(3.0);
    }

    @Test
    void classifiesTimeoutFailuresSeparatelyFromRejections() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ExecuteQueryService target = mock(ExecuteQueryService.class);
        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.proceed()).thenThrow(new QueryTimeoutException(30, null));

        org.junit.jupiter.api.Assertions.assertThrows(QueryTimeoutException.class,
                () -> aspect.recordToolInvocation(joinPoint));

        assertThat(registry.counter("mcp.tool.invocations", "tool", "execute_query", "outcome", "failure", "connection", "none").count())
                .isEqualTo(1.0);
        assertThat(registry.counter("query.timeouts", "connection", "none").count()).isEqualTo(1.0);
        assertThat(registry.find("query.rejections").counters()).isEmpty();
    }

    @Test
    void classifiesAuthorizationFailuresAsRejections() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ExecuteQueryService target = mock(ExecuteQueryService.class);
        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.proceed()).thenThrow(new UnauthorizedSchemaException("SECRET"));

        org.junit.jupiter.api.Assertions.assertThrows(UnauthorizedSchemaException.class,
                () -> aspect.recordToolInvocation(joinPoint));

        assertThat(registry.counter("query.rejections", "reason", "UnauthorizedSchemaException", "connection", "none").count())
                .isEqualTo(1.0);
        assertThat(registry.find("query.timeouts").counters()).isEmpty();
    }

    @Test
    void doesNotRecordQueryMetersForOtherTools() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ListTablesService target = mock(ListTablesService.class);
        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.proceed()).thenReturn(List.of());

        aspect.recordToolInvocation(joinPoint);

        assertThat(registry.counter("mcp.tool.invocations", "tool", "list_tables", "outcome", "success", "connection", "none").count())
                .isEqualTo(1.0);
        assertThat(registry.find("query.executions").counter()).isNull();
    }
}
