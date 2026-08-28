# Feature Specification: Oracle MCP Server

**Feature Branch**: `001-oracle-mcp-server`

**Created**: 2026-08-27

**Status**: Draft

**Input**: User description: "Oracle MCP Server — Consultas seguras em banco Oracle através do Model Context Protocol. Disponibilizar um MCP Server que funcione como camada segura de acesso somente-leitura entre clientes de IA (Claude, Codex, etc.) e um banco de dados Oracle, através de quatro ferramentas principais (list_tables, describe_table, find_columns, execute_query), com validação de SQL, controle de schemas/tabelas autorizados, limites de recursos (tamanho de SQL, linhas, timeout), mascaramento de dados sensíveis, tratamento seguro de erros, auditoria, observabilidade, configuração externa, testes automatizados, execução local via Maven e suporte a Docker."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - List Available Tables (Priority: P1)

A developer connected through an AI client wants to know which tables exist in the Oracle database before writing any query, so they can decide what to explore next without being granted direct database access.

**Why this priority**: This is the entry point of the entire discovery experience. Without knowing what tables exist, a user cannot productively use any other tool. It is the smallest possible slice that already delivers standalone value (a read-only inventory of the database).

**Independent Test**: Can be fully tested by invoking the table-listing tool with no parameters against a database configured with a known set of allowed schemas and blocked tables, and verifying that only authorized, non-blocked tables are returned.

**Acceptance Scenarios**:

1. **Given** a database with tables in both authorized and unauthorized schemas, **When** the user requests the list of tables, **Then** the system returns only tables belonging to authorized schemas.
2. **Given** a table that is explicitly blocked by configuration, **When** the user requests the list of tables, **Then** the blocked table does not appear in the results.
3. **Given** no authorized schemas are configured, **When** the user requests the list of tables, **Then** the system returns an empty result rather than exposing unconfigured schemas.

---

### User Story 2 - Inspect Table Structure (Priority: P1)

A developer who knows (or has just discovered) a table name wants to see its columns, data types, sizes, and nullability, so they can write a correct and safe query without guessing the schema.

**Why this priority**: Structural discovery is the second essential step of the exploration workflow and is required before most users can formulate a useful query. It delivers value on its own even without query execution.

**Independent Test**: Can be fully tested by requesting the structure of a known authorized table and verifying the returned column metadata, and by requesting the structure of a blocked or nonexistent table and verifying a safe rejection.

**Acceptance Scenarios**:

1. **Given** an authorized table, **When** the user requests its structure, **Then** the system returns schema, table name, and for each column: name, type, size (when applicable), nullability, and position.
2. **Given** a table name without a schema, **When** the user requests its structure, **Then** the system resolves it within the authorized schemas or reports that it cannot be found.
3. **Given** a blocked or unauthorized table, **When** the user requests its structure, **Then** the system rejects the request with a safe, non-revealing message.
4. **Given** a table that does not exist, **When** the user requests its structure, **Then** the system returns a safe "not found" outcome rather than a database-level error.

---

### User Story 3 - Execute Read-Only Queries Safely (Priority: P1)

A developer wants to run a specific SELECT query (for example, "show me the 10 most recent contracts") and receive structured results, without being able to modify data even if the generated SQL is malformed, malicious, or unexpected.

**Why this priority**: This is the core value proposition of the system — turning natural-language intent into safe, governed data access. It depends on discovery being possible but is the capability users ultimately came for.

**Independent Test**: Can be fully tested by submitting a valid SELECT statement and verifying structured results, and by submitting write/DDL/administrative statements or multiple chained statements and verifying they are rejected before reaching the database.

**Acceptance Scenarios**:

1. **Given** a valid, authorized SELECT statement, **When** the user executes it, **Then** the system returns the columns, rows, and row count.
2. **Given** a statement containing INSERT, UPDATE, DELETE, MERGE, DROP, ALTER, TRUNCATE, CREATE, GRANT, REVOKE, COMMIT, ROLLBACK, EXECUTE, CALL, or any PL/SQL block, **When** the user submits it for execution, **Then** the system rejects it before it reaches the database and never applies it.
3. **Given** a request containing multiple SQL statements (e.g., a SELECT followed by a DELETE), **When** the user submits it, **Then** the entire request is rejected.
4. **Given** a SELECT statement referencing an unauthorized schema or a blocked table, **When** the user executes it, **Then** the system rejects the request without contacting the database on that object.
5. **Given** a query that returns no rows, **When** it is executed, **Then** the system returns a structurally valid empty result set rather than an error.
6. **Given** a query whose results include NULL values, **When** it is executed, **Then** NULL values are represented consistently and safely in the structured output.

---

### User Story 4 - Find Tables Containing a Specific Column (Priority: P2)

A developer knows the name of a column of interest (for example, `NR_GTM`) but not which table(s) contain it, and wants to discover all authorized tables exposing that column.

**Why this priority**: This significantly accelerates exploration for users who think in terms of data attributes rather than table names, but it is not required for the minimal discovery-and-query workflow to function.

**Independent Test**: Can be fully tested by searching for a column known to exist in multiple authorized tables and one blocked table, and verifying that only authorized matches are returned.

**Acceptance Scenarios**:

1. **Given** a column name that exists in several authorized tables, **When** the user searches for it, **Then** the system returns every authorized table containing that column.
2. **Given** a column name that exists only in a blocked table, **When** the user searches for it, **Then** the system returns no matches for that table.
3. **Given** a column name search performed with different letter casing, **When** the user searches for it, **Then** the system matches consistently with standard Oracle case-insensitive identifier behavior.

---

### User Story 5 - Restrict Access to Authorized Schemas and Tables (Priority: P2)

An operator configures which Oracle schemas may be queried and which specific tables must never be exposed (e.g., tables holding credentials), so that the MCP server enforces data-access boundaries independently of what any AI client attempts to do.

**Why this priority**: This is what makes every other tool trustworthy. It is scoped separately from the individual tools because it is a cross-cutting configuration capability that governs all of them.

**Independent Test**: Can be fully tested by configuring a set of allowed schemas and denied tables, then verifying through each tool that unauthorized objects are never returned or queryable, regardless of how the request is phrased.

**Acceptance Scenarios**:

1. **Given** a schema not present in the allowed-schemas configuration, **When** any tool references it, **Then** the operation is rejected.
2. **Given** a table present in the denied-tables configuration, **When** any tool references it, **Then** the operation is rejected even if the table belongs to an allowed schema.
3. **Given** an attempt to bypass authorization by manipulating table, schema, or column name parameters (e.g., injection-style input), **When** the request is processed, **Then** the system rejects it through structural validation rather than superficial text matching.

---

### User Story 6 - Protect Sensitive Data and Operate Within Resource Limits (Priority: P3)

An operator configures sensitive columns to be masked and sets limits on SQL length, result size, and execution time, so that the system cannot leak sensitive values or be used to overload the database or the MCP server itself.

**Why this priority**: This hardens the system for production use but the core discovery and query capabilities remain usable and independently valuable without it during earlier delivery stages.

**Independent Test**: Can be fully tested by configuring a masked column and verifying its values never appear in original form in results; by submitting SQL longer than the configured maximum and verifying rejection; by executing a query that would return more rows than the configured maximum and verifying the limit is enforced; and by executing a query that exceeds the configured timeout and verifying safe termination.

**Acceptance Scenarios**:

1. **Given** a column configured for masking, **When** a query returns that column, **Then** the returned value is never the original, unmasked value.
2. **Given** a SQL statement longer than the configured maximum length, **When** it is submitted, **Then** the system rejects it before execution.
3. **Given** a query whose result set exceeds the configured maximum row count, **When** it is executed, **Then** the system applies the configured row-limit policy rather than returning unbounded results.
4. **Given** a query that runs longer than the configured timeout, **When** the timeout is reached, **Then** execution is stopped and a safe error is returned.
5. **Given** an underlying database error (e.g., connection failure or Oracle-side exception), **When** it occurs, **Then** the client receives a safe, generic error classified by type, and technical details are recorded only in logs.
6. **Given** any tool invocation, allowed or rejected, **When** it completes, **Then** an audit record is produced capturing when it happened, which tool was used, whether it was allowed or blocked, execution time, row count, and error type when applicable — without recording sensitive data or, by default, the full SQL text.

---

### Edge Cases

- What happens when a client requests `describe_table` for a table name that exists in more than one authorized schema without specifying which schema?
- How does the system handle a query that is syntactically valid SQL but semantically nonsensical (e.g., references a nonexistent column)?
- How does the system handle Oracle data types that cannot be represented directly in structured output (e.g., BLOB, CLOB) — what safe serialization strategy is used?
- What happens when `find_columns` is called with a column name that does not exist in any authorized table?
- How does the system behave when the Oracle database is temporarily unreachable at the moment a tool is invoked?
- What happens when a query uses constructs that acquire locks or hold write intent without literally being a write statement (e.g., `SELECT ... FOR UPDATE`)?
- What happens when the configured allowed-schemas list or denied-tables list is empty or missing entirely?
- How does the system handle a query result where a single row exceeds practical response size due to large CLOB/BLOB content?
- What happens when two configuration rules conflict (e.g., a table's schema is allowed, but the table itself is also on the denied list)?

## Requirements *(mandatory)*

### Functional Requirements

**Discovery**

- **FR-001**: System MUST provide a tool to list all tables visible to the caller, returning schema and table name for each, restricted to authorized schemas and excluding blocked tables.
- **FR-002**: System MUST provide a tool to describe the structure of a specific table (optionally schema-qualified), returning column name, data type, size when applicable, nullability, and ordinal position.
- **FR-003**: System MUST provide a tool to find all authorized tables containing a given column name, matching using Oracle's standard case-insensitive identifier behavior.
- **FR-004**: All discovery tools MUST exclude any schema not present in the allowed-schemas configuration and any table present in the denied-tables configuration.
- **FR-005**: Discovery tools MUST return a safe, non-revealing outcome (not a database error or stack trace) when a requested table does not exist or is not authorized.

**Query Execution**

- **FR-006**: System MUST provide a tool to execute a single read-only SQL statement and return its columns, rows, and row count in a structured, database-independent format.
- **FR-007**: System MUST validate every submitted SQL statement using structural parsing (not simple prefix or substring checks) before it can reach the database.
- **FR-008**: System MUST reject, at minimum, statements containing INSERT, UPDATE, DELETE, MERGE, DROP, ALTER, TRUNCATE, CREATE, GRANT, REVOKE, COMMIT, ROLLBACK, EXECUTE, CALL, or any PL/SQL block.
- **FR-009**: System MUST reject any request containing more than one SQL statement.
- **FR-010**: System MUST reject queries that reference a schema outside the allowed-schemas configuration or a table on the denied-tables configuration, prior to execution.
- **FR-011**: System MUST validate table names, schema names, and column names supplied as tool parameters to prevent them from being used to bypass authorization or injection safeguards.
- **FR-012**: System MUST NOT execute, apply, or forward to the database any statement classified as a write, DDL, PL/SQL, administrative, or multi-statement operation, even if it is echoed back in a response for audit or debugging purposes.

**Resource Limits**

- **FR-013**: System MUST enforce a configurable maximum SQL statement length, rejecting statements that exceed it.
- **FR-014**: System MUST enforce a configurable maximum number of result rows, applying the configured policy when a query would otherwise return more.
- **FR-015**: System MUST enforce a configurable query execution timeout, safely stopping execution and returning an error when exceeded.
- **FR-016**: All resource limits MUST be adjustable through external configuration without requiring code changes.

**Data Handling & Masking**

- **FR-017**: System MUST transform Oracle result data into structures independent of any database driver, correctly representing at minimum VARCHAR, CHAR, NUMBER, DATE, TIMESTAMP, TIMESTAMP WITH TIME ZONE, CLOB, BLOB, and NULL values.
- **FR-018**: System MUST provide a safe serialization strategy for values that cannot be represented directly in structured output.
- **FR-019**: System MUST support configurable masking of designated sensitive columns, such that their original values are never returned to the client when masking is enabled for them.
- **FR-020**: The masking mechanism MUST be extensible to accommodate additional masking rules in the future without redesigning the data pipeline.

**Access Control**

- **FR-021**: System MUST support external configuration of which Oracle schemas may be accessed by any tool.
- **FR-022**: System MUST support external configuration of specific tables that must never be accessible through any tool, regardless of schema authorization.
- **FR-023**: When authorization cannot be conclusively determined for a given request, the system MUST deny the operation by default (fail closed).

**Error Handling**

- **FR-024**: System MUST classify errors into, at minimum, the following categories: invalid SQL, unauthorized schema, unauthorized table, query timeout, query limit exceeded, database error, and invalid input.
- **FR-025**: System MUST return safe, comprehensible error messages to the client and MUST NOT expose stack traces, internal infrastructure details, or database credentials in any response.
- **FR-026**: System MUST record technical error detail only in internal logs, not in client-facing responses.

**Auditability**

- **FR-027**: System MUST record an audit entry for every tool invocation, whether allowed or blocked, capturing at minimum: timestamp, tool used, allow/block outcome, execution duration, row count returned, result outcome, and error type when applicable.
- **FR-028**: System MUST NOT record sensitive data values in audit records by default.
- **FR-029**: System MUST NOT record the full SQL text in audit records by default; a derived identifier (such as a hash of the query) MAY be used to correlate audit entries with a specific query without exposing its content.

**Observability**

- **FR-030**: System MUST expose a way to determine whether the MCP server itself is operating normally.
- **FR-031**: System MUST expose a way to determine whether the Oracle database is currently reachable.
- **FR-032**: System MUST expose counts of queries executed, queries blocked, and errors encountered, along with execution time, rows returned, and timeout occurrences.

**Configuration & Connectivity**

- **FR-033**: System MUST source all environment-specific and sensitive configuration (including Oracle connection details, credentials, pool settings, timeouts, limits, allowed schemas, denied tables, masking rules, and logging behavior) from external configuration rather than source code.
- **FR-034**: System MUST NOT contain real credentials in the source code repository at any point.
- **FR-035**: System MUST manage database connections through a pool with configurable timeout behavior, tolerate temporary database unavailability without crashing, and release connections and resources properly after use.

**Operability**

- **FR-036**: System MUST be runnable locally through a standard build-and-verify workflow that also executes the automated test suite.
- **FR-037**: System MUST be runnable via a containerized deployment method that accepts configuration through environment variables, without embedding real credentials in any container image or repository file.
- **FR-038**: System MUST maintain a clear separation between the protocol-facing tool interface, application use cases, security/authorization policy, and the Oracle-specific data access implementation, such that the core logic can be tested without a live Oracle connection.

### Key Entities

- **Table Reference**: An identifier for a database table consisting of a schema name and a table name; used across discovery and query operations and always evaluated against access-control policy before being exposed or queried.
- **Column Metadata**: Structural description of a single column belonging to a table — name, data type, size (when applicable), nullability, and ordinal position.
- **Query Request**: A single SQL read statement submitted for execution, subject to structural validation, authorization checks, and resource limits before execution.
- **Query Result**: The structured outcome of a successful query execution — a set of column names, a set of rows (each a set of column-to-value pairs), and a total row count — independent of any underlying database driver representation.
- **Access Policy**: The configured set of allowed schemas, denied tables, and masked columns that governs what any tool may expose or execute.
- **Audit Record**: A log entry describing a single tool invocation outcome — timestamp, tool name, allow/block decision, duration, row count, result classification, and error type when applicable — deliberately excluding sensitive values and, by default, full query text.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A user can go from "I don't know what data exists" to viewing a specific table's structure using only natural-language requests, without ever needing direct database credentials or a database client.
- **SC-002**: 100% of submitted write, DDL, administrative, PL/SQL, or multi-statement operations are rejected before reaching the database across the automated test suite.
- **SC-003**: 100% of requests targeting an unauthorized schema or a blocked table are rejected across the automated test suite, regardless of which tool is used to reach them.
- **SC-004**: 100% of query results respect the configured maximum row count and configured timeout in automated testing, with no unbounded result ever returned.
- **SC-005**: 0% of client-facing responses (success or error) contain database credentials, connection strings, or raw stack traces, verified across the automated test suite.
- **SC-006**: Every allowed or blocked tool invocation during testing produces a corresponding, inspectable audit record.
- **SC-007**: A masked column never appears in its original form in any query result returned to a client, across the automated test suite.
- **SC-008**: The full local verification workflow (build, automated tests) completes successfully with no manual intervention required.

## Assumptions

- The MCP server connects to a single Oracle database instance per deployment; multi-database routing is out of scope for this version.
- "Standard Oracle case-insensitive identifier behavior" means unquoted identifiers are matched case-insensitively, consistent with default Oracle behavior for unquoted object names.
- When masking is enabled for a column, the default masking strategy fully replaces the original value with a fixed, non-reversible placeholder unless a more specific rule is configured; richer masking strategies (partial reveal, format-preserving masking) are a future extensibility target, not a v1 requirement.
- Statements that acquire locks or express write intent without being classified as a literal write statement (e.g., `SELECT ... FOR UPDATE`) are treated as unsafe and rejected, consistent with the principle that only unambiguous read operations are permitted.
- If the allowed-schemas configuration is empty or missing, the system exposes no schemas by default (fail closed), rather than defaulting to "all schemas."
- Read-only access to Oracle data dictionary / metadata views is available to the configured database account for the discovery tools to function.
- The AI client (not the MCP server) is responsible for natural-language interpretation and for choosing which tool to invoke; the MCP server only validates and governs what it is asked to do.
- Deployment environments (local via build tooling, containerized via Docker) are expected to supply Oracle connectivity details and credentials through environment-specific external configuration, never through the repository.
- Trust in *who* may connect to the MCP server at all (transport-level access, such as local process invocation or network placement) is established outside this system, by the AI client configuration and deployment environment; this version focuses on governing *what* an already-connected client may do against Oracle, not on authenticating the client connection itself.
