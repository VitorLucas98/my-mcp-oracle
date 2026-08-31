package com.vdev.mcp_oracle.adapter.out.oracle.connection;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.*;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListConnectionsTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.RegisterConnectionTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.RemoveConnectionTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.TestConnectionTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.UpdateConnectionTool;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
class OracleConnectionManagementIT {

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
    private RegisterConnectionTool registerTool;

    @Autowired
    private UpdateConnectionTool updateTool;

    @Autowired
    private RemoveConnectionTool removeTool;

    @Autowired
    private ListConnectionsTool listTool;

    @Autowired
    private TestConnectionTool testTool;

    @Test
    void endToEndConnectionManagementAndTesting() {
        // 1. Register profile
        RegisterConnectionRequest registerRequest = new RegisterConnectionRequest(
                "it-oracle",
                "Integration Test Oracle",
                null,
                null,
                null,
                null,
                oracle.getJdbcUrl(),
                oracle.getUsername(),
                oracle.getPassword(),
                "TESTUSER",
                null
        );
        RegisterConnectionResponse registerResponse = registerTool.registerConnection(registerRequest);
        assertNotNull(registerResponse);
        assertNull(registerResponse.error());
        assertEquals("it-oracle", registerResponse.id());
        assertEquals("UNTESTED", registerResponse.status());
        assertFalse(registerResponse.active());

        // 2. List connections - verify UNTESTED
        ListConnectionsResponse listResponse1 = listTool.listConnections();
        assertNull(listResponse1.error());
        assertTrue(listResponse1.connections().stream().anyMatch(c -> "it-oracle".equals(c.id()) && "UNTESTED".equals(c.status())));

        // 3. Test connection (Form A - registered)
        TestConnectionRequest testRegisteredRequest = new TestConnectionRequest("it-oracle", null);
        TestConnectionResponse testRegisteredResponse = testTool.testConnection(testRegisteredRequest);
        assertNull(testRegisteredResponse.error());
        assertTrue(testRegisteredResponse.success());
        assertNotNull(testRegisteredResponse.databaseType());
        assertTrue(testRegisteredResponse.databaseType().contains("Oracle"));

        // 4. List connections - verify AVAILABLE
        ListConnectionsResponse listResponse2 = listTool.listConnections();
        assertTrue(listResponse2.connections().stream().anyMatch(c -> "it-oracle".equals(c.id()) && "AVAILABLE".equals(c.status())));

        // 5. Test connection (Form B - ad-hoc candidate with valid credentials)
        CandidateConnectionRequest validCandidate = new CandidateConnectionRequest(
                null, null, null, null,
                oracle.getJdbcUrl(), oracle.getUsername(), oracle.getPassword(), null, null
        );
        TestConnectionResponse testCandidateValid = testTool.testConnection(new TestConnectionRequest(null, validCandidate));
        assertNull(testCandidateValid.error());
        assertTrue(testCandidateValid.success());
        assertNotNull(testCandidateValid.databaseType());

        // 6. Test connection (Form B - ad-hoc candidate with invalid password)
        CandidateConnectionRequest invalidCandidate = new CandidateConnectionRequest(
                null, null, null, null,
                oracle.getJdbcUrl(), oracle.getUsername(), "wrongpassword", null, null
        );
        TestConnectionResponse testCandidateInvalid = testTool.testConnection(new TestConnectionRequest(null, invalidCandidate));
        assertNull(testCandidateInvalid.error());
        assertFalse(testCandidateInvalid.success());
        assertEquals("INVALID_CREDENTIALS", testCandidateInvalid.errorType());

        // 7. Update profile - verify status resets to UNTESTED
        UpdateConnectionRequest updateRequest = new UpdateConnectionRequest(
                "it-oracle",
                "Updated IT Oracle",
                null, null, null, null,
                oracle.getJdbcUrl(), oracle.getUsername(), oracle.getPassword(), "TESTUSER", null
        );
        UpdateConnectionResponse updateResponse = updateTool.updateConnection(updateRequest);
        assertNull(updateResponse.error());
        assertEquals("UNTESTED", updateResponse.status());

        // 8. Remove profile
        RemoveConnectionResponse removeResponse = removeTool.removeConnection(new RemoveConnectionRequest("it-oracle"));
        assertNull(removeResponse.error());
        assertTrue(removeResponse.removed());

        // 9. Verify profile no longer in list
        ListConnectionsResponse listResponse3 = listTool.listConnections();
        assertFalse(listResponse3.connections().stream().anyMatch(c -> "it-oracle".equals(c.id())));
    }
}
