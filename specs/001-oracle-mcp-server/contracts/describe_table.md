# MCP Tool Contract: `describe_table`

Satisfies FR-002, FR-004, FR-005. Backing use case: `DescribeTableUseCase`.
Addresses the Edge Case of an unqualified table name resolvable in more than
one authorized schema (see Resolution rules below).

## Input — `DescribeTableRequest`

```json
{
  "schema": "APP",
  "table": "CUSTOMERS"
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `schema` | string | No | Oracle schema/owner. When omitted, the table is resolved across all allowed schemas (see Resolution rules). |
| `table` | string | Yes | Table name, matched case-insensitively per standard Oracle unquoted-identifier behavior. Must be non-blank — a blank/missing value is `INVALID_INPUT`, not `NOT_FOUND`. |

## Success output — `DescribeTableResponse`

```json
{
  "schema": "APP",
  "tableName": "CUSTOMERS",
  "columns": [
    { "name": "CUSTOMER_ID", "dataType": "NUMBER", "size": 10, "nullable": false, "ordinalPosition": 1 },
    { "name": "EMAIL", "dataType": "VARCHAR2", "size": 255, "nullable": true, "ordinalPosition": 2 },
    { "name": "CREATED_AT", "dataType": "DATE", "size": null, "nullable": false, "ordinalPosition": 3 }
  ]
}
```

| Field | Type | Notes |
|---|---|---|
| `schema` | string | Resolved schema (echoes the input when supplied, or the schema the table was resolved into when it was omitted). |
| `tableName` | string | Resolved table name. |
| `columns` | array of `{ name, dataType, size, nullable, ordinalPosition }` | Ordered by `ordinalPosition` ascending (FR-002). `size` is `null` when not applicable to the data type. |

## Error output

See [errors.md](./errors.md). This tool can return:
- `INVALID_INPUT` — `table` missing/blank.
- `UNAUTHORIZED_SCHEMA` — the supplied `schema` is not in the allowed list.
- `UNAUTHORIZED_TABLE` — the table is on the denied-tables list, or (when
  `schema` was omitted) exists only in schemas that are not authorized.
- `NOT_FOUND` — the table genuinely does not exist in any authorized,
  resolvable scope (spec Acceptance Scenario US2.4).
- `DATABASE_ERROR` — Oracle unreachable or metadata query failure.

## Resolution rules for an omitted `schema` (Edge Case)

1. Search for `table` (case-insensitively) across every schema in
   `allowedSchemas`, excluding any match that is itself on
   `deniedTables`.
2. Exactly one authorized match → resolve and describe it.
3. Zero authorized matches → `NOT_FOUND` (per the fail-closed information-
   hiding rule in [errors.md](./errors.md): the caller cannot distinguish
   "does not exist anywhere" from "exists only in an unauthorized schema").
4. **More than one authorized match** (the Edge Case explicitly called out
   in the spec) → `INVALID_INPUT` with a message asking the caller to
   disambiguate by supplying `schema` explicitly. This is a deliberate
   application-level decision (not a database error) since the request is
   well-formed but insufficiently specific.

## Translation notes (adapter boundary)

- MCP request → application input: `DescribeTableRequest{schema, table}` →
  a schema-optional lookup key passed to `DescribeTableUseCase`. The
  optionality of `schema` is preserved into the application layer (it is
  the use case, not the MCP adapter, that performs multi-schema
  resolution against `AccessPolicy`).
- Application output (`TableMetadata`) → `DescribeTableResponse` is a
  direct field-for-field mapping of `TableMetadata.schema`/`tableName` and
  each `ColumnMetadata` entry.
