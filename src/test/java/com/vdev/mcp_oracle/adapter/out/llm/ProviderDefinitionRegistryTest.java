package com.vdev.mcp_oracle.adapter.out.llm;

import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.ProviderDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderDefinitionRegistryTest {

    private ProviderDefinitionRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new ProviderDefinitionRegistry();
    }

    @Test
    @DisplayName("Loads all 5 provider definitions from contracts/provider-definitions.json")
    void shouldLoadAllProviderDefinitions() {
        List<ProviderDefinition> all = registry.getAllDefinitions();

        assertThat(all).isNotEmpty();
        assertThat(all).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("Retrieves OpenAI provider definition with correct properties")
    void shouldRetrieveOpenAiDefinition() {
        Optional<ProviderDefinition> openAiOpt = registry.getDefinition(LlmProviderType.OPENAI);

        assertThat(openAiOpt).isPresent();
        ProviderDefinition openAi = openAiOpt.get();
        assertThat(openAi.displayName()).isEqualTo("OpenAI");
        assertThat(openAi.requiresApiKey()).isTrue();
        assertThat(openAi.requiresBaseUrl()).isFalse();
        assertThat(openAi.requiresModel()).isTrue();
        assertThat(openAi.defaultBaseUrl()).isEqualTo("https://api.openai.com/v1");
        assertThat(openAi.suggestedModels()).contains("gpt-4o", "gpt-4o-mini");
    }

    @Test
    @DisplayName("Retrieves Ollama provider definition with correct properties")
    void shouldRetrieveOllamaDefinition() {
        Optional<ProviderDefinition> ollamaOpt = registry.getDefinition(LlmProviderType.OLLAMA);

        assertThat(ollamaOpt).isPresent();
        ProviderDefinition ollama = ollamaOpt.get();
        assertThat(ollama.displayName()).isEqualTo("Ollama (Local LLM)");
        assertThat(ollama.requiresApiKey()).isFalse();
        assertThat(ollama.requiresBaseUrl()).isTrue();
        assertThat(ollama.defaultBaseUrl()).isEqualTo("http://localhost:11434");
        assertThat(ollama.suggestedModels()).contains("llama3.2");
    }

    @Test
    @DisplayName("Retrieves Gemini provider definition")
    void shouldRetrieveGeminiDefinition() {
        Optional<ProviderDefinition> geminiOpt = registry.getDefinition(LlmProviderType.GEMINI);

        assertThat(geminiOpt).isPresent();
        ProviderDefinition gemini = geminiOpt.get();
        assertThat(gemini.displayName()).isEqualTo("Google Gemini");
        assertThat(gemini.requiresApiKey()).isTrue();
        assertThat(gemini.suggestedModels()).contains("gemini-1.5-flash");
    }

    @Test
    @DisplayName("Returns empty when provider type is null")
    void shouldReturnEmptyForNull() {
        assertThat(registry.getDefinition((LlmProviderType) null)).isEmpty();
    }
}
