package com.vdev.mcp_oracle.adapter.out.llm;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.ProviderDefinition;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry loading and providing metadata definitions and capabilities for all supported LLM providers.
 */
@Component
public class ProviderDefinitionRegistry {

    private static final Logger log = LoggerFactory.getLogger(ProviderDefinitionRegistry.class);
    private static final String CONTRACT_RESOURCE_PATH = "contracts/provider-definitions.json";
    private static final String ROOT_RESOURCE_PATH = "provider-definitions.json";

    private final ObjectMapper objectMapper;
    private final Map<LlmProviderType, ProviderDefinition> definitions = new ConcurrentHashMap<>();
    private final List<ProviderDefinition> orderedDefinitions = new ArrayList<>();

    public ProviderDefinitionRegistry() {
        this.objectMapper = new ObjectMapper();
        loadDefinitions();
    }

    public ProviderDefinitionRegistry(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        loadDefinitions();
    }

    @PostConstruct
    public void init() {
        if (definitions.isEmpty()) {
            loadDefinitions();
        }
    }

    private synchronized void loadDefinitions() {
        definitions.clear();
        orderedDefinitions.clear();

        try (InputStream is = resolveInputStream()) {
            if (is == null) {
                log.warn("Could not find provider-definitions.json in classpath resources; initializing fallback defaults.");
                initFallbackDefinitions();
                return;
            }

            JsonNode rootNode = objectMapper.readTree(is);
            if (rootNode.isArray()) {
                for (JsonNode node : rootNode) {
                    String typeStr = node.path("providerType").asText();
                    LlmProviderType providerType = LlmProviderType.fromString(typeStr);
                    if (providerType == null) {
                        continue;
                    }

                    String displayName = node.path("displayName").asText(providerType.getDisplayName());
                    boolean requiresApiKey = node.path("requiresApiKey").asBoolean(true);
                    boolean requiresBaseUrl = node.path("requiresBaseUrl").asBoolean(false);
                    boolean requiresModel = node.path("requiresModel").asBoolean(true);
                    String defaultBaseUrl = node.path("defaultBaseUrl").isNull() ? null : node.path("defaultBaseUrl").asText(null);
                    String helperText = node.path("helperText").asText(null);

                    List<String> suggestedModels = new ArrayList<>();
                    JsonNode modelsNode = node.path("suggestedModels");
                    if (modelsNode.isArray()) {
                        for (JsonNode m : modelsNode) {
                            suggestedModels.add(m.asText());
                        }
                    }

                    ProviderDefinition def = new ProviderDefinition(
                            providerType,
                            displayName,
                            requiresApiKey,
                            requiresBaseUrl,
                            requiresModel,
                            defaultBaseUrl,
                            suggestedModels,
                            helperText
                    );

                    definitions.put(providerType, def);
                    orderedDefinitions.add(def);
                }
            }
            log.info("Loaded {} LLM provider definitions from resource.", definitions.size());
        } catch (Exception e) {
            log.warn("Failed to load provider-definitions.json: {}. Using fallback defaults.", e.getMessage());
            initFallbackDefinitions();
        }
    }

    private InputStream resolveInputStream() {
        try {
            ClassPathResource res = new ClassPathResource(CONTRACT_RESOURCE_PATH);
            if (res.exists()) {
                return res.getInputStream();
            }
            ClassPathResource rootRes = new ClassPathResource(ROOT_RESOURCE_PATH);
            if (rootRes.exists()) {
                return rootRes.getInputStream();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void initFallbackDefinitions() {
        addFallback(new ProviderDefinition(
                LlmProviderType.OPENAI,
                "OpenAI",
                true,
                false,
                true,
                "https://api.openai.com/v1",
                List.of("gpt-4o", "gpt-4o-mini", "gpt-4-turbo", "o1-mini"),
                "Requires an OpenAI API key. API requests are sent securely to OpenAI servers."
        ));
        addFallback(new ProviderDefinition(
                LlmProviderType.ANTHROPIC,
                "Anthropic",
                true,
                false,
                true,
                "https://api.anthropic.com",
                List.of("claude-3-5-sonnet-latest", "claude-3-5-haiku-latest", "claude-3-opus-latest"),
                "Requires an Anthropic API key. API requests are sent securely to Anthropic."
        ));
        addFallback(new ProviderDefinition(
                LlmProviderType.GEMINI,
                "Google Gemini",
                true,
                false,
                true,
                "https://generativelanguage.googleapis.com",
                List.of("gemini-1.5-pro", "gemini-1.5-flash", "gemini-2.0-flash"),
                "Requires a Google AI Studio API key."
        ));
        addFallback(new ProviderDefinition(
                LlmProviderType.OLLAMA,
                "Ollama (Local LLM)",
                false,
                true,
                true,
                "http://localhost:11434",
                List.of("llama3.2", "qwen2.5-coder", "mistral", "deepseek-r1"),
                "Local privacy-first model execution. Ensure Ollama is running on your machine."
        ));
        addFallback(new ProviderDefinition(
                LlmProviderType.OPENAI_COMPATIBLE,
                "OpenAI Compatible Gateway",
                false,
                true,
                true,
                "http://localhost:8000/v1",
                List.of("custom-model"),
                "For custom gateways, vLLM, LM Studio, or local proxy endpoints supporting the OpenAI API format."
        ));
    }

    private void addFallback(ProviderDefinition def) {
        definitions.put(def.providerType(), def);
        orderedDefinitions.add(def);
    }

    public List<ProviderDefinition> getAllDefinitions() {
        return Collections.unmodifiableList(orderedDefinitions);
    }

    public Optional<ProviderDefinition> getDefinition(LlmProviderType providerType) {
        if (providerType == null) {
            return Optional.empty();
        }
        if (providerType == LlmProviderType.GOOGLE_GEMINI) {
            providerType = LlmProviderType.GEMINI;
        }
        return Optional.ofNullable(definitions.get(providerType));
    }

    public Optional<ProviderDefinition> getDefinition(String providerTypeStr) {
        if (providerTypeStr == null || providerTypeStr.isBlank()) {
            return Optional.empty();
        }
        try {
            LlmProviderType type = LlmProviderType.fromString(providerTypeStr);
            return getDefinition(type);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public List<String> getSuggestedModels(LlmProviderType providerType) {
        return getDefinition(providerType)
                .map(ProviderDefinition::suggestedModels)
                .orElseGet(List::of);
    }
}
