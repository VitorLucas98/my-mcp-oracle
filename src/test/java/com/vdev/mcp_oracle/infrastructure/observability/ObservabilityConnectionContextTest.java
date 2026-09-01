package com.vdev.mcp_oracle.infrastructure.observability;

import com.vdev.mcp_oracle.application.service.ExecuteQueryService;
import com.vdev.mcp_oracle.application.service.ListTablesService;
import com.vdev.mcp_oracle.domain.exception.QueryTimeoutException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryExecutionMetadata;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit test verifying that MetricsAspect extracts connectionId from ConnectionContext arguments
 * and tags Micrometer metrics appropriately, and LoggingAuditAdapter logs safe connection identifiers (T042).
 */
class ObservabilityConnectionContextTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MetricsAspect aspect = new MetricsAspect(registry);
    private final LoggingAuditAdapter auditAdapter = new LoggingAuditAdapter();

    @Test
    @DisplayName("MetricsAspect extracts connectionId tag from ConnectionContext argument on successful invocation")
    void extractsConnectionIdFromConnectionContext() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ExecuteQueryService target = mock(ExecuteQueryService.class);
        ConnectionContext context = new ConnectionContext("prod-db");
        QueryResult result = new QueryResult(
                List.of(new QueryColumn("ID", "NUMBER")),
                List.of(),
                new QueryExecutionMetadata(5, false, 25));

        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[]{context});
        when(joinPoint.proceed()).thenReturn(result);

        Object returned = aspect.recordToolInvocation(joinPoint);

        assertThat(returned).isSameAs(result);
        assertThat(registry.counter("mcp.tool.invocations", "tool", "execute_query", "outcome", "success", "connection", "prod-db").count())
                .isEqualTo(1.0);
        assertThat(registry.counter("query.executions", "connection", "prod-db").count()).isEqualTo(1.0);
        assertThat(registry.get("query.execution.time").tag("connection", "prod-db").timer().count()).isEqualTo(1);
        assertThat(registry.get("query.rows.returned").tag("connection", "prod-db").summary().totalAmount()).isEqualTo(5.0);
    }

    @Test
    @DisplayName("MetricsAspect extracts connectionId from ConnectionProfile argument")
    void extractsConnectionIdFromConnectionProfile() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ListTablesService target = mock(ListTablesService.class);
        ConnectionProfile profile = new ConnectionProfile("analytics-db", "Analytics", "host", 1521, "ORCLPDB1", null, null, "user", "HR", Map.of());

        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[]{profile});
        when(joinPoint.proceed()).thenReturn(List.of());

        aspect.recordToolInvocation(joinPoint);

        assertThat(registry.counter("mcp.tool.invocations", "tool", "list_tables", "outcome", "success", "connection", "analytics-db").count())
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("MetricsAspect falls back to 'none' when arguments contain no ConnectionContext or profile")
    void fallsBackToNoneWhenNoConnectionProvided() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ListTablesService target = mock(ListTablesService.class);

        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[]{"other-string-arg"});
        when(joinPoint.proceed()).thenReturn(List.of());

        aspect.recordToolInvocation(joinPoint);

        assertThat(registry.counter("mcp.tool.invocations", "tool", "list_tables", "outcome", "success", "connection", "none").count())
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("MetricsAspect tags query error and timeout metrics with connectionId on failure")
    void tagsQueryFailuresWithConnectionId() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ExecuteQueryService target = mock(ExecuteQueryService.class);
        ConnectionContext context = new ConnectionContext("staging-db");

        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[]{context});
        when(joinPoint.proceed()).thenThrow(new QueryTimeoutException(15, null));

        assertThrows(QueryTimeoutException.class, () -> aspect.recordToolInvocation(joinPoint));

        assertThat(registry.counter("mcp.tool.invocations", "tool", "execute_query", "outcome", "failure", "connection", "staging-db").count())
                .isEqualTo(1.0);
        assertThat(registry.counter("query.timeouts", "connection", "staging-db").count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("MetricsAspect tags query rejection metrics with connectionId")
    void tagsQueryRejectionsWithConnectionId() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        ExecuteQueryService target = mock(ExecuteQueryService.class);
        ConnectionContext context = new ConnectionContext("dev-db");

        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[]{context});
        when(joinPoint.proceed()).thenThrow(new UnauthorizedSchemaException("SYS"));

        assertThrows(UnauthorizedSchemaException.class, () -> aspect.recordToolInvocation(joinPoint));

        assertThat(registry.counter("mcp.tool.invocations", "tool", "execute_query", "outcome", "failure", "connection", "dev-db").count())
                .isEqualTo(1.0);
        assertThat(registry.counter("query.rejections", "reason", "UnauthorizedSchemaException", "connection", "dev-db").count())
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("LoggingAuditAdapter safely logs audit events with connectionId and null connectionId")
    void loggingAuditAdapterLogsSafeConnectionId() {
        QueryAuditEvent eventWithConn = new QueryAuditEvent(
                Instant.now(),
                "execute_query",
                "finance-db",
                true,
                "a1b2c3d4",
                42,
                10,
                true,
                null
        );

        assertDoesNotThrow(() -> auditAdapter.logEvent(eventWithConn));

        QueryAuditEvent eventWithoutConn = new QueryAuditEvent(
                Instant.now(),
                "list_connections",
                null,
                true,
                null,
                5,
                2,
                true,
                null
        );

        assertDoesNotThrow(() -> auditAdapter.logEvent(eventWithoutConn));
    }
}
