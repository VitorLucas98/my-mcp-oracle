package com.vdev.mcp_oracle.adapter.out.oracle.metadata;

import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.exception.OracleQueryException;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class OracleMetadataAdapter implements MetadataPort {

    private final JdbcTemplate jdbcTemplate;

    public OracleMetadataAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<TableInfo> findTables(Set<String> allowedSchemas) {
        if (allowedSchemas == null || allowedSchemas.isEmpty()) {
            return Collections.emptyList();
        }

        String inClause = allowedSchemas.stream()
                .map(s -> "?")
                .collect(Collectors.joining(","));
        
        String sql = "SELECT OWNER, TABLE_NAME FROM ALL_TABLES WHERE OWNER IN (" + inClause + ")";
        Object[] args = allowedSchemas.toArray();

        try {
            return jdbcTemplate.query(sql, (ResultSet rs, int rowNum) -> 
                    new TableInfo(rs.getString("OWNER"), rs.getString("TABLE_NAME")),
                    args);
        } catch (Exception e) {
            throw new OracleQueryException("Failed to query ALL_TABLES", e);
        }
    }
}
