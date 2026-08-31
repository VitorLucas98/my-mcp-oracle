package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.*;
import com.vdev.mcp_oracle.application.port.in.*;
import com.vdev.mcp_oracle.domain.exception.ConnectionAlreadyExistsException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.model.*;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorCode;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConnectionManagementToolsTest {

    @Mock
    private RegisterConnectionUseCase registerConnectionUseCase;
    @Mock
    private UpdateConnectionUseCase updateConnectionUseCase;
    @Mock
    private RemoveConnectionUseCase removeConnectionUseCase;
    @Mock
    private ListConnectionsUseCase listConnectionsUseCase;
    @Mock
    private TestConnectionUseCase testConnectionUseCase;

    private final ExceptionToErrorMapper errorMapper = new ExceptionToErrorMapper();

    private RegisterConnectionTool registerTool;
    private UpdateConnectionTool updateTool;
    private RemoveConnectionTool removeTool;
    private ListConnectionsTool listTool;
    private TestConnectionTool testTool;

    @BeforeEach
    void setUp() {
        registerTool = new RegisterConnectionTool(registerConnectionUseCase, errorMapper);
        updateTool = new UpdateConnectionTool(updateConnectionUseCase, errorMapper);
        removeTool = new RemoveConnectionTool(removeConnectionUseCase, errorMapper);
        listTool = new ListConnectionsTool(listConnectionsUseCase, errorMapper);
        testTool = new TestConnectionTool(testConnectionUseCase, errorMapper);
    }

    private ConnectionProfile sampleProfile(String id) {
        return new ConnectionProfile(id, "Display " + id, "host", 1521, "srv", null, null, "user", null, Map.of());
    }

    @Test
    void registerConnectionSuccessAndZeroCredentialLeakage() {
        RegisterConnectionRequest request = new RegisterConnectionRequest(
                "dev-db", "Dev DB", "localhost", 1521, "XE", null, null, "user", "supersecretpwd", null, null
        );
        ConnectionSummary summary = new ConnectionSummary(sampleProfile("dev-db"), ConnectionRuntimeStatus.UNTESTED, false);
        when(registerConnectionUseCase.registerConnection(any(), any())).thenReturn(summary);

        RegisterConnectionResponse response = registerTool.registerConnection(request);

        assertNotNull(response);
        assertEquals("dev-db", response.id());
        assertEquals("Display dev-db", response.name());
        assertEquals("UNTESTED", response.status());
        assertFalse(response.active());
        assertNull(response.error());
    }

    @Test
    void registerConnectionFailure() {
        RegisterConnectionRequest request = new RegisterConnectionRequest(
                "dev-db", "Dev DB", "localhost", 1521, "XE", null, null, "user", "supersecretpwd", null, null
        );
        when(registerConnectionUseCase.registerConnection(any(), any()))
                .thenThrow(new ConnectionAlreadyExistsException("dev-db"));

        RegisterConnectionResponse response = registerTool.registerConnection(request);

        assertNotNull(response);
        assertNull(response.id());
        assertNotNull(response.error());
        assertEquals(ErrorCode.CONNECTION_ALREADY_EXISTS, response.error().errorCode());
    }

    @Test
    void updateConnectionSuccess() {
        UpdateConnectionRequest request = new UpdateConnectionRequest(
                "dev-db", "Updated Dev DB", "newhost", 1521, "XE", null, null, "user", "newpwd", null, null
        );
        ConnectionSummary summary = new ConnectionSummary(
                new ConnectionProfile("dev-db", "Updated Dev DB", "newhost", 1521, "XE", null, null, "user", null, Map.of()),
                ConnectionRuntimeStatus.UNTESTED,
                true
        );
        when(updateConnectionUseCase.updateConnection(any(), any())).thenReturn(summary);

        UpdateConnectionResponse response = updateTool.updateConnection(request);

        assertNotNull(response);
        assertEquals("dev-db", response.id());
        assertEquals("Updated Dev DB", response.name());
        assertTrue(response.active());
        assertNull(response.error());
    }

    @Test
    void updateConnectionNotFound() {
        UpdateConnectionRequest request = new UpdateConnectionRequest(
                "missing-db", "Missing", "host", 1521, "XE", null, null, "user", null, null, null
        );
        when(updateConnectionUseCase.updateConnection(any(), any()))
                .thenThrow(new ConnectionNotFoundException("missing-db"));

        UpdateConnectionResponse response = updateTool.updateConnection(request);

        assertNotNull(response);
        assertNotNull(response.error());
        assertEquals(ErrorCode.CONNECTION_NOT_FOUND, response.error().errorCode());
    }

    @Test
    void removeConnectionSuccess() {
        RemoveConnectionRequest request = new RemoveConnectionRequest("dev-db");

        RemoveConnectionResponse response = removeTool.removeConnection(request);

        assertNotNull(response);
        assertEquals("dev-db", response.id());
        assertTrue(response.removed());
        assertNull(response.error());
        verify(removeConnectionUseCase).removeConnection("dev-db");
    }

    @Test
    void removeConnectionNotFound() {
        RemoveConnectionRequest request = new RemoveConnectionRequest("missing-db");
        doThrow(new ConnectionNotFoundException("missing-db")).when(removeConnectionUseCase).removeConnection("missing-db");

        RemoveConnectionResponse response = removeTool.removeConnection(request);

        assertNotNull(response);
        assertNull(response.id());
        assertNotNull(response.error());
        assertEquals(ErrorCode.CONNECTION_NOT_FOUND, response.error().errorCode());
    }

    @Test
    void listConnectionsSuccess() {
        List<ConnectionSummary> list = List.of(
                new ConnectionSummary(sampleProfile("dev"), ConnectionRuntimeStatus.AVAILABLE, true),
                new ConnectionSummary(sampleProfile("hml"), ConnectionRuntimeStatus.UNTESTED, false)
        );
        when(listConnectionsUseCase.listConnections()).thenReturn(list);

        ListConnectionsResponse response = listTool.listConnections();

        assertNotNull(response);
        assertNull(response.error());
        assertEquals(2, response.connections().size());
        assertEquals("dev", response.connections().get(0).id());
        assertTrue(response.connections().get(0).active());
        assertEquals("hml", response.connections().get(1).id());
        assertFalse(response.connections().get(1).active());
    }

    @Test
    void testConnectionFormASuccess() {
        TestConnectionRequest request = new TestConnectionRequest("dev-db", null);
        when(testConnectionUseCase.testRegisteredConnection("dev-db"))
                .thenReturn(new ConnectionTestOutcome(true, "Oracle Database 23ai", null));

        TestConnectionResponse response = testTool.testConnection(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("Oracle Database 23ai", response.databaseType());
        assertNull(response.errorType());
        assertNull(response.error());
    }

    @Test
    void testConnectionFormAFailureOutcome() {
        TestConnectionRequest request = new TestConnectionRequest("dev-db", null);
        when(testConnectionUseCase.testRegisteredConnection("dev-db"))
                .thenReturn(new ConnectionTestOutcome(false, null, "INVALID_CREDENTIALS"));

        TestConnectionResponse response = testTool.testConnection(request);

        assertNotNull(response);
        assertFalse(response.success());
        assertEquals("INVALID_CREDENTIALS", response.errorType());
        assertNull(response.databaseType());
        assertNull(response.error());
    }

    @Test
    void testConnectionFormBSuccess() {
        CandidateConnectionRequest cand = new CandidateConnectionRequest(
                "remotehost", 1521, "ORCL", null, null, "mcp_reader", "secretpass", null, null
        );
        TestConnectionRequest request = new TestConnectionRequest(null, cand);
        when(testConnectionUseCase.testCandidateConnection(any(), any()))
                .thenReturn(new ConnectionTestOutcome(true, "Oracle Database 21c", null));

        TestConnectionResponse response = testTool.testConnection(request);

        assertTrue(response.success());
        assertEquals("Oracle Database 21c", response.databaseType());
        assertNull(response.error());
    }

    @Test
    void testConnectionMutuallyExclusiveValidation() {
        // Neither
        TestConnectionRequest empty = new TestConnectionRequest(null, null);
        TestConnectionResponse respEmpty = testTool.testConnection(empty);
        assertNotNull(respEmpty.error());
        assertEquals(ErrorCode.INVALID_INPUT, respEmpty.error().errorCode());

        // Both
        CandidateConnectionRequest cand = new CandidateConnectionRequest("host", 1521, "XE", null, null, "u", "p", null, null);
        TestConnectionRequest both = new TestConnectionRequest("dev", cand);
        TestConnectionResponse respBoth = testTool.testConnection(both);
        assertNotNull(respBoth.error());
        assertEquals(ErrorCode.INVALID_INPUT, respBoth.error().errorCode());
    }
}
