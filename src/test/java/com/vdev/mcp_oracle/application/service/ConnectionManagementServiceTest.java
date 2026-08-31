package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionAlreadyExistsException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.exception.InvalidConnectionConfigurationException;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConnectionManagementServiceTest {

    @Mock
    private ConnectionManagementPort connectionManagementPort;

    private ConnectionManagementService service;

    @BeforeEach
    void setUp() {
        service = new ConnectionManagementService(connectionManagementPort);
    }

    private ConnectionProfile validHostProfile(String id) {
        return new ConnectionProfile(
                id,
                "Profile " + id,
                "oracle.internal",
                1521,
                "HMLDB",
                null,
                null,
                "mcp_reader",
                "APP",
                Map.of()
        );
    }

    private ConnectionProfile validUrlProfile(String id) {
        return new ConnectionProfile(
                id,
                "Profile " + id,
                null,
                null,
                null,
                null,
                "jdbc:oracle:thin:@//localhost:1521/XEPDB1",
                "mcp_reader",
                "APP",
                Map.of()
        );
    }

    @Test
    void registerValidProfileSuccess() {
        ConnectionProfile profile = validHostProfile("dev-db");
        Secret secret = Secret.of("pwd123");
        ConnectionSummary expected = new ConnectionSummary(profile, ConnectionRuntimeStatus.UNTESTED, false);

        when(connectionManagementPort.exists("dev-db")).thenReturn(false);
        when(connectionManagementPort.register(eq(profile), eq(secret))).thenReturn(expected);

        ConnectionSummary result = service.registerConnection(profile, secret);

        assertNotNull(result);
        assertEquals("dev-db", result.profile().id());
        verify(connectionManagementPort).register(profile, secret);
    }

    @Test
    void registerDuplicateIdThrowsException() {
        ConnectionProfile profile = validHostProfile("dev-db");
        when(connectionManagementPort.exists("dev-db")).thenReturn(true);

        assertThrows(ConnectionAlreadyExistsException.class, () ->
                service.registerConnection(profile, Secret.of("pwd123")));
    }

    @Test
    void registerInvalidIdentifierThrowsException() {
        ConnectionProfile blankIdProfile = new ConnectionProfile("", "Name", "host", 1521, "srv", null, null, "user", null, null);
        assertThrows(InvalidToolInputException.class, () ->
                service.registerConnection(blankIdProfile, Secret.of("pwd")));

        ConnectionProfile invalidCharProfile = new ConnectionProfile("id with spaces!", "Name", "host", 1521, "srv", null, null, "user", null, null);
        assertThrows(InvalidToolInputException.class, () ->
                service.registerConnection(invalidCharProfile, Secret.of("pwd")));
    }

    @Test
    void registerMissingNameOrUsernameOrPasswordThrowsException() {
        ConnectionProfile noName = new ConnectionProfile("id", "", "host", 1521, "srv", null, null, "user", null, null);
        assertThrows(InvalidToolInputException.class, () ->
                service.registerConnection(noName, Secret.of("pwd")));

        ConnectionProfile noUser = new ConnectionProfile("id", "Name", "host", 1521, "srv", null, null, "", null, null);
        assertThrows(InvalidToolInputException.class, () ->
                service.registerConnection(noUser, Secret.of("pwd")));

        ConnectionProfile valid = validHostProfile("id");
        assertThrows(InvalidToolInputException.class, () ->
                service.registerConnection(valid, null));
        assertThrows(InvalidToolInputException.class, () ->
                service.registerConnection(valid, Secret.of("")));
    }

    @Test
    void registerInvalidAddressingThrowsException() {
        // Neither host nor connectionUrl
        ConnectionProfile noAddressing = new ConnectionProfile("id", "Name", null, null, null, null, null, "user", null, null);
        assertThrows(InvalidConnectionConfigurationException.class, () ->
                service.registerConnection(noAddressing, Secret.of("pwd")));

        // Invalid port
        ConnectionProfile invalidPort = new ConnectionProfile("id", "Name", "host", 99999, "srv", null, null, "user", null, null);
        assertThrows(InvalidConnectionConfigurationException.class, () ->
                service.registerConnection(invalidPort, Secret.of("pwd")));

        // Neither serviceName nor sid
        ConnectionProfile noServiceNoSid = new ConnectionProfile("id", "Name", "host", 1521, null, null, null, "user", null, null);
        assertThrows(InvalidConnectionConfigurationException.class, () ->
                service.registerConnection(noServiceNoSid, Secret.of("pwd")));

        // Both serviceName and sid
        ConnectionProfile bothServiceAndSid = new ConnectionProfile("id", "Name", "host", 1521, "srv", "sid", null, "user", null, null);
        assertThrows(InvalidConnectionConfigurationException.class, () ->
                service.registerConnection(bothServiceAndSid, Secret.of("pwd")));
    }

    @Test
    void registerValidConnectionUrlSuccess() {
        ConnectionProfile profile = validUrlProfile("url-db");
        Secret secret = Secret.of("pwd");
        ConnectionSummary expected = new ConnectionSummary(profile, ConnectionRuntimeStatus.UNTESTED, false);

        when(connectionManagementPort.exists("url-db")).thenReturn(false);
        when(connectionManagementPort.register(eq(profile), eq(secret))).thenReturn(expected);

        ConnectionSummary result = service.registerConnection(profile, secret);
        assertNotNull(result);
        assertEquals("url-db", result.profile().id());
    }

    @Test
    void updateExistingProfileSuccess() {
        ConnectionProfile profile = validHostProfile("dev-db");
        Secret secret = Secret.of("new-pwd");
        ConnectionSummary expected = new ConnectionSummary(profile, ConnectionRuntimeStatus.UNTESTED, true);

        when(connectionManagementPort.exists("dev-db")).thenReturn(true);
        when(connectionManagementPort.update(eq(profile), eq(secret))).thenReturn(expected);

        ConnectionSummary result = service.updateConnection(profile, secret);

        assertNotNull(result);
        verify(connectionManagementPort).update(profile, secret);
    }

    @Test
    void updateNonExistentProfileThrowsException() {
        ConnectionProfile profile = validHostProfile("missing-db");
        when(connectionManagementPort.exists("missing-db")).thenReturn(false);

        assertThrows(ConnectionNotFoundException.class, () ->
                service.updateConnection(profile, Secret.of("pwd")));
    }

    @Test
    void removeExistingProfileSuccess() {
        when(connectionManagementPort.exists("dev-db")).thenReturn(true);

        service.removeConnection("dev-db");

        verify(connectionManagementPort).remove("dev-db");
    }

    @Test
    void removeNonExistentProfileThrowsException() {
        when(connectionManagementPort.exists("missing-db")).thenReturn(false);

        assertThrows(ConnectionNotFoundException.class, () ->
                service.removeConnection("missing-db"));
    }

    @Test
    void listConnectionsDelegatesToPort() {
        List<ConnectionSummary> expected = List.of(
                new ConnectionSummary(validHostProfile("db-1"), ConnectionRuntimeStatus.AVAILABLE, true),
                new ConnectionSummary(validHostProfile("db-2"), ConnectionRuntimeStatus.UNTESTED, false)
        );
        when(connectionManagementPort.list()).thenReturn(expected);

        List<ConnectionSummary> result = service.listConnections();

        assertEquals(2, result.size());
        verify(connectionManagementPort).list();
    }

    @Test
    void testRegisteredConnectionSuccess() {
        ConnectionProfile profile = validHostProfile("dev-db");
        when(connectionManagementPort.getProfile("dev-db")).thenReturn(Optional.of(profile));
        when(connectionManagementPort.test(profile, null))
                .thenReturn(new ConnectionTestOutcome(true, "Oracle Database 23ai", null));

        ConnectionTestOutcome outcome = service.testRegisteredConnection("dev-db");

        assertTrue(outcome.success());
        assertEquals("Oracle Database 23ai", outcome.databaseType());
        verify(connectionManagementPort).test(profile, null);
    }

    @Test
    void testRegisteredConnectionNotFoundThrowsException() {
        when(connectionManagementPort.getProfile("missing-db")).thenReturn(Optional.empty());

        assertThrows(ConnectionNotFoundException.class, () ->
                service.testRegisteredConnection("missing-db"));
    }

    @Test
    void testCandidateConnectionSuccess() {
        ConnectionProfile candidate = validHostProfile("candidate-test");
        Secret secret = Secret.of("cand-pwd");
        when(connectionManagementPort.test(candidate, secret))
                .thenReturn(new ConnectionTestOutcome(true, "Oracle Database 23ai", null));

        ConnectionTestOutcome outcome = service.testCandidateConnection(candidate, secret);

        assertTrue(outcome.success());
        verify(connectionManagementPort).test(candidate, secret);
    }

    @Test
    void testCandidateConnectionMissingPasswordThrowsException() {
        ConnectionProfile candidate = validHostProfile("candidate-test");
        assertThrows(InvalidToolInputException.class, () ->
                service.testCandidateConnection(candidate, null));
    }
}
