package com.vdev.mcp_oracle.domain.model;

/**
 * The kind of LLM provider an {@link LlmProviderProfile} configures.
 * <p>
 * All five values are fully supported for configuration; only {@code OPENAI},
 * {@code OPENAI_COMPATIBLE}, and {@code OLLAMA} have a live connectivity
 * probe implementation in this iteration.
 */
public enum LlmProviderType {
    OPENAI("OpenAI"),
    ANTHROPIC("Anthropic"),
    GEMINI("Google Gemini"),
    GOOGLE_GEMINI("Google Gemini"),
    OLLAMA("Ollama"),
    OPENAI_COMPATIBLE("OpenAI Compatible");

    private final String displayName;

    LlmProviderType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static LlmProviderType fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if ("GOOGLE_GEMINI".equals(normalized) || "GEMINI".equals(normalized)) {
            return GEMINI;
        }
        for (LlmProviderType type : values()) {
            if (type.name().equalsIgnoreCase(normalized)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown LLM provider type: " + value);
    }
}
