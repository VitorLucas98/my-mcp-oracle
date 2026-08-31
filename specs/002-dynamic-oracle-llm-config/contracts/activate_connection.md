# MCP Tool Contract: `activate_connection`

Satisfies FR-004, FR-005. Backing use case: `ActivateConnectionUseCase`.

## Input — `ActivateConnectionRequest`

```json
{ "id": "homologation" }
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Yes | Must refer to an already-registered profile. |

## Behavior

Atomically updates the server's shared active-connection pointer
(`AtomicReference<String>`, research.md §2) to `id`. Per spec FR-005 /
SC-002, this takes effect for the *next* request immediately (no restart,
no propagation delay) — every subsequent call to any of the four Oracle
tools that omits `connectionId` resolves to `id` starting with the very
next invocation. **Activation does not itself test connectivity** — a
profile with `status: UNAVAILABLE` (or `UNTESTED`) can still be activated
(spec Edge Case: "Database Offline During Switch": selection always
succeeds; only the *next tool call's* attempt to actually use the
connection can fail, safely, with `CONNECTION_NOT_AVAILABLE`/
`DATABASE_ERROR`).

Activating a connection never affects any other profile's pool, status, or
registration — only the shared pointer changes.

## Success output

```json
{ "id": "homologation", "active": true }
```

## Error output

See [errors.md](./errors.md).
- `CONNECTION_NOT_FOUND` — `id` does not refer to a registered profile.
