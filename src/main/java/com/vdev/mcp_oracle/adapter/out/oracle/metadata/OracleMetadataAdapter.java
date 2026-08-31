package com.vdev.mcp_oracle.adapter.out.oracle.metadata;

import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.exception.OracleQueryException;
import com.vdev.mcp_oracle.domain.model.ColumnMetadata;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import com.vdev.mcp_oracle.infrastructure.connection.DataSourceResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class OracleMetadataAdapter implements MetadataPort {

    private final DataSourceResolver dataSourceResolver;

    public OracleMetadataAdapter(DataSourceResolver dataSourceResolver) {
        this.dataSourceResolver = dataSourceResolver;
    }

    private JdbcTemplate getJdbcTemplate(ConnectionContext context) {
        DataSource ds = dataSourceResolver.resolve(context.connectionId());
        return new JdbcTemplate(ds);
    }

    @Override
    public List<TableInfo> findTables(ConnectionContext context, Set<String> allowedSchemas) {
        if (allowedSchemas == null || allowedSchemas.isEmpty()) {
            return Collections.emptyList();
        }

        String inClause = allowedSchemas.stream()
                .map(s -> "?")
                .collect(Collectors.joining(","));
        
        String sql = "SELECT OWNER, TABLE_NAME FROM ALL_TABLES WHERE OWNER IN (" + inClause + ")";
        Object[] args = allowedSchemas.toArray();

        try {
            return getJdbcTemplate(context).query(sql, (ResultSet rs, int rowNum) -> 
                    new TableInfo(rs.getString("OWNER"), rs.getString("TABLE_NAME")),
                    args);
        } catch (Exception e) {
            throw new OracleQueryException("Failed to query ALL_TABLES", e);
        }
    }

    @Override
    public Optional<TableMetadata> describeTable(ConnectionContext context, String schema, String table) {
        String sql = "SELECT COLUMN_NAME, DATA_TYPE, DATA_LENGTH, DATA_PRECISION, CHAR_LENGTH, NULLABLE, COLUMN_ID " +
                     "FROM ALL_TAB_COLUMNS " +
                     "WHERE OWNER = ? AND TABLE_NAME = ? " +
                     "ORDER BY COLUMN_ID ASC";

        try {
            List<ColumnMetadata> columns = getJdbcTemplate(context).query(sql, (rs, rowNum) -> {
                String name = rs.getString("COLUMN_NAME");
                String dataType = rs.getString("DATA_TYPE");
                Integer size = null;
                if (dataType != null) {
                    String upperType = dataType.toUpperCase();
                    if (upperType.contains("CHAR") || upperType.contains("VARCHAR")) {
                        int charLength = rs.getInt("CHAR_LENGTH");
                        size = rs.wasNull() ? rs.getInt("DATA_LENGTH") : charLength;
                    } else if (upperType.equals("NUMBER")) {
                        int precision = rs.getInt("DATA_PRECISION");
                        if (!rs.wasNull()) {
                            size = precision;
                        }
                    }
                }
                boolean nullable = "Y".equals(rs.getString("NULLABLE"));
                int ordinalPosition = rs.getInt("COLUMN_ID");
                return new ColumnMetadata(name, dataType, size, nullable, ordinalPosition);
            }, schema.toUpperCase(), table.toUpperCase());

            if (columns.isEmpty()) {
                return Optional.empty();
            }

            return Optional.of(new TableMetadata(schema, table, columns));
        } catch (Exception e) {
            throw new OracleQueryException("Failed to query ALL_TAB_COLUMNS for table " + schema + "." + table, e);
        }
    }

    @Override
    public List<String> findSchemasContaining(ConnectionContext context, String table) {
        String sql = "SELECT OWNER FROM ALL_TABLES WHERE TABLE_NAME = ?";

        try {
            return getJdbcTemplate(context).query(sql, (rs, rowNum) -> rs.getString("OWNER"), table.toUpperCase());
        } catch (Exception e) {
            throw new OracleQueryException("Failed to query ALL_TABLES for table schemas containing " + table, e);
        }
    }

    /**
     * Returns all tables that have a column whose name matches {@code columnName}
     * case-insensitively, using the Oracle system view {@code ALL_TAB_COLUMNS}.
     */
    @Override
    public List<TableInfo> findTablesByColumn(ConnectionContext context, String columnName) {
        String sql = "SELECT OWNER, TABLE_NAME FROM ALL_TAB_COLUMNS " +
                     "WHERE UPPER(column_name) = UPPER(?) " +
                     "ORDER BY OWNER, TABLE_NAME";

        try {
            return getJdbcTemplate(context).query(sql,
                    (ResultSet rs, int rowNum) ->
                            new TableInfo(rs.getString("OWNER"), rs.getString("TABLE_NAME")),
                    columnName);
        } catch (Exception e) {
            throw new OracleQueryException(
                    "Failed to query ALL_TAB_COLUMNS for column: " + columnName, e);
        }
    }
}
