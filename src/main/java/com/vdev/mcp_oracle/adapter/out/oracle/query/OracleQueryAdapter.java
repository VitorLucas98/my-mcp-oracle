package com.vdev.mcp_oracle.adapter.out.oracle.query;

import com.vdev.mcp_oracle.adapter.out.oracle.mapping.QueryResultMapper;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.domain.exception.OracleQueryException;
import com.vdev.mcp_oracle.domain.exception.QueryTimeoutException;
import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryExecutionMetadata;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.QueryRow;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.util.ArrayList;
import java.util.List;

/**
 * Executes an already-validated, already-authorized {@code SELECT} via JDBC.
 * Row/timeout limits are enforced at the {@link PreparedStatement} layer
 * (research.md §6-7) rather than by rewriting the validated SQL text.
 */
@Component
public class OracleQueryAdapter implements QueryExecutionPort {

    private final DataSource dataSource;
    private final QueryResultMapper queryResultMapper;

    public OracleQueryAdapter(DataSource dataSource, QueryResultMapper queryResultMapper) {
        this.dataSource = dataSource;
        this.queryResultMapper = queryResultMapper;
    }

    @Override
    public QueryResult execute(String sql, int maxRows, int timeoutSeconds, AccessPolicy accessPolicy) {
        long startTime = System.currentTimeMillis();

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setMaxRows(maxRows + 1);
            statement.setQueryTimeout(timeoutSeconds);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<QueryColumn> columns = queryResultMapper.mapColumns(resultSet.getMetaData());

                List<QueryRow> rows = new ArrayList<>();
                while (resultSet.next()) {
                    rows.add(queryResultMapper.mapRow(resultSet, columns, accessPolicy));
                }

                boolean resultLimited = rows.size() > maxRows;
                if (resultLimited) {
                    rows = rows.subList(0, maxRows);
                }

                long executionTimeMillis = System.currentTimeMillis() - startTime;
                QueryExecutionMetadata metadata = new QueryExecutionMetadata(rows.size(), resultLimited, executionTimeMillis);
                return new QueryResult(columns, rows, metadata);
            }
        } catch (SQLTimeoutException e) {
            throw new QueryTimeoutException(timeoutSeconds, e);
        } catch (SQLException e) {
            throw new OracleQueryException("Failed to execute query", e);
        }
    }
}
