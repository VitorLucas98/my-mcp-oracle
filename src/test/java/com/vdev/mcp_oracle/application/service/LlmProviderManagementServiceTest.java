package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.out.LlmConnectivityPort;
import com.vdev.mcp_oracle.application.port.out.LlmProviderManagementPort;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.LlmConfigurationException;
import com.vdev.mcp_oracle.domain.exception.LlmProviderNotFoundException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LlmProviderManagementServiceTest {

    @Mock
    private LlmProviderManagementPort llmProviderManagementPort;

    @Mock
    private LlmConnectivityPort llmConnectivityPort;

    private LlmProviderManagementService service;

    @BeforeEach
    void setUp() {
        service = new LlmProviderManagementService(llmProviderManagementPort, llmConnectivityPort);
    }

    private LlmProviderProfile openAiProfile(String id) {
        return new LlmProviderProfile(id, "OpenAI " + id, LlmProviderType.OPENAI, "gpt-4.1", null, 0.2, 2048);
    }

    private LlmProviderProfile ollamaProfile(String id) {
        return new LlmProviderProfile(id, "Ollama " + id, LlmProviderType.OLLAMA, "llama3.1", "http://localhost:11434", null, null);
    }

    @Test
    void registerOpenAiWithApiKeySuccess() {
        LlmProviderProfile profile = openAiProfile("openai-main");
        Secret apiKey = Secret.of("sk-test");
        when(llmProviderManagementPort.register(profile, apiKey)).thenReturn(profile);

        LlmProviderProfile result = service.registerLlmProvider(profile, apiKey);

        assertEquals("openai-main", result.id());
        verify(llmProviderManagementPort).register(profile, apiKey);
    }

    @Test
    void registerOllamaWithoutApiKeySuccess() {
        LlmProviderProfile profile = ollamaProfile("local-ollama");
        when(llmProviderManagementPort.register(eq(profile), any())).thenReturn(profile);

        LlmProviderProfile result = service.registerLlmProvider(profile, null);

        assertEquals("local-ollama", result.id());
        verify(llmProviderManagementPort).register(profile, null);
    }

    @Test
    void registerOpenAiWithoutApiKeyThrowsConfigurationException() {
        LlmProviderProfile profile = openAiProfile("openai-main");
        assertThrows(LlmConfigurationException.class, () ->
                service.registerLlmProvider(profile, null));
        assertThrows(LlmConfigurationException.class, () ->
                service.registerLlmProvider(profile, Secret.of("")));
    }

    @Test
    void registerOllamaWithoutBaseUrlThrowsConfigurationException() {
        LlmProviderProfile profile = new LlmProviderProfile("local-ollama", "Local Ollama", LlmProviderType.OLLAMA, "llama3.1", null, null, null);
        assertThrows(LlmConfigurationException.class, () ->
                service.registerLlmProvider(profile, null));
    }

    @Test
    void registerOpenAiCompatibleWithoutBaseUrlThrowsConfigurationException() {
        LlmProviderProfile profile = new LlmProviderProfile("gateway", "Gateway", LlmProviderType.OPENAI_COMPATIBLE, "llama3.1-70b", null, null, null);
        assertThrows(LlmConfigurationException.class, () ->
                service.registerLlmProvider(profile, Secret.of("key")));
    }

    @Test
    void registerMissingRequiredFieldsThrowsInvalidToolInputException() {
        assertThrows(InvalidToolInputException.class, () -> service.registerLlmProvider(null, Secret.of("key")));

        LlmProviderProfile blankId = new LlmProviderProfile("", "Name", LlmProviderType.OPENAI, "model", null, null, null);
        assertThrows(InvalidToolInputException.class, () -> service.registerLlmProvider(blankId, Secret.of("key")));

        LlmProviderProfile blankName = new LlmProviderProfile("id", "", LlmProviderType.OPENAI, "model", null, null, null);
        assertThrows(InvalidToolInputException.class, () -> service.registerLlmProvider(blankName, Secret.of("key")));

        LlmProviderProfile blankModel = new LlmProviderProfile("id", "Name", LlmProviderType.OPENAI, "", null, null, null);
        assertThrows(InvalidToolInputException.class, () -> service.registerLlmProvider(blankModel, Secret.of("key")));

        LlmProviderProfile nullType = new LlmProviderProfile("id", "Name", null, "model", null, null, null);
        assertThrows(InvalidToolInputException.class, () -> service.registerLlmProvider(nullType, Secret.of("key")));
    }

    @Test
    void registerUpsertsWithoutExistenceCheck() {
        LlmProviderProfile profile = openAiProfile("openai-main");
        Secret apiKey = Secret.of("sk-test");
        when(llmProviderManagementPort.register(profile, apiKey)).thenReturn(profile);

        service.registerLlmProvider(profile, apiKey);

        verify(llmProviderManagementPort, never()).exists(anyString());
    }

    @Test
    void listLlmProvidersDelegatesToPort() {
        List<LlmProviderProfile> expected = List.of(openAiProfile("a"), ollamaProfile("b"));
        when(llmProviderManagementPort.list()).thenReturn(expected);

        List<LlmProviderProfile> result = service.listLlmProviders();

        assertEquals(2, result.size());
        verify(llmProviderManagementPort).list();
    }

    @Test
    void removeExistingProviderSuccess() {
        when(llmProviderManagementPort.exists("openai-main")).thenReturn(true);

        service.removeLlmProvider("openai-main");

        verify(llmProviderManagementPort).remove("openai-main");
    }

    @Test
    void removeNonExistentProviderThrowsException() {
        when(llmProviderManagementPort.exists("missing")).thenReturn(false);

        assertThrows(LlmProviderNotFoundException.class, () ->
                service.removeLlmProvider("missing"));
    }

    @Test
    void testRegisteredProviderSuccess() {
        LlmProviderProfile profile = openAiProfile("openai-main");
        Secret apiKey = Secret.of("sk-test");
        when(llmProviderManagementPort.getProfile("openai-main")).thenReturn(Optional.of(profile));
        when(llmProviderManagementPort.getApiKey("openai-main")).thenReturn(Optional.of(apiKey));
        when(llmConnectivityPort.test(profile, apiKey)).thenReturn(new LlmTestOutcome(true, "gpt-4.1", null));

        LlmTestOutcome outcome = service.testRegisteredLlmProvider("openai-main");

        assertTrue(outcome.success());
        assertEquals("gpt-4.1", outcome.modelId());
        verify(llmConnectivityPort).test(profile, apiKey);
    }

    @Test
    void testRegisteredProviderNotFoundThrowsException() {
        when(llmProviderManagementPort.getProfile("missing")).thenReturn(Optional.empty());

        assertThrows(LlmProviderNotFoundException.class, () ->
                service.testRegisteredLlmProvider("missing"));
    }

    @Test
    void testCandidateProviderSuccess() {
        LlmProviderProfile candidate = ollamaProfile("candidate");
        when(llmConnectivityPort.test(candidate, null)).thenReturn(new LlmTestOutcome(true, "llama3.1", null));

        LlmTestOutcome outcome = service.testCandidateLlmProvider(candidate, null);

        assertTrue(outcome.success());
        verify(llmConnectivityPort).test(candidate, null);
    }

    @Test
    void testCandidateProviderMissingApiKeyThrowsConfigurationException() {
        LlmProviderProfile candidate = openAiProfile("candidate");
        assertThrows(LlmConfigurationException.class, () ->
                service.testCandidateLlmProvider(candidate, null));
    }
}
