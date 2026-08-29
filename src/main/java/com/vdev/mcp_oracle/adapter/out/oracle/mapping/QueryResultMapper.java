package com.vdev.mcp_oracle.adapter.out.oracle.mapping;

import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryRow;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.domain.policy.MaskingStrategy;
import org.springframework.stereotype.Component;

import java.sql.Blob;
import java.sql.Clob;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Maps a JDBC {@link ResultSet} produced by {@code execute_query} into the
 * database-independent {@link QueryColumn}/{@link QueryRow} shape (FR-017),
 * applying the CLOB/BLOB safe-serialization strategy (FR-018, data-model.md
 * §3) and the masking stage (FR-019, FR-020) before a row is client-facing.
 */
@Component
public class QueryResultMapper {

    private static final int MAX_CLOB_INLINE_CHARS = 4000;

    private final MaskingStrategy maskingStrategy;

    public QueryResultMapper(MaskingStrategy maskingStrategy) {
        this.maskingStrategy = maskingStrategy;
    }

    public List<QueryColumn> mapColumns(ResultSetMetaData metaData) throws SQLException {
        List<QueryColumn> columns = new java.util.ArrayList<>();
        int columnCount = metaData.getColumnCount();
        for (int i = 1; i <= columnCount; i++) {
            columns.add(new QueryColumn(metaData.getColumnLabel(i), canonicalDataType(metaData, i)));
        }
        return columns;
    }

    public QueryRow mapRow(ResultSet resultSet, List<QueryColumn> columns, AccessPolicy accessPolicy) throws SQLException {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            QueryColumn column = columns.get(i);
            int columnIndex = i + 1;

            Object rawValue = mapValue(resultSet, columnIndex, column.dataType());
            Object value = accessPolicy.isColumnMasked(column.name())
                    ? maskingStrategy.mask(column.name(), rawValue)
                    : rawValue;

            values.put(column.name(), value);
        }
        return new QueryRow(values);
    }

    private Object mapValue(ResultSet resultSet, int columnIndex, String dataType) throws SQLException {
        Object value = switch (dataType) {
            case "CLOB" -> mapClob(resultSet, columnIndex);
            case "BLOB" -> mapBlob(resultSet, columnIndex);
            case "NUMBER" -> resultSet.getBigDecimal(columnIndex);
            case "DATE", "TIMESTAMP" -> {
                var timestamp = resultSet.getTimestamp(columnIndex);
                yield timestamp == null ? null : timestamp.toLocalDateTime();
            }
            case "TIMESTAMP_WITH_TIME_ZONE" -> {
                var offsetDateTime = resultSet.getObject(columnIndex, java.time.OffsetDateTime.class);
                yield offsetDateTime;
            }
            case "BOOLEAN" -> resultSet.getBoolean(columnIndex);
            default -> resultSet.getString(columnIndex);
        };
        return resultSet.wasNull() ? null : value;
    }

    private String mapClob(ResultSet resultSet, int columnIndex) throws SQLException {
        Clob clob = resultSet.getClob(columnIndex);
        if (clob == null) {
            return null;
        }
        try {
            long length = clob.length();
            if (length <= MAX_CLOB_INLINE_CHARS) {
                return clob.getSubString(1, (int) length);
            }
            return "<clob truncated: " + length + " chars>";
        } finally {
            clob.free();
        }
    }

    private String mapBlob(ResultSet resultSet, int columnIndex) throws SQLException {
        Blob blob = resultSet.getBlob(columnIndex);
        if (blob == null) {
            return null;
        }
        try {
            return "<blob: " + blob.length() + " bytes>";
        } finally {
            blob.free();
        }
    }

    private String canonicalDataType(ResultSetMetaData metaData, int columnIndex) throws SQLException {
        return switch (metaData.getColumnType(columnIndex)) {
            case Types.VARCHAR, Types.NVARCHAR, Types.LONGVARCHAR, Types.LONGNVARCHAR -> "VARCHAR";
            case Types.CHAR, Types.NCHAR -> "CHAR";
            case Types.NUMERIC, Types.DECIMAL, Types.INTEGER, Types.BIGINT, Types.SMALLINT,
                 Types.TINYINT, Types.DOUBLE, Types.FLOAT, Types.REAL -> "NUMBER";
            case Types.DATE -> "DATE";
            case Types.TIMESTAMP -> "TIMESTAMP";
            case Types.TIMESTAMP_WITH_TIMEZONE -> "TIMESTAMP_WITH_TIME_ZONE";
            case Types.CLOB, Types.NCLOB -> "CLOB";
            case Types.BLOB, Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY -> "BLOB";
            case Types.BOOLEAN, Types.BIT -> "BOOLEAN";
            case Types.NULL -> "NULL";
            default -> metaData.getColumnTypeName(columnIndex).toUpperCase();
        };
    }
}
