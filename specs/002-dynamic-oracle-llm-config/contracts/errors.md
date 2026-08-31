# MCP Tool Error Contract — Additions for Spec 002

**Extends**: `specs/001-oracle-mcp-server/contracts/errors.md`, which
remains authoritative for the original error payload shape and the
`errorCode`s raised by `list_tables`, `describe_table`, `find_columns`,
`execute_query`'s SQL/authorization pipeline (`INVALID_SQL`,
`UNSUPPORTED_SQL_COMMAND`, `UNAUTHORIZED_SCHEMA`, `UNAUTHORIZED_TABLE`,
`QUERY_LIMIT_EXCEEDED`, `QUERY_TIMEOUT`, `DATABASE_ERROR`, `INVALID_INPUT`,
`NOT_FOUND`) — all unchanged.

The error payload shape itself is unchanged:

```json
{ "errorCode": "CONNECTION_NOT_FOUND", "message": "..." }
```

## New `errorCode` values

| `errorCode` | Raised when | Backing domain exception | Applies to |
|---|---|---|---|
| `CONNECTION_NOT_FOUND` | The requested (or active) `connectionId` does not correspond to any registered profile | `ConnectionNotFoundException` | all connection-scoped tools, incl. the four existing tools when an explicit `connectionId` is given |
| `CONNECTION_ALREADY_EXISTS` | `register_connection` is called with an `id` that is already registered | `ConnectionAlreadyExistsException` | `register_connection` |
| `CONNECTION_TEST_FAILED` | A connectivity probe (against a stored profile or an ad-hoc candidate) could not establish a connection | `ConnectionTestFailedException` | `test_connection` |
| `CONNECTION_NOT_AVAILABLE` | The resolved connection exists but its last known status is `UNAVAILABLE` (spec Edge Case: "Database Offline During Switch") | `ConnectionNotAvailableException` | all connection-scoped tools |
| `NO_ACTIVE_CONNECTION` | No `connectionId` was supplied and no connection is currently active (spec Acceptance Scenario US2.3) | `ConnectionNotAvailableException` (no active id resolved) | the four existing tools, when called with no `connectionId` and no `activate_connection` has ever succeeded |
| `INVALID_CONNECTION_CONFIGURATION` | A submitted `ConnectionProfile` fails structural validation (missing host, invalid port, missing service, missing username — spec Edge Case: "Empty or Incomplete Profile Fields") | `InvalidConnectionConfigurationException` | `register_connection`, `update_connection`, `test_connection` (ad-hoc candidate form) |
| `LLM_CONFIGURATION_ERROR` | A submitted `LlmProviderProfile` fails structural/provider-specific validation (e.g. missing `baseUrl` for `OLLAMA`/`OPENAI_COMPATIBLE`) | `LlmConfigurationException` | `register_llm_provider`, `test_llm_provider` (ad-hoc candidate form) |
| `LLM_PROVIDER_NOT_FOUND` | Either the requested `id` does not correspond to any registered LLM profile, **or** the resolved `providerType` has no live connectivity adapter in this release (`ANTHROPIC`, `GEMINI` — research.md §9) | `LlmProviderNotFoundException` | `test_llm_provider`, `remove_llm_provider` |
| `LLM_CONNECTION_FAILED` | A connectivity probe against a configured LLM provider could not reach the endpoint or was rejected (invalid API key, unknown model) | `LlmConnectionFailedException` | `test_llm_provider` |

## What these responses MUST NOT contain

Same rule as the original contract, extended to the new secret types:
- No `Secret` value (password, API key) in plaintext, partial, or hashed
  form, under any field name.
- No full JDBC connection string or LLM `baseUrl` containing embedded
  credentials.
- No raw Oracle driver error text (`ORA-xxxxx`) or raw HTTP error bodies
  from an LLM provider — both are translated to the categories above; the
  original detail is logged server-side only.

## `NO_ACTIVE_CONNECTION` vs `CONNECTION_NOT_AVAILABLE`

Both ultimately map to `ConnectionNotAvailableException`, but are
distinguished by message text for caller clarity: `NO_ACTIVE_CONNECTION`
means "nothing to route to at all" (fix: call `activate_connection` or pass
an explicit `connectionId`); `CONNECTION_NOT_AVAILABLE` means "a specific
connection was identified, but its last known health check failed" (fix:
check the target database, then `test_connection` again).

## `LLM_PROVIDER_NOT_FOUND` for unimplemented provider types

Per research.md §9, calling `test_llm_provider` for an `ANTHROPIC` or
`GEMINI` profile MUST return this error (never a fabricated `success:
true`) until a live adapter for that type ships:

```json
{
  "errorCode": "LLM_PROVIDER_NOT_FOUND",
  "message": "No connectivity check is available yet for provider type ANTHROPIC. The profile was registered successfully and can be used once support is added."
}
```
