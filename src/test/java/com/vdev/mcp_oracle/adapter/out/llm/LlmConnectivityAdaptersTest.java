package com.vdev.mcp_oracle.adapter.out.llm;

import com.sun.net.httpserver.HttpServer;
import com.vdev.mcp_oracle.adapter.out.llm.ollama.OllamaConnectivityAdapter;
import com.vdev.mcp_oracle.adapter.out.llm.openai.OpenAiConnectivityAdapter;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link OpenAiConnectivityAdapter} and {@link OllamaConnectivityAdapter}
 * model identification and error mapping against stubbed HTTP endpoints.
 * <p>
 * Uses the JDK's built-in {@link HttpServer} rather than an external mocking
 * library (research.md §Testing lists WireMock as one option "or Spring AI's
 * own test doubles") to stub the minimal OpenAI/Ollama REST surface without
 * adding a new test dependency.
 */
class LlmConnectivityAdaptersTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private int reservedFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private void respondJson(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    // -------------------------------------------------------------------
    // OpenAI-compatible (OpenAiConnectivityAdapter)
    // -------------------------------------------------------------------

    @Test
    void openAiCompatibleReachableAndModelResolvesReturnsSuccess() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/models/llama3.1-70b", exchange ->
                respondJson(exchange, 200, "{\"id\":\"llama3.1-70b\",\"object\":\"model\",\"created\":1,\"owned_by\":\"test\"}"));
        server.start();

        LlmProviderProfile profile = new LlmProviderProfile(
                "gateway", "Gateway", LlmProviderType.OPENAI_COMPATIBLE, "llama3.1-70b",
                "http://127.0.0.1:" + server.getAddress().getPort(), null, null);

        LlmTestOutcome outcome = new OpenAiConnectivityAdapter().test(profile, Secret.of("test-key"));

        assertTrue(outcome.success());
        assertEquals("llama3.1-70b", outcome.modelId());
        assertNull(outcome.errorType());
    }

    @Test
    void openAiCompatibleRejectedCredentialsReturnsConnectionFailed() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/models/gpt-4.1", exchange ->
                respondJson(exchange, 401, "{\"error\":{\"message\":\"invalid api key\"}}"));
        server.start();

        LlmProviderProfile profile = new LlmProviderProfile(
                "gateway", "Gateway", LlmProviderType.OPENAI_COMPATIBLE, "gpt-4.1",
                "http://127.0.0.1:" + server.getAddress().getPort(), null, null);

        LlmTestOutcome outcome = new OpenAiConnectivityAdapter().test(profile, Secret.of("bad-key"));

        assertFalse(outcome.success());
        assertNull(outcome.modelId());
        assertEquals("LLM_CONNECTION_FAILED", outcome.errorType());
    }

    @Test
    void openAiCompatibleUnreachableEndpointReturnsConnectionFailed() throws IOException {
        LlmProviderProfile profile = new LlmProviderProfile(
                "gateway", "Gateway", LlmProviderType.OPENAI_COMPATIBLE, "gpt-4.1",
                "http://127.0.0.1:" + reservedFreePort(), null, null);

        LlmTestOutcome outcome = new OpenAiConnectivityAdapter().test(profile, Secret.of("test-key"));

        assertFalse(outcome.success());
        assertEquals("LLM_CONNECTION_FAILED", outcome.errorType());
    }

    // -------------------------------------------------------------------
    // Ollama (OllamaConnectivityAdapter)
    // -------------------------------------------------------------------

    @Test
    void ollamaReachableAndModelPresentReturnsSuccessWithoutApiKey() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/tags", exchange -> respondJson(exchange, 200,
                "{\"models\":[{\"name\":\"llama3.1:latest\",\"model\":\"llama3.1:latest\",\"modified_at\":\"2024-01-01T00:00:00Z\",\"size\":100,\"digest\":\"sha256:abc\"}]}"));
        server.start();

        LlmProviderProfile profile = new LlmProviderProfile(
                "local-ollama", "Local Ollama", LlmProviderType.OLLAMA, "llama3.1",
                "http://127.0.0.1:" + server.getAddress().getPort(), null, null);

        LlmTestOutcome outcome = new OllamaConnectivityAdapter().test(profile, null);

        assertTrue(outcome.success());
        assertEquals("llama3.1", outcome.modelId());
        assertNull(outcome.errorType());
    }

    @Test
    void ollamaReachableButModelMissingReturnsConnectionFailed() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/tags", exchange -> respondJson(exchange, 200, "{\"models\":[]}"));
        server.start();

        LlmProviderProfile profile = new LlmProviderProfile(
                "local-ollama", "Local Ollama", LlmProviderType.OLLAMA, "llama3.1",
                "http://127.0.0.1:" + server.getAddress().getPort(), null, null);

        LlmTestOutcome outcome = new OllamaConnectivityAdapter().test(profile, null);

        assertFalse(outcome.success());
        assertNull(outcome.modelId());
        assertEquals("LLM_CONNECTION_FAILED", outcome.errorType());
    }

    @Test
    void ollamaUnreachableEndpointReturnsConnectionFailed() throws IOException {
        LlmProviderProfile profile = new LlmProviderProfile(
                "local-ollama", "Local Ollama", LlmProviderType.OLLAMA, "llama3.1",
                "http://127.0.0.1:" + reservedFreePort(), null, null);

        LlmTestOutcome outcome = new OllamaConnectivityAdapter().test(profile, null);

        assertFalse(outcome.success());
        assertEquals("LLM_CONNECTION_FAILED", outcome.errorType());
    }
}
