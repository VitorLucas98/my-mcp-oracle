# Existing Tool Contracts — Addendum for Spec 002

**Extends**: `specs/001-oracle-mcp-server/contracts/{list_tables,
describe_table, find_columns, execute_query}.md`, which remain authoritative
for every field, success shape, and error code **other than** the one
addition below. Satisfies FR-004, FR-005, FR-018 (backward-compatible tool
contracts).

## The one change: an optional `connectionId` field

All four existing tools' request shapes gain one new, optional field.
`list_tables` (which had no request body in Spec 001) gains a request body
containing only this field.

| Field | Type | Required | Notes |
|---|---|---|---|
| `connectionId` | string | No | Selects which registered Oracle connection profile this call targets. When omitted, the server uses whichever profile is currently active (`activate_connection` — see [activate_connection.md](./activate_connection.md)). |

Example — `execute_query` targeting a specific profile explicitly:

```json
{
  "sql": "SELECT customer_id, email FROM app.customers WHERE created_at > DATE '2026-01-01'",
  "connectionId": "homologation"
}
```

Example — `list_tables` with no explicit target (uses the active
connection):

```json
{}
```

An MCP client written against the Spec 001 contract (which never sends
`connectionId`) continues to work unmodified: it always resolves to the
active connection, which — for an existing single-database deployment — is
automatically the legacy default profile created at startup (spec FR-017,
US5; see [../research.md](../research.md) §5).

## Resolution rule (applies identically to all four tools)

1. If `connectionId` is present in the request: validate it refers to a
   registered profile.
   - Unknown id → `CONNECTION_NOT_FOUND`.
   - Known id, but its last known health status is `UNAVAILABLE` →
     `CONNECTION_NOT_AVAILABLE`.
2. If `connectionId` is absent: use the server's current active-connection
   id.
   - No connection has ever been activated → `NO_ACTIVE_CONNECTION`.
3. Once resolved, every other rule from the tool's Spec 001 contract
   applies unchanged and in full — SQL validation, schema/table
   authorization (`AccessPolicy`, still global across all connections —
   [../research.md](../research.md) §6), row limits, timeout, masking,
   error translation. **No connection-selection step ever substitutes for,
   shortcuts, or runs after any part of the read-only security pipeline** —
   it only determines which `DataSource` that already-identical pipeline
   executes against (spec FR-009; plan input §54 Security Model).

## Audit and metrics impact

Every invocation's `QueryAuditEvent` (see
[../data-model.md](../data-model.md) §10) now carries the resolved
`connectionId`, and every `mcp.tool.invocations`/`query.*` Micrometer meter
carries a `connection` tag with the same value (research.md §10) — visible
to operators, never part of the MCP response payload itself.

## What did NOT change

- Tool names (`list_tables`, `describe_table`, `find_columns`,
  `execute_query`).
- All other request fields (`sql`, `tableName`, `schema`, `columnName`,
  etc. — see each tool's Spec 001 contract file).
- All success response shapes.
- All Spec 001 error codes and their meaning.
