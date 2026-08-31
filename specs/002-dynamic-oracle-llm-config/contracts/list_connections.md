# MCP Tool Contract: `list_connections`

Satisfies FR-001, FR-008. Backing use case: `ListConnectionsUseCase`. Takes
no input.

## Input

None.

## Success output — `ListConnectionsResponse`

```json
{
  "connections": [
    { "id": "default", "name": "Default", "status": "AVAILABLE", "active": true },
    { "id": "homologation", "name": "Homologation", "status": "UNTESTED", "active": false }
  ]
}
```

| Field | Type | Notes |
|---|---|---|
| `connections` | array of `ConnectionSummaryResponse` | See `data-model.md` §4 `ConnectionSummary`. Ordered by registration order. Empty array (never `null`) when no profiles are registered — cannot happen in practice once the server has started, since the legacy default profile is always auto-registered (spec FR-017), but the response shape does not special-case that. |
| `connections[].id`, `.name` | string | Never any other profile field (`host`, `port`, `username`, `connectionUrl`, `connectionProperties`, `schema`) — deliberately narrower than the full `ConnectionProfile` to minimize the surface a client-visible listing exposes, beyond simply omitting the secret. A client that needs the full non-secret detail of one profile can be added later (`get_connection`) if a use case emerges; not required by any FR-001..FR-018 acceptance scenario. |
| `connections[].status` | string (`UNTESTED`/`AVAILABLE`/`UNAVAILABLE`) | Last known connectivity health (data-model.md §3). |
| `connections[].active` | boolean | `true` for at most one entry — the connection the four Oracle tools currently resolve to when no explicit `connectionId` is given. |

Never contains `password`, any `connectionProperties` value, or a JDBC URL
(FR-008).

## Error output

None — this tool cannot fail beyond the generic transport-level MCP error
path (it performs no I/O and requires no input).
