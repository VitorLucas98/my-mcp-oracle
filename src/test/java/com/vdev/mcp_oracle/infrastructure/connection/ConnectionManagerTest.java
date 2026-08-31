package com.vdev.mcp_oracle.infrastructure.connection;

import com.vdev.mcp_oracle.adapter.out.oracle.connection.OracleConnectionFactory;
import com.vdev.mcp_oracle.domain.exception.ConnectionAlreadyExistsException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.model.*;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConnectionManagerTest {

    @Mock
    private OracleConnectionFactory connectionFactory;

    @Mock
    private HikariDataSource mockHikariDataSource;

    private ConnectionManager connectionManager;

    @BeforeEach
    void setUp() {
        connectionManager = new ConnectionManager(connectionFactory);
    }

    private ConnectionProfile createSampleProfile(String id) {
        return new ConnectionProfile(
                id,
                "Test Profile " + id,
                "localhost",
                1521,
                "orcl",
                null,
                null,
                "mcp_user",
                "TEST_SCHEMA",
                Map.of()
        );
    }

    @Test
    void registerNewProfileSuccessfully() {
        ConnectionProfile profile = createSampleProfile("dev-db");
        Secret secret = Secret.of("pwd123");

        ConnectionSummary summary = connectionManager.register(profile, secret);

        assertNotNull(summary);
        assertEquals("dev-db", summary.profile().id());
        assertEquals(ConnectionRuntimeStatus.UNTESTED, summary.status());
        assertFalse(summary.active());
        assertTrue(connectionManager.exists("dev-db"));
        verifyNoInteractions(connectionFactory);
    }

    @Test
    void registerDuplicateProfileThrowsException() {
        ConnectionProfile profile = createSampleProfile("dev-db");
        connectionManager.register(profile, Secret.of("pwd123"));

        assertThrows(ConnectionAlreadyExistsException.class, () ->
                connectionManager.register(profile, Secret.of("other-pwd")));
    }

    @Test
    void updateExistingProfileEvictsPool() {
        ConnectionProfile profile = createSampleProfile("dev-db");
        connectionManager.register(profile, Secret.of("pwd123"));

        when(connectionFactory.createDataSource(eq(profile), any())).thenReturn(mockHikariDataSource);
        DataSource ds = connectionManager.resolve("dev-db");
        assertNotNull(ds);

        ConnectionProfile updatedProfile = new ConnectionProfile(
                "dev-db",
                "Updated Dev DB",
                "remotehost",
                1521,
                "orcl_new",
                null,
                null,
                "mcp_user2",
                "SCHEMA2",
                Map.of()
        );

        ConnectionSummary updated = connectionManager.update(updatedProfile, Secret.of("new-pwd"));

        assertEquals("Updated Dev DB", updated.profile().name());
        assertEquals("remotehost", updated.profile().host());
        assertEquals(ConnectionRuntimeStatus.UNTESTED, updated.status());
        verify(mockHikariDataSource).close();
    }

    @Test
    void updateNonExistentProfileThrowsException() {
        ConnectionProfile profile = createSampleProfile("unknown-db");
        assertThrows(ConnectionNotFoundException.class, () ->
                connectionManager.update(profile, Secret.of("pwd")));
    }

    @Test
    void removeProfileClosesPoolAndResetsActive() {
        ConnectionProfile profile = createSampleProfile("dev-db");
        connectionManager.register(profile, Secret.of("pwd123"));
        connectionManager.activate("dev-db");
        assertEquals("dev-db", connectionManager.getActiveConnectionId().orElseThrow());

        when(connectionFactory.createDataSource(eq(profile), any())).thenReturn(mockHikariDataSource);
        connectionManager.resolve("dev-db");

        connectionManager.remove("dev-db");

        assertFalse(connectionManager.exists("dev-db"));
        assertTrue(connectionManager.getActiveConnectionId().isEmpty());
        verify(mockHikariDataSource).close();
    }

    @Test
    void removeNonExistentProfileThrowsException() {
        assertThrows(ConnectionNotFoundException.class, () ->
                connectionManager.remove("non-existent"));
    }

    @Test
    void listReturnsProfilesInOrder() {
        connectionManager.register(createSampleProfile("zebra-db"), Secret.of("pwd"));
        connectionManager.register(createSampleProfile("alpha-db"), Secret.of("pwd"));
        connectionManager.register(createSampleProfile("beta-db"), Secret.of("pwd"));

        List<ConnectionSummary> list = connectionManager.list();

        assertEquals(3, list.size());
        assertEquals("alpha-db", list.get(0).profile().id());
        assertEquals("beta-db", list.get(1).profile().id());
        assertEquals("zebra-db", list.get(2).profile().id());
    }

    @Test
    void activateConnectionAndGetActiveId() {
        ConnectionProfile profile = createSampleProfile("dev-db");
        connectionManager.register(profile, Secret.of("pwd"));

        connectionManager.activate("dev-db");

        assertEquals("dev-db", connectionManager.getActiveConnectionId().orElseThrow());
        Optional<ConnectionSummary> summary = connectionManager.get("dev-db");
        assertTrue(summary.isPresent());
        assertTrue(summary.get().active());
    }

    @Test
    void activateNonExistentProfileThrowsException() {
        assertThrows(ConnectionNotFoundException.class, () ->
                connectionManager.activate("missing-db"));
    }

    @Test
    void testConnectionUpdatesStatus() {
        ConnectionProfile profile = createSampleProfile("dev-db");
        connectionManager.register(profile, Secret.of("pwd"));

        when(connectionFactory.testConnection(eq(profile), any()))
                .thenReturn(new ConnectionTestOutcome(true, "Oracle Database 23ai", null));

        ConnectionTestOutcome outcome = connectionManager.test(profile, null);

        assertTrue(outcome.success());
        assertEquals("Oracle Database 23ai", outcome.databaseType());
        assertEquals(ConnectionRuntimeStatus.AVAILABLE, connectionManager.get("dev-db").orElseThrow().status());

        when(connectionFactory.testConnection(eq(profile), any()))
                .thenReturn(new ConnectionTestOutcome(false, null, "INVALID_CREDENTIALS"));

        ConnectionTestOutcome failedOutcome = connectionManager.test(profile, null);
        assertFalse(failedOutcome.success());
        assertEquals(ConnectionRuntimeStatus.UNAVAILABLE, connectionManager.get("dev-db").orElseThrow().status());
    }

    @Test
    void resolveLazyCreationAndRejectionOnUnavailable() {
        ConnectionProfile profile = createSampleProfile("dev-db");
        connectionManager.register(profile, Secret.of("pwd"));

        when(connectionFactory.createDataSource(eq(profile), any())).thenReturn(mockHikariDataSource);

        DataSource ds1 = connectionManager.resolve("dev-db");
        DataSource ds2 = connectionManager.resolve("dev-db");

        assertSame(mockHikariDataSource, ds1);
        assertSame(mockHikariDataSource, ds2);
        verify(connectionFactory, times(1)).createDataSource(eq(profile), any());
        assertEquals(ConnectionRuntimeStatus.AVAILABLE, connectionManager.get("dev-db").orElseThrow().status());

        when(connectionFactory.testConnection(eq(profile), any()))
                .thenReturn(new ConnectionTestOutcome(false, null, "NETWORK_ERROR"));
        connectionManager.test(profile, null);

        assertThrows(ConnectionNotAvailableException.class, () ->
                connectionManager.resolve("dev-db"));
    }

    @Test
    void concurrentRegistrationsAreThreadSafe() throws InterruptedException {
        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    latch.await();
                    connectionManager.register(createSampleProfile("conn-" + index), Secret.of("pwd" + index));
                    successCount.incrementAndGet();
                } catch (Exception ignored) {
                }
            });
        }

        latch.countDown();
        executor.shutdown();
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

        assertEquals(threads, successCount.get());
        assertEquals(threads, connectionManager.list().size());
    }
}
