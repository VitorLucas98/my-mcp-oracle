# Data Model: Oracle MCP Server

**Date**: 2026-08-27 | **Feature**: [spec.md](./spec.md) | **Research**: [research.md](./research.md)

Scope: domain-level models only (`com.example.oraclemcp.domain.model`, per
plan Section 4). These types MUST NOT depend on Spring, JDBC, MCP, or Oracle.
MCP request/response contracts are separate (see [contracts/](./contracts/))
and are translated to/from these domain models at the adapter boundary.

Java Records are used throughout per plan Section 4 ("Java Records SHOULD be
preferred for immutable DTO-like domain models").

---

## Entity summary

| Entity | Corresponds to spec Key Entity | Produced/consumed by |
|---|---|---|
| `Query` | Query Request | Input to `ExecuteQueryUseCase` |
| `QueryResult` | Query Result | Output of `ExecuteQueryUseCase` |
| `QueryColumn` | (part of Query Result) | Nested in `QueryResult` |
| `QueryRow` | (part of Query Result) | Nested in `QueryResult` |
| `QueryExecutionMetadata` | (part of Query Result) | Nested in `QueryResult` |
| `TableInfo` | Table Reference | Output of `ListTablesUseCase`, `FindColumnsUseCase` |
| `TableMetadata` | (aggregate of Column Metadata) | Output of `DescribeTableUseCase` |
| `ColumnMetadata` | Column Metadata | Nested in `TableMetadata` |
| `AccessPolicy` | Access Policy | Consumed by authorization component (application layer) |
| `QueryAuditEvent` | Audit Record | Produced by `AuditPort` callers |

---

## 1. `Query`

Represents a single, not-yet-validated SQL read request submitted through
`execute_query`.

```java
public record Query(
    String sql
) {}
```

**Fields**:
- `sql` — the raw SQL text as submitted by the client. Not yet parsed,
  authorized, or limited at this point in the pipeline.

**Validation rules** (enforced by the SQL validation pipeline, not by this
record itself — the record is a plain carrier):
- Must not be null or blank.
- Must not exceed the configured maximum SQL length (FR-013).
- Must parse to exactly one statement (FR-009).
- Must parse to a `SELECT` statement only (FR-008).
- Every referenced schema/table must pass `AccessPolicy` checks (FR-010).

**State transitions**: `Query` (raw) → validated/parsed internal
representation (application-layer concept, not a domain model — the parsed
AST stays inside the SQL validation component) → executed via
`QueryExecutionPort` → `QueryResult`.

---

## 2. `QueryColumn`

Structural description of one column in a query result set (distinct from
`ColumnMetadata`, which describes a persisted table's column — `QueryColumn`
describes a column of an arbitrary, possibly computed, `SELECT` result).

```java
public record QueryColumn(
    String name,
    String dataType
) {}
```

**Fields**:
- `name` — the result column's label (as returned by the JDBC driver /
  aliased in the `SELECT` list).
- `dataType` — a database-independent type descriptor (e.g. `"VARCHAR"`,
  `"NUMBER"`, `"DATE"`, `"TIMESTAMP"`, `"TIMESTAMP_WITH_TIME_ZONE"`,
  `"CLOB"`, `"BLOB"`), produced by the Oracle adapter's JDBC-type-to-domain-
  type mapping (FR-017).

---

## 3. `QueryRow`

A single row of a query result: an ordered map of column name to value.

```java
public record QueryRow(
    Map<String, Object> values
) {}
```

**Fields**:
- `values` — column name → value. Value types are limited to the safe,
  serializable set produced by the Oracle adapter's mapping layer: `String`,
  `BigDecimal`/`Long`/`Double` (numeric), `LocalDate`/`LocalDateTime`/
  `OffsetDateTime` (temporal), `Boolean`, or `null`. Large object types
  (CLOB/BLOB) are represented per the safe serialization strategy defined
  below (FR-018) — never as raw driver-specific handles (`Clob`, `Blob`,
  `ResultSet`).
- Masked columns (FR-019) have their value replaced with the fixed masking
  placeholder (e.g. `"***MASKED***"`) by the masking stage before a
  `QueryRow` is considered final/client-facing.

**Safe serialization strategy for non-representable values** (FR-018,
addressing the CLOB/BLOB Edge Case):
- `CLOB` → materialized as a `String` up to a configurable maximum inline
  character length; if the LOB exceeds that length, the value is replaced
  with a truncation marker (e.g. `"<clob truncated: N chars>"`) rather than
  streaming unbounded content into a response.
- `BLOB` → never inlined as raw bytes; represented as a marker describing
  its size (e.g. `"<blob: N bytes>"`), since binary data has no safe textual
  MCP representation and is not needed for the discovery/read use cases this
  server exists to support.
- This keeps a single large-object row from making a response unbounded,
  addressing the "single row exceeds practical response size" Edge Case.

---

## 4. `QueryExecutionMetadata`

Execution-facing facts about a completed query, separate from the row data
itself — this is what feeds both the MCP response's informational fields and
the audit trail (without being the audit record itself).

```java
public record QueryExecutionMetadata(
    int rowCount,
    boolean resultLimited,
    long executionTimeMillis
) {}
```

**Fields**:
- `rowCount` — number of rows actually returned (after any row-limit
  truncation).
- `resultLimited` — `true` when the underlying result would have exceeded
  the configured maximum row count and was truncated (FR-014); lets the
  client distinguish "there were exactly N rows" from "there were more than
  N rows."
- `executionTimeMillis` — wall-clock execution duration, used for both the
  MCP response and `query.execution.time` metrics (plan Section 24).

---

## 5. `QueryResult`

The full, structured outcome of a successful `execute_query` invocation.

```java
public record QueryResult(
    List<QueryColumn> columns,
    List<QueryRow> rows,
    QueryExecutionMetadata metadata
) {}
```

**Fields**:
- `columns` — ordered result column descriptors.
- `rows` — ordered result rows; each row's key set matches `columns`'
  names. Empty list (not `null`) for a query that matched no rows (spec
  Acceptance Scenario US3.5 — "structurally valid empty result set").
- `metadata` — see `QueryExecutionMetadata` above.

**Validation rules**:
- `rows` must never exceed the configured maximum row count (FR-014) —
  enforced upstream by the Oracle adapter's row-limiting strategy
  ([research.md §6](./research.md)); `QueryResult` itself is just the
  carrier of an already-limited result.
- NULL column values are represented as Java `null` inside a `QueryRow`'s
  `values` map (never omitted, never as a sentinel string), so the client
  can distinguish "NULL" from "empty string" consistently (spec Acceptance
  Scenario US3.6).

---

## 6. `TableInfo`

A single table reference, as exposed by `list_tables` and `find_columns`.

```java
public record TableInfo(
    String schema,
    String tableName
) {}
```

**Fields**:
- `schema` — Oracle schema/owner name.
- `tableName` — Oracle table name.

**Validation rules**: every `TableInfo` returned by any use case MUST already
have passed `AccessPolicy` filtering (allowed schema, not on the denied-table
list) — this record carries no policy state itself; it is only ever
constructed for objects that already cleared authorization (FR-001, FR-004).

---

## 7. `ColumnMetadata`

Structural description of one column of a real, persisted table (used by
`describe_table`).

```java
public record ColumnMetadata(
    String name,
    String dataType,
    Integer size,
    boolean nullable,
    int ordinalPosition
) {}
```

**Fields**:
- `name` — column name.
- `dataType` — Oracle data type name (e.g. `VARCHAR2`, `NUMBER`, `DATE`).
- `size` — column size/precision when applicable (`null` when not
  meaningful for the type, e.g. `DATE`).
- `nullable` — whether the column allows `NULL`.
- `ordinalPosition` — 1-based column position in the table, per FR-002.

---

## 8. `TableMetadata`

The full structural description of one table, as returned by
`describe_table`.

```java
public record TableMetadata(
    String schema,
    String tableName,
    List<ColumnMetadata> columns
) {}
```

**Fields**:
- `schema`, `tableName` — resolved, authorized table identity (after schema
  resolution when the client omitted the schema — Edge Case: ambiguous
  unqualified table name across multiple authorized schemas is resolved or
  reported as unresolvable by the application service, not encoded in this
  record).
- `columns` — ordered by `ordinalPosition`.

---

## 9. `AccessPolicy`

The configured access-control state that governs every tool (spec Key
Entity: Access Policy). This is a domain **policy** object (plan Section 4:
`domain.policy`), not merely configuration data — it exposes the decision
functions used by the application layer's authorization step.

```java
public record AccessPolicy(
    Set<String> allowedSchemas,
    Set<String> deniedTables,
    Set<String> maskedColumns
) {

    public boolean isSchemaAllowed(String schema) {
        return allowedSchemas.contains(normalize(schema));
    }

    public boolean isTableDenied(String schema, String table) {
        return deniedTables.contains(normalize(schema) + "." + normalize(table));
    }

    public boolean isColumnMasked(String columnName) {
        return maskedColumns.contains(normalize(columnName));
    }

    private static String normalize(String identifier) {
        return identifier.trim().toUpperCase();
    }
}
```

**Fields**:
- `allowedSchemas` — schemas eligible for exposure (FR-021). Empty/missing
  ⇒ no schema is exposed (fail-closed default, spec Assumptions).
- `deniedTables` — fully-qualified `SCHEMA.TABLE` entries that are never
  exposed even if their schema is allowed (FR-022); a denied table always
  wins over an allowed schema (Edge Case: conflicting rules — deny takes
  precedence).
- `maskedColumns` — column names (matched case-insensitively, consistent
  with Oracle's unquoted-identifier behavior) whose values are replaced by
  the masking stage (FR-019).

**Validation rules / invariants**:
- Identifier comparisons are case-insensitive and whitespace-trimmed,
  matching "standard Oracle case-insensitive identifier behavior" (spec
  Assumptions) — this is why normalization is centralized inside the policy
  rather than duplicated at each call site (constitution Principle XV: avoid
  duplicated validation logic).
- `isTableDenied` is checked independently of, and after, `isSchemaAllowed`
  — a table can be rejected by either rule; both MUST be evaluated for
  every table reference before it is considered authorized (FR-010, FR-023
  fail-closed).

---

## 10. `QueryAuditEvent`

One audit entry per tool invocation (spec Key Entity: Audit Record),
produced by the application layer and handed to `AuditPort` — the port
decides where it is stored (initially: structured log line).

```java
public record QueryAuditEvent(
    Instant timestamp,
    String tool,
    boolean allowed,
    String queryHash,
    long executionTimeMillis,
    int rowCount,
    boolean success,
    String errorType
) {}
```

**Fields**:
- `timestamp` — when the invocation completed.
- `tool` — one of `list_tables`, `describe_table`, `find_columns`,
  `execute_query`.
- `allowed` — whether the operation was permitted to proceed past
  validation/authorization (`false` for any rejected request — FR-027).
- `queryHash` — a derived identifier (e.g. SHA-256 of the normalized SQL)
  used to correlate audit entries without exposing SQL text (FR-029); `null`
  for tools that carry no SQL (`list_tables`, `describe_table`,
  `find_columns` may still populate a hash of their input parameters, or
  leave this `null` — decided at implementation time, not a v1 requirement
  to hash non-SQL inputs).
- `executionTimeMillis` — duration of the invocation.
- `rowCount` — rows returned (`0` for non-query tools or rejected calls).
- `success` — whether the invocation completed without error (independent
  of `allowed` — an allowed query can still fail with a database error).
- `errorType` — one of the FR-024 error categories, or `null` on success.

**Validation rules**:
- MUST NOT contain sensitive column values or full SQL text (FR-028,
  FR-029) — enforced by construction: this record has no field capable of
  holding either.

---

## Relationships

```text
Query ──validated by──> AccessPolicy ──(authorized)──> QueryExecutionPort
                                                              │
                                                              ▼
                                                    QueryResult (columns, rows, metadata)
                                                              │
                                                    (rows pass through masking,
                                                     driven by AccessPolicy.maskedColumns)
                                                              │
                                                              ▼
                                                     QueryAuditEvent (derived from
                                                     the invocation, not from QueryResult
                                                     row contents)

TableInfo, TableMetadata, ColumnMetadata ──filtered by──> AccessPolicy
```

No entity in this model has a persisted identity or lifecycle beyond a
single tool invocation — there is no create/update/delete state machine;
every record here is a value produced fresh per request (consistent with
"Use immutable structures where possible," plan Section 4).
