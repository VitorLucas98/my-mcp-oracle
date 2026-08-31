# MCP Tool Contract: `update_connection`

Satisfies FR-001, FR-007, FR-008. Backing use case: `UpdateConnectionUseCase`.

## Input — `UpdateConnectionRequest`

Same field set as [register_connection.md](./register_connection.md), plus
the target `id` is required and refers to an *existing* profile;
`password` is optional (omit to keep the currently stored secret
unchanged — rotating it is optional, not mandatory, on every update).

```json
{
  "id": "homologation",
  "name": "Homologation (DR)",
  "host": "hml-dr-oracle.internal",
  "port": 1521,
  "serviceName": "HMLDB",
  "username": "mcp_reader"
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Yes | Must refer to an already-registered profile. |
| `name`, `host`, `port`, `serviceName`, `sid`, `connectionUrl`, `username`, `schema`, `connectionProperties` | — | Same as `register_connection` | Full replacement of the profile's non-secret fields (not a partial patch — the caller resubmits every field it wants kept). |
| `password` | string | No | When present, replaces the stored secret. When absent, the existing secret is retained unchanged. |

## Behavior

Per FR-007 / plan input §12 (Connection Lifecycle) and Risk 1 (Connection
Pool Leak): if the update changes any connection-affecting field (`host`,
`port`, `serviceName`, `sid`, `connectionUrl`, `username`,
`connectionProperties`) or the secret, the existing pool for this
`id` (if one was created) is closed and evicted immediately — a new pool is
lazily created on next use, against the new parameters. Status resets to
`UNTESTED`. If `id` is currently the active connection, it remains active
(the active pointer is unaffected by `update_connection`).

## Success output — `ConnectionSummaryResponse`

Same shape as [register_connection.md](./register_connection.md)'s success
output, reflecting the post-update state (`status` reset to `UNTESTED`
unless nothing connection-affecting changed, in which case the previous
status is preserved).

## Error output

See [errors.md](./errors.md).
- `INVALID_INPUT` — required field missing/blank.
- `INVALID_CONNECTION_CONFIGURATION` — same structural rules as
  `register_connection`.
- `CONNECTION_NOT_FOUND` — `id` does not refer to a registered profile.
