# MCP Tool Contract: `execute_query`

Satisfies FR-006 through FR-020. Backing use case: `ExecuteQueryUseCase`.
This is the highest-risk tool in the system (constitution Principle I/III)
— every rule in the Security Boundary (plan Section 33) applies to it.

## Input — `ExecuteQueryRequest`

```json
{
  "sql": "SELECT customer_id, email FROM app.customers WHERE created_at > DATE '2026-01-01'"
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `sql` | string | Yes | A single SQL statement, intended to be a read-only `SELECT`. Subject to the full validation pipeline (plan Section 13) before any authorization or execution step runs. Must be non-blank and within the configured maximum length — both checked before parsing. |

## Success output — `ExecuteQueryResponse`

```json
{
  "columns": [
    { "name": "CUSTOMER_ID", "dataType": "NUMBER" },
    { "name": "EMAIL", "dataType": "VARCHAR" }
  ],
  "rows": [
    { "CUSTOMER_ID": 1001, "EMAIL": "***MASKED***" },
    { "CUSTOMER_ID": 1002, "EMAIL": null }
  ],
  "rowCount": 2,
  "resultLimited": false,
  "executionTimeMillis": 42
}
```

| Field | Type | Notes |
|---|---|---|
| `columns` | array of `{ name: string, dataType: string }` | Database-independent type names (FR-017). |
| `rows` | array of objects, keyed by column name | Values are JSON-safe (`string`, `number`, `boolean`, `null`, or ISO-8601 string for temporal types). `NULL` values are JSON `null`, always present as a key (FR-017, spec Acceptance Scenario US3.6). Masked columns (FR-019) carry the fixed placeholder value instead of the original. Empty array (never `null`) for a query matching no rows (spec Acceptance Scenario US3.5). |
| `rowCount` | integer | Number of rows actually returned (post-limiting). |
| `resultLimited` | boolean | `true` when the result was truncated to the configured maximum row count (FR-014) — see `QueryExecutionMetadata.resultLimited` in [data-model.md](../data-model.md). |
| `executionTimeMillis` | integer | Query execution duration. |

## Error output

See [errors.md](./errors.md). This tool can return all documented error
codes:
- `INVALID_INPUT` — `sql` missing/blank.
- `QUERY_LIMIT_EXCEEDED` — SQL text longer than the configured maximum
  length (checked before parsing, FR-013).
- `INVALID_SQL` — fails to parse, or parses to something other than a
  single `SELECT` (includes `SELECT ... FOR UPDATE` and similar
  lock-acquiring constructs, per spec Assumptions — treated as unsafe).
- `UNSUPPORTED_SQL_COMMAND` — parses successfully but is a
  DML/DDL/PL-SQL/administrative statement, or more than one statement was
  submitted (FR-008, FR-009). Response message MUST state the command was
  received but never executed (constitution Principle XVI — see
  [errors.md](./errors.md) example).
- `UNAUTHORIZED_SCHEMA` — a referenced schema is outside `allowedSchemas`.
- `UNAUTHORIZED_TABLE` — a referenced table is on `deniedTables`.
- `QUERY_TIMEOUT` — execution exceeded the configured timeout (FR-015).
- `DATABASE_ERROR` — any other Oracle-side failure surfaced after passing
  every prior gate (e.g. transient connectivity loss).

## Validation pipeline (normative order)

Per plan Section 13 / Section 33, executed in this order — an earlier stage
failing MUST short-circuit every later stage (no partial execution, no
database contact until stage 6 is fully passed):

1. Input validation (`sql` non-blank) → `INVALID_INPUT`.
2. Max-length check → `QUERY_LIMIT_EXCEEDED`.
3. Structural parse (single statement) → `INVALID_SQL` (parse failure or
   multi-statement).
4. Statement-type validation (must be `SELECT`, no PL/SQL/DML/DDL/admin) →
   `UNSUPPORTED_SQL_COMMAND`.
5. Schema/table extraction + authorization → `UNAUTHORIZED_SCHEMA` /
   `UNAUTHORIZED_TABLE`.
6. Execution (with timeout + row-limit applied at the JDBC layer) →
   `QUERY_TIMEOUT` / `DATABASE_ERROR` on failure, otherwise proceed.
7. Result mapping + masking → `ExecuteQueryResponse`.
8. Audit event emission (always — regardless of which stage the request
   stopped at).

## Translation notes (adapter boundary)

- MCP request → application input: `ExecuteQueryRequest.sql` →
  `Query(sql)` ([data-model.md §1](../data-model.md)), passed to
  `ExecuteQueryUseCase.execute(Query)`.
- Application output (`QueryResult`) → `ExecuteQueryResponse`:
  `QueryResult.columns` → `columns` (1:1), `QueryResult.rows` → `rows`
  (each `QueryRow.values` map becomes one JSON object), `QueryResult.
  metadata.rowCount`/`resultLimited`/`executionTimeMillis` → the
  corresponding top-level response fields.
- The MCP adapter performs no SQL inspection of its own — every validation
  step above happens inside the application layer / SQL validation
  component, never in the MCP tool method itself (constitution Principle
  IV, plan Section 8).
