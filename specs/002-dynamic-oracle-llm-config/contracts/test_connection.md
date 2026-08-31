# MCP Tool Contract: `test_connection`

Satisfies FR-003. Backing use case: `TestConnectionUseCase`. Supports two
mutually exclusive input forms.

## Input — `TestConnectionRequest`

**Form A — test a registered profile:**

```json
{ "id": "homologation" }
```

**Form B — test an ad-hoc candidate, without registering it:**

```json
{
  "candidate": {
    "host": "hml-oracle.internal",
    "port": 1521,
    "serviceName": "HMLDB",
    "username": "mcp_reader",
    "password": "••••••••"
  }
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `id` | string | Form A only | Must refer to an already-registered profile. Mutually exclusive with `candidate`. |
| `candidate` | object | Form B only | Same connection-addressing fields as `register_connection.md` (minus `id`/`name`), plus `password`. The candidate is **never stored** — FR-003 explicitly requires this form not to register the profile as a side effect. Mutually exclusive with `id`. |

Exactly one of `id`/`candidate` must be present.

## Behavior

Opens one short-lived probe connection (not from any cached/managed pool
for Form A — testing an existing profile does not disturb its lazily
created pool state if one already exists, and does not itself trigger pool
creation for `UNTESTED` profiles beyond the transient probe), runs a
trivial reachability check, reads `databaseType`, and closes the probe
connection immediately regardless of outcome. Updates the stored profile's
`ConnectionRuntimeStatus` (Form A only — Form B has no stored profile to
update).

## Success output — `ConnectionTestOutcomeResponse`

```json
{ "success": true, "databaseType": "Oracle Database 23ai Free" }
```

## Failure output

```json
{ "success": false, "errorType": "CONNECTION_TEST_FAILED" }
```

| Field | Type | Notes |
|---|---|---|
| `success` | boolean | |
| `databaseType` | string | Present only when `success: true`. |
| `errorType` | string | Present only when `success: false` — a safe category (see [errors.md](./errors.md)), never the raw driver exception (spec Acceptance Scenario US1.3). |

Unlike other tools, `test_connection`'s "failure" (bad credentials,
unreachable host) is reported as a **normal success-shaped response** with
`success: false` — not an `errorCode` envelope — since a failed probe is an
expected, meaningful outcome of the tool's own purpose, not a rejection of
the request itself.

## Error output

See [errors.md](./errors.md). Only for malformed requests, not for probe
failures (which use the `success: false` shape above):
- `INVALID_INPUT` — neither or both of `id`/`candidate` supplied, or
  `candidate` missing a required sub-field.
- `INVALID_CONNECTION_CONFIGURATION` — `candidate`'s connection-addressing
  fields are structurally invalid (same rules as `register_connection`).
- `CONNECTION_NOT_FOUND` — Form A's `id` does not refer to a registered
  profile.
