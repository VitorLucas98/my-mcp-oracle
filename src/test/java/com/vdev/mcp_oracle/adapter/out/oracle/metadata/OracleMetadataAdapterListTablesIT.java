package com.vdev.mcp_oracle.adapter.out.oracle.metadata;

import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.infrastructure.connection.ConnectionManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
public class OracleMetadataAdapterListTablesIT {

    @Container
    static OracleContainer oracle = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("testuser")
            .withPassword("testpass");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", oracle::getJdbcUrl);
        registry.add("spring.datasource.username", oracle::getUsername);
        registry.add("spring.datasource.password", oracle::getPassword);
    }

    @Autowired
    private OracleMetadataAdapter adapter;

    @Autowired
    private ConnectionManager connectionManager;

    private final ConnectionContext context = new ConnectionContext("default");

    @BeforeAll
    static void setup(@Autowired JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute("CREATE TABLE allowed_table (id NUMBER)");
        jdbcTemplate.execute("CREATE TABLE denied_table (id NUMBER)");
    }

    @BeforeEach
    void initProfile() {
        if (!connectionManager.exists("default")) {
            connectionManager.register(
                    new ConnectionProfile("default", "Default", null, null, null, null,
                            oracle.getJdbcUrl(), oracle.getUsername(), "TESTUSER", null),
                    Secret.of(oracle.getPassword())
            );
            connectionManager.activate("default");
        }
    }

    @Test
    void testFindTables() {
        List<TableInfo> tables = adapter.findTables(context, Set.of("TESTUSER"));
        
        boolean foundAllowed = tables.stream().anyMatch(t -> t.tableName().equals("ALLOWED_TABLE") && t.schema().equals("TESTUSER"));
        boolean foundDenied = tables.stream().anyMatch(t -> t.tableName().equals("DENIED_TABLE") && t.schema().equals("TESTUSER"));
        
        assertTrue(foundAllowed, "Should find ALLOWED_TABLE");
        assertTrue(foundDenied, "Should find DENIED_TABLE (policy filtering happens in service)");
    }
}
