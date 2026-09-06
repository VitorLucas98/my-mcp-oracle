package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.adapter.out.llm.ProviderDefinitionRegistry;
import com.vdev.mcp_oracle.application.port.in.setup.SaveLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.TestLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.SetupState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class LlmSetupControllerTest {

    private MockMvc mockMvc;

    @Mock
    private SaveLlmProviderUseCase saveLlmProviderUseCase;

    @Mock
    private TestLlmProviderUseCase testLlmProviderUseCase;

    @Mock
    private SetupStateRepositoryPort setupStateRepository;

    private ProviderDefinitionRegistry providerDefinitionRegistry;

    @BeforeEach
    void setUp() {
        providerDefinitionRegistry = new ProviderDefinitionRegistry();
        LlmSetupController controller = new LlmSetupController(
                saveLlmProviderUseCase,
                testLlmProviderUseCase,
                setupStateRepository,
                providerDefinitionRegistry
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        lenient().when(setupStateRepository.getSetupState()).thenReturn(SetupState.DATABASE_CONFIGURED);
    }

    @Test
    @DisplayName("GET /setup/llm renders LLM setup form view")
    void shouldRenderLlmSetupForm() throws Exception {
        mockMvc.perform(get("/setup/llm"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/llm"))
                .andExpect(model().attributeExists("llmForm"))
                .andExpect(model().attributeExists("providerDefinitions"))
                .andExpect(model().attribute("setupState", SetupState.DATABASE_CONFIGURED))
                .andExpect(model().attribute("currentStep", 2));
    }

    @Test
    @DisplayName("GET /setup/llm populates form with existing profile when available")
    void shouldPopulateFormWithExistingProfile() throws Exception {
        LlmProviderProfile existing = new LlmProviderProfile(
                "llm-default",
                "OpenAI",
                LlmProviderType.OPENAI,
                "gpt-4o",
                "https://api.openai.com/v1",
                null,
                null
        );
        when(setupStateRepository.getActiveLlmProfile()).thenReturn(Optional.of(existing));

        mockMvc.perform(get("/setup/llm"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/llm"))
                .andExpect(model().attributeExists("llmForm"));
    }

    @Test
    @DisplayName("POST /setup/llm/test invokes testLlmProvider and displays outcome")
    void shouldExecuteTestLlmProvider() throws Exception {
        LlmTestOutcome outcome = LlmTestOutcome.of(true, "Successfully connected to gpt-4o", 30L);
        when(testLlmProviderUseCase.testLlmProvider(any(), any())).thenReturn(outcome);

        mockMvc.perform(post("/setup/llm/test")
                        .param("providerType", "OPENAI")
                        .param("modelName", "gpt-4o")
                        .param("apiKey", "sk-test12345"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/llm"))
                .andExpect(model().attributeExists("testOutcome"))
                .andExpect(model().attribute("currentStep", 2));

        verify(testLlmProviderUseCase, times(1)).testLlmProvider(any(), any());
    }

    @Test
    @DisplayName("POST /setup/llm/save persists valid configuration and redirects to /setup/complete")
    void shouldSaveValidLlmConfiguration() throws Exception {
        mockMvc.perform(post("/setup/llm/save")
                        .param("providerType", "OPENAI")
                        .param("modelName", "gpt-4o")
                        .param("apiKey", "sk-valid-key"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/complete"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(saveLlmProviderUseCase, times(1)).saveLlmProvider(any(), any());
    }

    @Test
    @DisplayName("POST /setup/llm/save with missing required API key returns form with errors for OpenAI")
    void shouldFailValidationWhenApiKeyMissingForOpenAi() throws Exception {
        mockMvc.perform(post("/setup/llm/save")
                        .param("providerType", "OPENAI")
                        .param("modelName", "gpt-4o")
                        .param("apiKey", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/llm"))
                .andExpect(model().hasErrors());

        verify(saveLlmProviderUseCase, never()).saveLlmProvider(any(), any());
    }

    @Test
    @DisplayName("POST /setup/llm/save allows empty API key for Ollama")
    void shouldAllowEmptyApiKeyForOllama() throws Exception {
        mockMvc.perform(post("/setup/llm/save")
                        .param("providerType", "OLLAMA")
                        .param("modelName", "llama3.2")
                        .param("baseUrl", "http://localhost:11434"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/complete"));

        verify(saveLlmProviderUseCase, times(1)).saveLlmProvider(any(), any());
    }

    @Test
    @DisplayName("POST /setup/llm/save with invalid baseUrl for Ollama returns form with errors")
    void shouldFailValidationWhenBaseUrlInvalidForOllama() throws Exception {
        mockMvc.perform(post("/setup/llm/save")
                        .param("providerType", "OLLAMA")
                        .param("modelName", "llama3.2")
                        .param("baseUrl", "ftp://invalid-url"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/llm"))
                .andExpect(model().hasErrors());

        verify(saveLlmProviderUseCase, never()).saveLlmProvider(any(), any());
    }
}
