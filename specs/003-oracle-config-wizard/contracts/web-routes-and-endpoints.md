# Web Routes & HTTP Endpoints Contract

**Feature**: [Specification 003 — Oracle MCP Configuration Wizard](../spec.md)  
**Date**: 2026-09-01  

## Web Wizard Routes (Thymeleaf UI)

| HTTP Method | Route | Description | Prerequisite State | Post-Action / Target View |
|---|---|---|---|---|
| `GET` | `/` | Root redirect | Any | Redirect to `/setup` |
| `GET` | `/setup` | Setup entry point | Any | Evaluates setup state and redirects to current incomplete step |
| `GET` | `/setup/database` | Database configuration page | Any | Renders `setup/database.html` |
| `POST` | `/setup/database/test` | Test Oracle database connection | Any | Re-renders `setup/database.html` with test result alert |
| `POST` | `/setup/database/save` | Save Oracle connection and proceed | Any | On success: updates state to `DATABASE_CONFIGURED` & redirects to `/setup/llm` |
| `GET` | `/setup/llm` | LLM configuration page | `DATABASE_CONFIGURED` or higher | Renders `setup/llm.html` (if `NOT_CONFIGURED`, redirects to `/setup/database`) |
| `POST` | `/setup/llm/test` | Test LLM provider connectivity | `DATABASE_CONFIGURED` or higher | Re-renders `setup/llm.html` with test result alert |
| `POST` | `/setup/llm/save` | Save LLM config and proceed | `DATABASE_CONFIGURED` or higher | On success: updates state to `LLM_CONFIGURED` & redirects to `/setup/complete` |
| `GET` | `/setup/complete` | Setup completion dashboard | `LLM_CONFIGURED` or `READY` | Renders `setup/complete.html` (if unconfigured, redirects to appropriate step) |
| `POST` | `/setup/finish` | Finalize setup and activate MCP | `LLM_CONFIGURED` or `READY` | Transitions to `READY` state & redirects to `/setup/complete?finished=true` |

---

## REST / JSON Status Endpoint (for Health & Status)

### `GET /api/v1/setup/status`

Returns the current sanitized setup state.

#### Response: 200 OK
```json
{
  "setupState": "READY",
  "databaseConnected": true,
  "databaseConnectionName": "Development",
  "databaseHost": "localhost",
  "databasePort": 1521,
  "databaseServiceOrSid": "FREEPDB1",
  "databaseUsername": "mcp_user",
  "databaseDefaultSchema": "HR",
  "llmConfigured": true,
  "llmProviderName": "Ollama",
  "llmModelName": "llama3.2",
  "llmBaseUrl": "http://localhost:11434",
  "lastConfiguredAt": "2026-09-01T12:00:00Z"
}
```

> **Security Note**: No passwords, API keys, or raw connection strings are ever returned by this or any other endpoint.
