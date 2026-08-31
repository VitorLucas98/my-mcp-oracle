# MCP Tool Contract: `remove_connection`

Satisfies FR-001, FR-007. Backing use case: `RemoveConnectionUseCase`.

## Input — `RemoveConnectionRequest`

```json
{ "id": "homologation" }
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Yes | Profile to remove. |

## Behavior

Per plan input §12 (Connection Lifecycle) and Risk 1 (Connection Pool
Leak): removal immediately closes and evicts the profile's pool (if one was
created) and its stored secret. If `id` was the active connection, the
active pointer is cleared (subsequent calls to the four Oracle tools with
no explicit `connectionId` return `NO_ACTIVE_CONNECTION` until a new
connection is activated — spec Edge Case: "Concurrent Profile Deletion": an
in-flight query already using the removed profile's pool runs to
completion/timeout on the connection it already holds; the pool is not
force-closed out from under a live `Connection` object mid-query, only
prevented from serving *new* checkouts).

## Success output

```json
{ "id": "homologation", "removed": true }
```

## Error output

See [errors.md](./errors.md).
- `CONNECTION_NOT_FOUND` — `id` does not refer to a registered profile.
