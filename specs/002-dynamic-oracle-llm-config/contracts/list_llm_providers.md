# MCP Tool Contract: `list_llm_providers`

Satisfies FR-011, FR-008. Backing use case: `ListLlmProvidersUseCase`.
Takes no input.

## Input

None.

## Success output — `ListLlmProvidersResponse`

```json
{
  "providers": [
    {
      "id": "openai-main",
      "name": "OpenAI (production)",
      "providerType": "OPENAI",
      "model": "gpt-4.1",
      "baseUrl": null,
      "temperature": 0.2,
      "maxTokens": 2048
    },
    {
      "id": "local-ollama",
      "name": "Local Ollama",
      "providerType": "OLLAMA",
      "model": "llama3.1",
      "baseUrl": "http://localhost:11434",
      "temperature": null,
      "maxTokens": null
    }
  ]
}
```

| Field | Type | Notes |
|---|---|---|
| `providers` | array of `LlmProviderProfileResponse` | See `data-model.md` §8 `LlmProviderProfile`. Ordered by registration order. Empty array (never `null`) when no LLM provider is registered — a valid, expected state (LLM is entirely optional, ADR005). |

Never contains `apiKey` (FR-008).

## Error output

None — this tool cannot fail beyond the generic transport-level MCP error
path.
