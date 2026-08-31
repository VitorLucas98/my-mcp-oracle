# MCP Tool Contract: `remove_llm_provider`

Satisfies FR-011. Backing use case: `RemoveLlmProviderUseCase`.

## Input — `RemoveLlmProviderRequest`

```json
{ "id": "openai-main" }
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Yes | Profile to remove. |

## Behavior

Removes the profile and discards its stored `apiKey`, if any. Since no
Oracle-style pool/connection resource is held by an LLM provider profile
between calls (research.md §8: clients are constructed programmatically
per-call, not cached long-lived connections), removal has no pool-leak
concern equivalent to `remove_connection`.

## Success output

```json
{ "id": "openai-main", "removed": true }
```

## Error output

See [errors.md](./errors.md).
- `LLM_PROVIDER_NOT_FOUND` — `id` does not refer to a registered profile.
