# mcp-oracle

An MCP (Model Context Protocol) server, exposed over stdio, that lets AI
clients (Claude Desktop, Claude Code) discover the structure of an Oracle
database and run governed, read-only `SELECT` queries — **without ever
handing the client direct database credentials**. Every request passes
through a validation → authorization → limits → execution pipeline before
it reaches a defense-in-depth, database-level read-only Oracle user.

## Architecture

Hexagonal Architecture: `domain`/`application` are framework-free; all
Spring/JDBC/Oracle-specific code is confined to `adapter`/`infrastructure`.

```mermaid
flowchart LR
    Client["MCP Client\n(Claude Desktop / Claude Code)"] -- stdio --> Tool

    subgraph Adapter-In["adapter.in.mcp"]
        Tool["@Tool methods\n(ListTablesTool, DescribeTableTool,\nFindColumnsTool, ExecuteQueryTool)"]
    end

    subgraph Application["application"]
        UseCase["Use cases\n(ListTablesUseCase, DescribeTableUseCase,\nFindColumnsUseCase, ExecuteQueryUseCase)"]
        Service["Services\n(pipeline orchestration)"]
    end

    subgraph Domain["domain (zero framework deps)"]
        Policy["AccessPolicy /\nMaskingStrategy"]
        Model["Query / QueryResult /\nTableMetadata / ..."]
        Exceptions["Domain exceptions"]
    end

    subgraph Adapter-Out["adapter.out.oracle"]
        QueryAdapter["OracleQueryAdapter"]
        MetadataAdapter["OracleMetadataAdapter"]
    end

    subgraph Infra["infrastructure"]
        SqlValidator["SqlValidator (JSqlParser)"]
        IdentifierValidator["IdentifierValidator"]
        ErrorMapper["ExceptionToErrorMapper"]
        Audit["LoggingAuditAdapter"]
        Metrics["MetricsAspect / OracleHealthIndicator"]
    end

    Tool --> UseCase --> Service
    Service --> Policy
    Service --> SqlValidator
    Service --> IdentifierValidator
    Service --> QueryAdapter
    Service --> MetadataAdapter
    Service --> Audit
    Tool --> ErrorMapper
    Metrics -.wraps.-> Service
    QueryAdapter --> OracleDB[("Oracle Database\n(read-only user)")]
    MetadataAdapter --> OracleDB
```

### The `execute_query` pipeline

The highest-risk tool — every stage runs strictly in order, and a rejection
at any stage means the SQL never reaches the database:

```mermaid
flowchart TD
    A[Receive SQL text] --> B{Non-blank &\nwithin max-sql-length?}
    B -- no --> R1[QUERY_LIMIT_EXCEEDED / INVALID_INPUT]
    B -- yes --> C{Parses as exactly\none SELECT statement?}
    C -- no --> R2[INVALID_SQL / UNSUPPORTED_SQL_COMMAND]
    C -- yes --> D{Every referenced schema\nallowed & table not denied?}
    D -- no --> R3[UNAUTHORIZED_SCHEMA / UNAUTHORIZED_TABLE]
    D -- yes --> E[Execute via JDBC\nsetMaxRows / setQueryTimeout]
    E -- timeout --> R4[QUERY_TIMEOUT]
    E -- other DB error --> R5[DATABASE_ERROR]
    E -- success --> F[Map rows + apply\nMaskingStrategy]
    F --> G[Emit audit event]
    R1 --> G
    R2 --> G
    R3 --> G
    R4 --> G
    R5 --> G
    G --> H[Return structured result\nor safe error payload]
```

## The four MCP tools

| Tool | Purpose | Input | Notes |
|---|---|---|---|
| `list_tables` | Discover accessible tables | *(none)* | Returns only tables in an allowed schema and not on the deny list; empty array (never an error) when nothing is visible. |
| `describe_table` | Inspect a table's columns | `table` (required), `schema` (optional) | Column name/type/size/nullable/ordinal position, ordered by position. An unqualified `table` is resolved across allowed schemas; ambiguous matches return `INVALID_INPUT` asking the caller to disambiguate. |
| `find_columns` | Find tables containing a column | `columnName` (required) | Case-insensitive match across every authorized table. |
| `execute_query` | Run a single read-only `SELECT` | `sql` (required) | The only tool that touches query data; runs the full pipeline above. Returns structured `columns`/`rows`/`rowCount`, with `resultLimited: true` when truncated to `max-rows`. |

Full request/response shapes and error codes:
[specs/001-oracle-mcp-server/contracts/](specs/001-oracle-mcp-server/contracts/).

## Security model

- **Strictly read-only.** SQL is parsed with JSqlParser (a real AST, not
  string matching); anything other than a single `SELECT` statement —
  `INSERT`/`UPDATE`/`DELETE`/`MERGE`/DDL/PL-SQL/administrative commands, or
  multiple statements — is rejected with `UNSUPPORTED_SQL_COMMAND` /
  `INVALID_SQL` *before* it reaches the database, and the response states the
  command was received but never executed.
- **Centralized, fail-closed authorization.** `AccessPolicy` is the single
  source of truth for which schemas/tables are visible: an empty or missing
  `allowed-schemas` list denies everything, and a table on `denied-tables`
  is rejected even when its schema is allowed (deny-over-allow precedence).
  Every tool consults the same policy — enforcement can't be bypassed by
  phrasing a request differently.
- **Defense in depth.** Application-level authorization is backed by a
  database-level **read-only Oracle user** with no write/DDL privileges, so
  a bug in the application layer still can't mutate data.
- **Resource limits, enforced at the JDBC layer.** `max-sql-length` rejects
  oversized SQL before parsing; `max-rows` is applied via
  `Statement.setMaxRows` (fetching one extra row to detect and flag
  truncation); `timeout-seconds` is applied via `Statement.setQueryTimeout`,
  translated to a safe `QUERY_TIMEOUT` on expiry.
- **Sensitive-column masking.** Columns named in `masked-columns` always
  return a fixed placeholder (`***MASKED***`) in `execute_query` results,
  via a `MaskingStrategy` extension point — new masking rules plug in
  without touching the pipeline.
- **Safe errors.** No client response — success or error — ever contains a
  stack trace, Oracle error text (e.g. raw `ORA-*` codes), connection
  string, or credential. `ExceptionToErrorMapper` translates every domain
  exception into a stable `{errorCode, message}` pair.
- **Structured audit logging.** Every tool invocation — allowed or
  blocked — logs a `QueryAuditEvent` (timestamp, tool, allow/block outcome,
  execution time, row count, error type) using a SHA-256 `queryHash` instead
  of the full SQL text, and never a masked value.

See [specs/001-oracle-mcp-server/spec.md](specs/001-oracle-mcp-server/spec.md)
and the project constitution
(`.specify/memory/constitution.md`) for the full requirement set.

## Oracle configuration

The application connects with a **dedicated, minimally-privileged read-only
Oracle user**. Minimum required grants:

```sql
GRANT CREATE SESSION TO mcp_reader;
GRANT SELECT ON <schema>.<table> TO mcp_reader;  -- for each exposed table
GRANT SELECT ON ALL_TABLES TO mcp_reader;
GRANT SELECT ON ALL_TAB_COLUMNS TO mcp_reader;
GRANT SELECT ON ALL_CONSTRAINTS TO mcp_reader;
GRANT SELECT ON ALL_CONS_COLUMNS TO mcp_reader;
```

Never grant `INSERT`/`UPDATE`/`DELETE`/DDL privileges to this user — it is
the second layer of defense behind the application's own SQL validation.

## Environment variables

Copy `.env.example` to `.env` and fill in real values (never commit `.env`):

| Variable | Required | Purpose |
|---|---|---|
| `ORACLE_URL` | Yes | JDBC URL, e.g. `jdbc:oracle:thin:@//host:1521/service_name` |
| `ORACLE_USERNAME` | Yes | Read-only Oracle user |
| `ORACLE_PASSWORD` | Yes | Read-only Oracle user's password |
| `ORACLE_SECURITY_ALLOWED_SCHEMAS` | Yes (fail-closed) | Comma-separated schemas exposed through any tool |
| `ORACLE_SECURITY_DENIED_TABLES` | No | Comma-separated `SCHEMA.TABLE` pairs always denied |
| `ORACLE_SECURITY_MASKED_COLUMNS` | No | Comma-separated column names masked in `execute_query` results |
| `ORACLE_SECURITY_MAX_SQL_LENGTH` | No (default `10000`) | Max accepted SQL text length |
| `ORACLE_SECURITY_MAX_ROWS` | No (default `1000`) | Max rows returned per query |
| `ORACLE_SECURITY_TIMEOUT_SECONDS` | No (default `30`) | Max seconds a query may run |

## Running locally

```bash
cp .env.example .env    # then fill in real values
./mvnw clean verify     # unit tests + Testcontainers-backed integration tests
./mvnw spring-boot:run  # starts the MCP stdio server
```

The app starts even if Oracle is unreachable (FR-035) — check
`/actuator/health` to see the `oracle`/`db` component status.

## Running with Docker

```bash
docker compose up --build
```

Configuration comes exclusively from environment variables (via `.env`,
which Docker Compose loads automatically) — no credentials are baked into
the image or the compose file. For manual end-to-end testing against a
local, disposable Oracle instance (schema + read-only `mcp_reader` user
already scripted), start the fixture under [docker/](docker/) first:

```bash
cd docker && cp .env.example .env && docker compose up --build
```

then point this file's `ORACLE_URL` (root `.env`) at
`jdbc:oracle:thin:@//host.docker.internal:1521/academydb`.

## Observability

```bash
curl -s localhost:8080/actuator/health | jq
curl -s localhost:8080/actuator/metrics/mcp.tool.invocations | jq
```

- `/actuator/health` reports both application liveness and Oracle
  reachability (a dedicated `oracle` health component, layered on Spring
  Boot's standard datasource health check with an Oracle-native
  `SELECT 1 FROM DUAL` validation query).
- Micrometer meters, recorded around every application service call:
  `mcp.tool.invocations` (tagged `tool`, `outcome`), and — specific to
  `execute_query` — `query.executions`, `query.rejections` (tagged
  `reason`), `query.errors` (tagged `type`), `query.timeouts`,
  `query.execution.time`, `query.rows.returned`.

## Testing

```bash
./mvnw clean verify
```

- Domain/application unit tests run with **no live Oracle connection**
  (mocked ports).
- Adapter/integration tests use `testcontainers-oracle-free` and require
  Docker.
- The security test matrix covers: every rejected SQL command type, schema/
  table authorization (including deny-over-allow precedence and fail-closed
  behavior), identifier-injection attempts, masking, resource limits
  (length/rows/timeout), error-message safety, and audit content.

## MCP client configuration

Point an MCP client (Claude Desktop, Claude Code) at the built jar as a
local stdio server, e.g. in Claude Desktop's `claude_desktop_config.json`:

```json
{
  "mcpServers": {
    "oracle": {
      "command": "java",
      "args": ["-jar", "/absolute/path/to/target/mcp-oracle-0.0.1-SNAPSHOT.jar"],
      "env": {
        "ORACLE_URL": "jdbc:oracle:thin:@//host:1521/service_name",
        "ORACLE_USERNAME": "mcp_reader",
        "ORACLE_PASSWORD": "...",
        "ORACLE_SECURITY_ALLOWED_SCHEMAS": "APP"
      }
    }
  }
}
```

Build the jar first with `./mvnw clean package -DskipTests`.

## Known limitations

- No user authentication/authorization at the MCP layer — access control is
  purely schema/table-based (`AccessPolicy`), and transport-level trust
  (who can launch/connect to the stdio process) is assumed to be handled
  outside this system.
- Single Oracle instance per deployment; no multi-tenancy or connection
  routing.
- No streaming/paginated result sets — `execute_query` returns a single,
  bounded response per call (`max-rows`).
- HTTP/SSE MCP transport is not implemented; stdio only.

## Full design documentation

[spec.md](specs/001-oracle-mcp-server/spec.md) ·
[plan.md](specs/001-oracle-mcp-server/plan.md) ·
[data-model.md](specs/001-oracle-mcp-server/data-model.md) ·
[contracts/](specs/001-oracle-mcp-server/contracts/) ·
[quickstart.md](specs/001-oracle-mcp-server/quickstart.md)
