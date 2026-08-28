# MCP Tool Contract: `find_columns`

Satisfies FR-003, FR-004, FR-005. Backing use case: `FindColumnsUseCase`.

## Input — `FindColumnsRequest`

```json
{
  "columnName": "NR_GTM"
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `columnName` | string | Yes | Matched case-insensitively, consistent with standard Oracle unquoted-identifier behavior (spec Acceptance Scenario US4.3). Must be non-blank — blank/missing is `INVALID_INPUT`. |

## Success output — `FindColumnsResponse`

```json
{
  "tables": [
    { "schema": "APP", "tableName": "CONTRACTS" },
    { "schema": "APP", "tableName": "CONTRACT_AMENDMENTS" }
  ]
}
```

| Field | Type | Notes |
|---|---|---|
| `tables` | array of `{ schema: string, tableName: string }` | Every authorized table (allowed schema, not denied) containing a column matching `columnName`. Empty array (never `null`) when there is no match, including the case where the only match is in a blocked table (spec Acceptance Scenario US4.2) or the column does not exist anywhere (Edge Case). |

## Error output

See [errors.md](./errors.md). This tool can return:
- `INVALID_INPUT` — `columnName` missing/blank.
- `DATABASE_ERROR` — Oracle unreachable or metadata query failure.

`find_columns` behaves like `list_tables` with respect to authorization: it
never surfaces `UNAUTHORIZED_*` as an error, since unauthorized matches are
simply excluded from the result rather than rejected (there is no single
target object the request is "about").

## Translation notes (adapter boundary)

- MCP request → application input: `FindColumnsRequest.columnName` →
  `FindColumnsUseCase.execute(columnName)`.
- Application output (`List<TableInfo>`, already filtered by `AccessPolicy`
  inside the application service) → `FindColumnsResponse.tables`, a direct
  field-for-field mapping identical to `list_tables`' output shape.
