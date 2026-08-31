# MCP Tool Contract: `register_llm_provider`

Satisfies FR-011, FR-012, FR-013. Backing use case:
`RegisterLlmProviderUseCase`. Also covers `update_llm_provider` semantics —
see Note below.

## Input — `RegisterLlmProviderRequest`

**Cloud provider example (API key required):**

```json
{
  "id": "openai-main",
  "name": "OpenAI (production)",
  "providerType": "OPENAI",
  "model": "gpt-4.1",
  "apiKey": "••••••••",
  "temperature": 0.2,
  "maxTokens": 2048
}
```

**Local provider example (no API key required):**

```json
{
  "id": "local-ollama",
  "name": "Local Ollama",
  "providerType": "OLLAMA",
  "model": "llama3.1",
  "baseUrl": "http://localhost:11434"
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Yes | Unique profile identifier. `^[a-zA-Z0-9_-]{1,64}$`. Rejected if already registered — resubmit with the same `id` to update fields (upsert semantics; see Note). |
| `name` | string | Yes | Human-readable display name. |
| `providerType` | string enum (`OPENAI`, `ANTHROPIC`, `GEMINI`, `OLLAMA`, `OPENAI_COMPATIBLE`) | Yes | data-model.md §7. |
| `model` | string | Yes | Provider-specific model identifier. |
| `baseUrl` | string | Conditional | Required for `OLLAMA` and `OPENAI_COMPATIBLE` (FR-012); optional (defaults to the provider's standard endpoint) for `OPENAI`/`ANTHROPIC`/`GEMINI`. |
| `apiKey` | string | Conditional | Required for `OPENAI`, `ANTHROPIC`, `GEMINI`, `OPENAI_COMPATIBLE`; optional for `OLLAMA` (FR-013, spec Acceptance Scenario US3.2). Never echoed back, logged, or included in any response/audit (data-model.md §2 `Secret`). |
| `temperature` | number | No | `null`/omitted = provider default. |
| `maxTokens` | integer | No | `null`/omitted = provider default. |

**Note — upsert semantics**: unlike Oracle connections (which have
separate `register_connection`/`update_connection` tools per FR-001's
explicit "register, update" split), `register_llm_provider` is a single
upsert tool: calling it again with an existing `id` replaces that profile's
fields (and its stored `apiKey`, when provided) rather than raising
`LLM_PROVIDER_ALREADY_EXISTS`. This asymmetry is deliberate: Oracle profiles
are the higher-risk, higher-blast-radius resource (spec Edge Case:
"Duplicate Profile Identifiers" explicitly calls for reject-or-confirm
semantics there), while LLM profiles have no equivalent spec requirement
and benefit from simpler re-registration during iterative setup.

## Success output — `LlmProviderProfileResponse`

```json
{
  "id": "openai-main",
  "name": "OpenAI (production)",
  "providerType": "OPENAI",
  "model": "gpt-4.1",
  "baseUrl": null,
  "temperature": 0.2,
  "maxTokens": 2048
}
```

Mirrors the request, minus `apiKey` (FR-008 applies identically to LLM
secrets). No connectivity probe is performed as part of registration — use
`test_llm_provider` separately (FR-014).

## Error output

See [errors.md](./errors.md).
- `INVALID_INPUT` — `id`/`name`/`providerType`/`model` missing or blank.
- `LLM_CONFIGURATION_ERROR` — `baseUrl` missing for `OLLAMA`/
  `OPENAI_COMPATIBLE`, `apiKey` missing for a provider type that requires
  one, or `providerType` is not one of the five known values.
