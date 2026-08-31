package com.vdev.mcp_oracle.adapter.out.oracle.metadata;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.service.DescribeTableService;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.model.ColumnMetadata;
import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.connection.ConnectionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
public class OracleMetadataAdapterDescribeTableIT {

    @Container
    static OracleContainer oracle = new OracleContainer("gvenzl/oracle-free:slim-faststart")
            .withUsername("testuser")
            .withPassword("testpass")
            .withCopyFileToContainer(
                    MountableFile.forClasspathResource("init.sql"),
                    "/container-entrypoint-initdb.d/init.sql"
            );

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

    private static final AuditPort auditPort = Mockito.mock(AuditPort.class);
    private final ConnectionContext context = new ConnectionContext("default");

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
    void testDescribeTable_authorizedTable() {
        // Direct adapter test
        Optional<TableMetadata> metadataOpt = adapter.describeTable(context, "TESTUSER", "EMPLOYEES");
        assertTrue(metadataOpt.isPresent());
        TableMetadata metadata = metadataOpt.get();
        assertEquals("TESTUSER", metadata.schema());
        assertEquals("EMPLOYEES", metadata.tableName());
        
        List<ColumnMetadata> columns = metadata.columns();
        assertEquals(3, columns.size());
        
        // Ordinal position 1: EMPLOYEE_ID
        ColumnMetadata col1 = columns.stream().filter(c -> c.ordinalPosition() == 1).findFirst().orElseThrow();
        assertEquals("EMPLOYEE_ID", col1.name());
        assertEquals("NUMBER", col1.dataType());
        assertEquals(6, col1.size());
        assertFalse(col1.nullable());
        
        // Ordinal position 2: FIRST_NAME
        ColumnMetadata col2 = columns.stream().filter(c -> c.ordinalPosition() == 2).findFirst().orElseThrow();
        assertEquals("FIRST_NAME", col2.name());
        assertEquals("VARCHAR2", col2.dataType());
        assertEquals(20, col2.size());
        assertTrue(col2.nullable());

        // Now test through Service with authorized policies
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        DescribeTableService service = new DescribeTableService(adapter, policyProvider, auditPort, connectionManager);
        Optional<TableMetadata> serviceResult = service.describeTable("TESTUSER", "EMPLOYEES");
        assertTrue(serviceResult.isPresent());
    }

    @Test
    void testDescribeTable_ambiguousUnqualifiedName() {
        // Direct adapter should find schemas containing the table
        List<String> schemas = adapter.findSchemasContaining(context, "DUPLICATED");
        assertTrue(schemas.contains("SCHEMA_A"));
        assertTrue(schemas.contains("SCHEMA_B"));

        // With both schemas allowed in access policy, resolve unqualified name should fail with ambiguous exception
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("SCHEMA_A", "SCHEMA_B"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        DescribeTableService service = new DescribeTableService(adapter, policyProvider, auditPort, connectionManager);
        
        assertThrows(InvalidToolInputException.class, () -> {
            service.describeTable(null, "DUPLICATED");
        });

        // If only SCHEMA_A is allowed, it should resolve to SCHEMA_A.DUPLICATED
        AccessPolicyProvider singlePolicyProvider = () -> new AccessPolicy(
                Set.of("SCHEMA_A"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        DescribeTableService serviceSingle = new DescribeTableService(adapter, singlePolicyProvider, auditPort, connectionManager);
        Optional<TableMetadata> singleResult = serviceSingle.describeTable(null, "DUPLICATED");
        assertTrue(singleResult.isPresent());
        assertEquals("SCHEMA_A", singleResult.get().schema());
    }

    @Test
    void testDescribeTable_nonexistentTable() {
        // Direct adapter test
        Optional<TableMetadata> metadataOpt = adapter.describeTable(context, "TESTUSER", "NONEXISTENT");
        assertTrue(metadataOpt.isEmpty());

        // Service test
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Collections.emptySet(),
                Collections.emptySet()
        );
        DescribeTableService service = new DescribeTableService(adapter, policyProvider, auditPort, connectionManager);
        Optional<TableMetadata> serviceResult = service.describeTable("TESTUSER", "NONEXISTENT");
        assertTrue(serviceResult.isEmpty());
    }

    @Test
    void testDescribeTable_deniedTable() {
        // Service test with denied table
        AccessPolicyProvider policyProvider = () -> new AccessPolicy(
                Set.of("TESTUSER"),
                Set.of("TESTUSER.SALARIES"),
                Collections.emptySet()
        );
        DescribeTableService service = new DescribeTableService(adapter, policyProvider, auditPort, connectionManager);
        
        assertThrows(UnauthorizedTableException.class, () -> {
            service.describeTable("TESTUSER", "SALARIES");
        });

        // Also verify that finding schema containing denied table returns empty optional if it was unqualified
        Optional<TableMetadata> resultUnqualified = service.describeTable(null, "SALARIES");
        assertTrue(resultUnqualified.isEmpty());
    }
}
