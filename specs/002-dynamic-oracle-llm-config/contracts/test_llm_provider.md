# MCP Tool Contract: `test_llm_provider`

Satisfies FR-014. Backing use case: `TestLlmProviderUseCase`. Supports two
mutually exclusive input forms, mirroring
[test_connection.md](./test_connection.md).

## Input — `TestLlmProviderRequest`

**Form A — test a registered profile:**

```json
{ "id": "openai-main" }
```

**Form B — test an ad-hoc candidate, without registering it:**

```json
{
  "candidate": {
    "providerType": "OPENAI_COMPATIBLE",
    "model": "llama3.1-70b",
    "baseUrl": "https://my-gateway.internal/v1",
    "apiKey": "••••••••"
  }
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Form A only | Mutually exclusive with `candidate`. |
| `candidate` | object | Form B only | Same fields as `register_llm_provider.md` (minus `id`/`name`). Never stored. Mutually exclusive with `id`. |

Exactly one of `id`/`candidate` must be present.

## Behavior

Dispatches to the `LlmConnectivityPort` implementation registered for the
resolved `providerType` (research.md §9):
- `OPENAI` / `OPENAI_COMPATIBLE` → live check via Spring AI's `OpenAiApi`
  (custom `baseUrl` for `OPENAI_COMPATIBLE`).
- `OLLAMA` → live check via Spring AI's `OllamaApi`.
- `ANTHROPIC` / `GEMINI` → no live adapter in this release; always returns
  the `LLM_PROVIDER_NOT_FOUND` error below rather than a fabricated result
  (research.md §9).

A live check issues one minimal request sufficient to confirm the endpoint
is reachable, the API key (if any) is accepted, and the configured `model`
resolves — never a full generation request.

## Success output — `LlmTestOutcomeResponse`

```json
{ "success": true, "modelId": "gpt-4.1" }
```

## Failure output (reachable provider type, probe failed)

```json
{ "success": false, "errorType": "LLM_CONNECTION_FAILED" }
```

As with `test_connection`, a failed probe against a supported provider
type is a normal `success: false` response, not an `errorCode` envelope —
it is a meaningful, expected outcome of the tool's own purpose.

## Error output

See [errors.md](./errors.md).
- `INVALID_INPUT` — neither or both of `id`/`candidate` supplied, or
  `candidate` missing a required sub-field.
- `LLM_CONFIGURATION_ERROR` — `candidate` is structurally invalid (same
  rules as `register_llm_provider`).
- `LLM_PROVIDER_NOT_FOUND` — Form A's `id` does not refer to a registered
  profile, **or** the resolved `providerType` has no live adapter in this
  release (`ANTHROPIC`, `GEMINI`).
