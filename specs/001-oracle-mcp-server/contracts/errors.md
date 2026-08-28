# MCP Tool Error Contract

**Applies to**: all four tools (`list_tables`, `describe_table`,
`find_columns`, `execute_query`).

Every tool response is either a **success payload** (see each tool's
contract file) or an **error payload**. The MCP layer never lets a Java
exception, stack trace, or database-driver object escape as the response
(constitution Principle IV/XVI, FR-025, FR-026).

## Error payload shape

```json
{
  "errorCode": "UNAUTHORIZED_TABLE",
  "message": "The requested table is not accessible."
}
```

| Field | Type | Description |
|---|---|---|
| `errorCode` | string (enum, see below) | Stable, machine-readable category. Part of the tool's public contract (plan Section 17/19; constitution Principle XVII) — MUST NOT change meaning across releases without a spec update. |
| `message` | string | Safe, human-readable explanation. MUST NOT contain SQL text, stack traces, connection strings, credentials, or internal class/package names. |

## `errorCode` enum

Directly derived from FR-024 and constitution Principle XVI's required
exception set:

| `errorCode` | Raised when | Backing domain exception |
|---|---|---|
| `INVALID_SQL` | SQL fails to parse, is not a single `SELECT` statement, or fails structural validation | `InvalidSqlException` |
| `UNSUPPORTED_SQL_COMMAND` | SQL parses but is a DML/DDL/PL-SQL/administrative/multi-statement command (INSERT, UPDATE, DELETE, MERGE, DROP, ALTER, TRUNCATE, CREATE, GRANT, REVOKE, COMMIT, ROLLBACK, EXECUTE, CALL, PL/SQL block) | `UnsupportedSqlCommandException` |
| `UNAUTHORIZED_SCHEMA` | A referenced schema is not in the allowed-schemas configuration | `UnauthorizedSchemaException` |
| `UNAUTHORIZED_TABLE` | A referenced table is on the denied-tables configuration, or a `describe_table`/`find_columns` target is not authorized | `UnauthorizedTableException` |
| `QUERY_LIMIT_EXCEEDED` | SQL text exceeds the configured maximum length before execution | `QueryLimitExceededException` |
| `QUERY_TIMEOUT` | Query execution exceeded the configured timeout | `QueryTimeoutException` |
| `DATABASE_ERROR` | Any other Oracle-side failure (connectivity, syntax the DB itself rejects post-validation, etc.) | `OracleQueryException` |
| `INVALID_INPUT` | Tool input fails basic contract validation (missing required field, empty string, malformed identifier) before it even reaches SQL/authorization logic | `InvalidToolInputException` |
| `NOT_FOUND` | `describe_table` target does not exist (and is not simply unauthorized — see note below) | (application-level "not found" outcome; not necessarily a thrown domain exception) |

**On distinguishing `NOT_FOUND` from `UNAUTHORIZED_TABLE`**: per FR-005 and
FR-023 (fail-closed), when the system cannot safely determine whether a
table is "genuinely absent" versus "exists but is denied/unauthorized," it
MUST prefer the response that reveals the least information. In practice
this means: **only** return `NOT_FOUND` when the table does not exist even
after ignoring authorization (i.e., its absence is independent of the access
policy); if existence cannot be checked without first authorizing (e.g. the
schema itself is not allowed, so its object list is never queried), return
`UNAUTHORIZED_TABLE` / `UNAUTHORIZED_SCHEMA` instead of leaking existence
information for schemas the caller has no visibility into.

## What error responses MUST NOT contain

Per constitution Principle I/XVI and FR-025/FR-026:
- Stack traces or exception class names.
- Oracle error codes/messages verbatim (e.g. raw `ORA-00942` text) — these
  are translated into the categories above; the original detail is logged
  server-side only, correlated via the same audit/log mechanism used for
  successful calls.
- Database connection strings, hostnames, ports, credentials.
- The full submitted SQL text (the request already contains it on the
  client side; echoing it back is permitted per constitution Principle
  I/III, but only as inert data — never combined with output that implies
  it ran).

## Rejected-but-echoed SQL commands

For `UNSUPPORTED_SQL_COMMAND` specifically, constitution Principle XVI
requires the response to clearly state that the command was **received but
never executed**. Example:

```json
{
  "errorCode": "UNSUPPORTED_SQL_COMMAND",
  "message": "The submitted statement is a DELETE command. This server operates exclusively in read-only mode; the statement was received but was not executed."
}
```
