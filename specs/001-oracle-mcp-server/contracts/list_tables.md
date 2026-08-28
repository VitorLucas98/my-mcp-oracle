# MCP Tool Contract: `list_tables`

Satisfies FR-001, FR-004, FR-005. Backing use case: `ListTablesUseCase`.

## Input

No parameters required.

```json
{}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| *(none)* | | | The tool takes no arguments; JSON Schema for the tool's input is an empty object. |

## Success output — `ListTablesResponse`

```json
{
  "tables": [
    { "schema": "APP", "tableName": "CUSTOMERS" },
    { "schema": "APP", "tableName": "ORDERS" }
  ]
}
```

| Field | Type | Notes |
|---|---|---|
| `tables` | array of `{ schema: string, tableName: string }` | Only tables in an allowed schema and not on the denied-tables list (FR-004). Empty array (never omitted, never `null`) when no schemas are configured or none are visible (spec Acceptance Scenario US1.3, fail-closed). |

## Error output

See [errors.md](./errors.md). This tool can return:
- `DATABASE_ERROR` — Oracle unreachable or metadata query failure.

`list_tables` never returns `UNAUTHORIZED_SCHEMA` / `UNAUTHORIZED_TABLE` as
an *error* — unauthorized objects are silently excluded from the result
rather than triggering a rejection, since the tool has no target object to
reject; it is a discovery listing, not a query against a specific object.

## Translation notes (adapter boundary)

- Application input: none — the use case takes no parameters
  (`ListTablesUseCase.execute()` conceptually returns `List<TableInfo>`
  directly, filtered by `AccessPolicy` inside the application service, not
  by the MCP adapter).
- Application output (`List<TableInfo>`) → `ListTablesResponse.tables` is a
  direct field-for-field mapping (`TableInfo.schema` → `schema`,
  `TableInfo.tableName` → `tableName`); no MCP-specific enrichment.
