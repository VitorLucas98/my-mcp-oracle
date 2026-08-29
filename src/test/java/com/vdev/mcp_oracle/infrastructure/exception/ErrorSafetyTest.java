package com.vdev.mcp_oracle.infrastructure.exception;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.DescribeTableRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.DescribeTableResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.FindColumnsRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.FindColumnsResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListTablesResponse;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.DescribeTableTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.FindColumnsTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListTablesTool;
import com.vdev.mcp_oracle.application.port.in.DescribeTableUseCase;
import com.vdev.mcp_oracle.application.port.in.ExecuteQueryUseCase;
import com.vdev.mcp_oracle.application.port.in.FindColumnsUseCase;
import com.vdev.mcp_oracle.application.port.in.ListTablesUseCase;
import com.vdev.mcp_oracle.domain.exception.OracleQueryException;
import com.vdev.mcp_oracle.domain.exception.QueryTimeoutException;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that no client-facing response from any of the four tools, success
 * or error, ever surfaces credentials, connection strings, or stack traces
 * (SC-005; spec Acceptance Scenario US6.5; FR-025, FR-026).
 *
 * <p>Each test simulates an underlying failure whose real detail (a raw
 * {@link SQLException} message, or an entirely unexpected exception) carries
 * exactly the kind of sensitive content that must never reach the client, then
 * asserts the mapped {@link ErrorResponse#message()} contains none of it.
 */
class ErrorSafetyTest {

    private static final String SENSITIVE_SQL_EXCEPTION_MESSAGE =
            "ORA-01017: invalid username/password; logon denied for jdbc:oracle:thin:@10.0.0.5:1521/prod "
                    + "user=mcp_reader password=hunter2";

    private static final String SENSITIVE_UNEXPECTED_MESSAGE =
            "Connection refused: user=mcp_reader password=Sup3rSecret jdbc:oracle:thin:@db-internal:1521/prod "
                    + "at com.vdev.mcp_oracle.adapter.out.oracle.query.OracleQueryAdapter.execute(OracleQueryAdapter.java:44)";

    private static final List<String> FORBIDDEN_SUBSTRINGS = List.of(
            "password", "hunter2", "sup3rsecret", "jdbc:", "ora-01017", "10.0.0.5", "db-internal",
            "at com.vdev.mcp_oracle", ".java:"
    );

    private void assertSafe(ErrorResponse error) {
        assertNotNull(error);
        assertNotNull(error.message());
        String lowerCaseMessage = error.message().toLowerCase(Locale.ROOT);
        for (String forbidden : FORBIDDEN_SUBSTRINGS) {
            assertFalse(lowerCaseMessage.contains(forbidden.toLowerCase(Locale.ROOT)),
                    "Error message leaked sensitive content '" + forbidden + "': " + error.message());
        }
    }

    @Test
    void listTables_databaseFailure_returnsSafeError() {
        ListTablesUseCase useCase = mock(ListTablesUseCase.class);
        when(useCase.listTables()).thenThrow(
                new OracleQueryException("Failed to list tables", new SQLException(SENSITIVE_SQL_EXCEPTION_MESSAGE)));
        ListTablesTool tool = new ListTablesTool(useCase, new ExceptionToErrorMapper());

        ListTablesResponse response = tool.listTables();

        assertSafe(response.error());
    }

    @Test
    void listTables_unexpectedFailure_returnsSafeError() {
        ListTablesUseCase useCase = mock(ListTablesUseCase.class);
        when(useCase.listTables()).thenThrow(new RuntimeException(SENSITIVE_UNEXPECTED_MESSAGE));
        ListTablesTool tool = new ListTablesTool(useCase, new ExceptionToErrorMapper());

        ListTablesResponse response = tool.listTables();

        assertSafe(response.error());
    }

    @Test
    void describeTable_databaseFailure_returnsSafeError() {
        DescribeTableUseCase useCase = mock(DescribeTableUseCase.class);
        when(useCase.describeTable("APP", "CUSTOMERS")).thenThrow(
                new OracleQueryException("Failed to describe table", new SQLException(SENSITIVE_SQL_EXCEPTION_MESSAGE)));
        DescribeTableTool tool = new DescribeTableTool(useCase, new ExceptionToErrorMapper());

        DescribeTableResponse response = tool.describeTable(new DescribeTableRequest("APP", "CUSTOMERS"));

        assertSafe(response.error());
    }

    @Test
    void describeTable_unexpectedFailure_returnsSafeError() {
        DescribeTableUseCase useCase = mock(DescribeTableUseCase.class);
        when(useCase.describeTable("APP", "CUSTOMERS")).thenThrow(new RuntimeException(SENSITIVE_UNEXPECTED_MESSAGE));
        DescribeTableTool tool = new DescribeTableTool(useCase, new ExceptionToErrorMapper());

        DescribeTableResponse response = tool.describeTable(new DescribeTableRequest("APP", "CUSTOMERS"));

        assertSafe(response.error());
    }

    @Test
    void findColumns_databaseFailure_returnsSafeError() {
        FindColumnsUseCase useCase = mock(FindColumnsUseCase.class);
        when(useCase.findColumns("EMAIL")).thenThrow(
                new OracleQueryException("Failed to find columns", new SQLException(SENSITIVE_SQL_EXCEPTION_MESSAGE)));
        FindColumnsTool tool = new FindColumnsTool(useCase, new ExceptionToErrorMapper());

        FindColumnsResponse response = tool.findColumns(new FindColumnsRequest("EMAIL"));

        assertSafe(response.error());
    }

    @Test
    void findColumns_unexpectedFailure_returnsSafeError() {
        FindColumnsUseCase useCase = mock(FindColumnsUseCase.class);
        when(useCase.findColumns("EMAIL")).thenThrow(new RuntimeException(SENSITIVE_UNEXPECTED_MESSAGE));
        FindColumnsTool tool = new FindColumnsTool(useCase, new ExceptionToErrorMapper());

        FindColumnsResponse response = tool.findColumns(new FindColumnsRequest("EMAIL"));

        assertSafe(response.error());
    }

    @Test
    void executeQuery_databaseFailure_returnsSafeError() {
        String sql = "SELECT * FROM app.customers";
        ExecuteQueryUseCase useCase = mock(ExecuteQueryUseCase.class);
        when(useCase.execute(new com.vdev.mcp_oracle.domain.model.Query(sql))).thenThrow(
                new OracleQueryException("Failed to execute query", new SQLException(SENSITIVE_SQL_EXCEPTION_MESSAGE)));
        ExecuteQueryTool tool = new ExecuteQueryTool(useCase, new ExceptionToErrorMapper());

        ExecuteQueryResponse response = tool.executeQuery(new ExecuteQueryRequest(sql));

        assertSafe(response.error());
    }

    @Test
    void executeQuery_timeout_returnsSafeError() {
        String sql = "SELECT * FROM app.customers";
        ExecuteQueryUseCase useCase = mock(ExecuteQueryUseCase.class);
        when(useCase.execute(new com.vdev.mcp_oracle.domain.model.Query(sql)))
                .thenThrow(new QueryTimeoutException(30, new SQLException(SENSITIVE_SQL_EXCEPTION_MESSAGE)));
        ExecuteQueryTool tool = new ExecuteQueryTool(useCase, new ExceptionToErrorMapper());

        ExecuteQueryResponse response = tool.executeQuery(new ExecuteQueryRequest(sql));

        assertSafe(response.error());
    }

    @Test
    void executeQuery_unexpectedFailure_returnsSafeError() {
        String sql = "SELECT * FROM app.customers";
        ExecuteQueryUseCase useCase = mock(ExecuteQueryUseCase.class);
        when(useCase.execute(new com.vdev.mcp_oracle.domain.model.Query(sql)))
                .thenThrow(new RuntimeException(SENSITIVE_UNEXPECTED_MESSAGE));
        ExecuteQueryTool tool = new ExecuteQueryTool(useCase, new ExceptionToErrorMapper());

        ExecuteQueryResponse response = tool.executeQuery(new ExecuteQueryRequest(sql));

        assertSafe(response.error());
    }
}
