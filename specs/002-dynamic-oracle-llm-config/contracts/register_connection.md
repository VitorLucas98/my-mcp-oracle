# MCP Tool Contract: `register_connection`

Satisfies FR-001, FR-002, FR-008. Backing use case: `RegisterConnectionUseCase`.

## Input — `RegisterConnectionRequest`

```json
{
  "id": "homologation",
  "name": "Homologation",
  "host": "hml-oracle.internal",
  "port": 1521,
  "serviceName": "HMLDB",
  "username": "mcp_reader",
  "password": "••••••••",
  "schema": "APP",
  "connectionProperties": { "oracle.net.CONNECT_TIMEOUT": "5000" }
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Yes | Unique profile identifier. `^[a-zA-Z0-9_-]{1,64}$`. Rejected if already registered. |
| `name` | string | Yes | Human-readable display name. |
| `host` | string | Conditional | Required unless `connectionUrl` is supplied. |
| `port` | integer | Conditional | Required with `host`. `1..65535`. |
| `serviceName` | string | Conditional | Exactly one of `serviceName`/`sid` required with `host`. |
| `sid` | string | Conditional | See `serviceName`. |
| `connectionUrl` | string | Conditional | Full JDBC URL, alternative to `host`/`port`/`serviceName`/`sid`. |
| `username` | string | Yes | Oracle read-only user for this profile. |
| `password` | string | Yes | Never echoed back, logged, or included in any response/audit/metric (data-model.md §2 `Secret`). |
| `schema` | string | No | Default schema hint. |
| `connectionProperties` | object of string→string | No | Free-form JDBC properties. |

## Success output — `ConnectionSummaryResponse`

```json
{
  "id": "homologation",
  "name": "Homologation",
  "status": "UNTESTED",
  "active": false
}
```

| Field | Type | Notes |
|---|---|---|
| `id`, `name` | string | Echoed from the request. |
| `status` | string (`UNTESTED`/`AVAILABLE`/`UNAVAILABLE`) | Always `UNTESTED` immediately after `register_connection` — no connectivity probe is performed as part of registration (FR-003: testing is a separate, explicit step; pool creation is lazy, research.md §3). |
| `active` | boolean | Always `false` for a newly registered profile — registration never implicitly activates (call `activate_connection` explicitly). |

The response never contains `host`, `port`, `username`, or any other raw
connection detail beyond `id`/`name` — see
[list_connections.md](./list_connections.md) for the fuller read-only view
returned by listing, which is likewise credential-free.

## Error output

See [errors.md](./errors.md).
- `INVALID_INPUT` — `id`/`name`/`username`/`password` missing or blank.
- `INVALID_CONNECTION_CONFIGURATION` — neither a valid `connectionUrl` nor a
  complete `host`+`port`+(`serviceName`|`sid`) combination was supplied, or
  `port` is out of range.
- `CONNECTION_ALREADY_EXISTS` — `id` is already registered (spec Edge Case:
  "Duplicate Profile Identifiers"; use `update_connection` to modify an
  existing profile instead).
