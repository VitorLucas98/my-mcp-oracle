# Research: Oracle MCP Server

**Date**: 2026-08-27 | **Feature**: [spec.md](./spec.md)

Purpose: resolve every technology choice needed before Phase 1 design, per the
Technical Context supplied by the project owner and the constraints in the
project constitution (Java 21, Hexagonal Architecture, read-only Oracle
access, structural SQL validation, defense in depth).

---

## 1. Spring Boot / Spring AI version alignment

**Decision**: Spring Boot 4.1.x (already pinned in `pom.xml` as
`spring-boot-starter-parent:4.1.1`) paired with **Spring AI 2.0.0**.

**Rationale**: Spring AI 2.0.0 is the release line built against Spring
Framework 7 / Spring Boot 4, confirmed by its published reference
documentation (`docs.spring.io/spring-ai/docs/2.0.0/...`). Using the matching
major line avoids classpath conflicts between Spring AI's autoconfiguration
and Spring Boot 4's autoconfiguration model. The existing scaffold already
targets Spring Boot 4.1.1, so Spring AI 2.0.0 is the only version line that
is guaranteed compatible without downgrading the bootstrap.

**Alternatives considered**:
- Spring AI 1.0.x / 1.1.x — these target Spring Boot 3.x. Would require
  downgrading the already-scaffolded `spring-boot-starter-parent` from 4.1.1
  to a 3.x release, contradicting the existing project scaffold and the
  plan's instruction not to arbitrarily pick incompatible versions.

---

## 2. MCP transport (Spring AI MCP Server autoconfiguration)

**Decision**: Use the **stdio synchronous MCP server** autoconfiguration
(`spring-ai-starter-mcp-server`, backed by
`org.springframework.ai.mcp.server.common.autoconfigure.McpServerAutoConfiguration`
and its `mcpSyncServer` bean, `spring.ai.mcp.server.type=SYNC` — the
default). Tools are exposed with `@Tool`-annotated methods on Spring beans,
converted to `SyncToolSpecification`s via `McpToolUtils`.

**Rationale**: Primary MCP clients named in the spec (Claude Desktop, Claude
Code) launch MCP servers as a local subprocess over stdio. The synchronous
server type keeps the tool-invocation model simple and matches the
request/response nature of `list_tables` / `describe_table` / `find_columns`
/ `execute_query` — none of these are streaming operations.

**Alternatives considered**:
- `spring-ai-starter-mcp-server-webmvc` (HTTP + SSE/streamable transport via
  `WebMvcStreamableServerTransportProvider`) — valid for remote/networked MCP
  clients, but adds an HTTP server surface not required by the spec's
  Assumptions (transport-level access is established outside this system).
  Documented as a future extension point (Section 38 of the plan), not
  implemented in v1.
- Async MCP server type — unnecessary; no tool in this feature needs
  reactive/streaming semantics.

---

## 3. SQL validation / parsing library

**Decision**: **JSqlParser 4.9** (`net.sf.jsqlparser:jsqlparser:4.9`).

**Rationale**: JSqlParser produces a real AST (not string matching), has
first-class Oracle dialect support, and directly satisfies every capability
required by Constitution Principle I/VII and FR-007–FR-012:
- `CCJSqlParserUtil.parseStatements(sql)` returns a `Statements` collection —
  parsing more than one statement (semicolon-separated) is how **multiple
  statement detection** (FR-009) is implemented: reject when
  `statements.getStatements().size() != 1`.
- The single parsed `Statement`'s Java type (`Select` vs `Insert`, `Update`,
  `Delete`, `Merge`, `Drop`, `Alter`, `Truncate`, `CreateTable`, etc.) is used
  for **statement-type validation** (FR-008) — an actual class-hierarchy
  check, not a prefix/substring check, satisfying FR-007.
- `TablesNamesFinder` (visitor pattern) walks the parsed `Select` to extract
  every referenced table, including tables inside subqueries, CTEs, and
  joins — the mechanism for **schema/table extraction** (FR-010) feeding the
  authorization step.
- The built-in `Validation` API with `FeaturesAllowed.SELECT` gives a second,
  declarative layer for restricting accepted statement shapes.
- License: LGPL 2.1 / Apache 2.0 dual-licensed — compatible with an
  internal/enterprise server (no copyleft distribution concerns for a
  service that is not redistributed as a library).

**Alternatives considered**:
- Regex / `sql.startsWith("SELECT")` — explicitly forbidden by the plan
  (Section 13) and constitution Principle X; cannot reliably detect
  comments, quoted identifiers, CTEs, or multi-statement payloads.
- Oracle-specific ANTLR grammars — higher maintenance burden, no material
  accuracy gain over JSqlParser's existing Oracle dialect handling for the
  read-only subset this server needs.
- jOOQ's parser — heavier dependency footprint aimed at query *building*;
  JSqlParser is purpose-built for parsing/validating arbitrary incoming SQL.

---

## 4. Oracle JDBC driver

**Decision**: `com.oracle.database.jdbc:ojdbc11` (Java 11+ baseline driver,
compatible with Java 21), latest stable release in the 23.x ("23ai") train
available on Maven Central at implementation time.

**Rationale**: `ojdbc11` is Oracle's supported driver for JDK 11+ runtimes
and is what Spring Boot's `oracle` DataSource auto-detection expects. The
exact patch version should be confirmed against Maven Central immediately
before Phase 3 (Oracle Connectivity) implementation, per the plan's
instruction to verify compatibility rather than hard-pin a version during
planning.

**Alternatives considered**:
- `ojdbc8` — targets JDK 8; unnecessary and less current given Java 21.
- UCP (Universal Connection Pool) — Oracle's own pool; rejected in favor of
  HikariCP per explicit Technical Context and Constitution Principle
  XIII/XIV (Spring Boot's default, well-integrated pool).

---

## 5. Integration test database (Testcontainers)

**Decision**: `org.testcontainers:testcontainers-oracle-free`, using the
`gvenzl/oracle-free` container image (e.g.
`gvenzl/oracle-free:23-slim-faststart`).

**Rationale**: The Oracle Free module is Testcontainers' current, actively
maintained Oracle module (superseding the older `oracle-xe` module for new
projects) and starts faster ("faststart" tag) — important for CI feedback
loops on adapter/integration tests (Constitution Principle X/XI: integration
tests must exercise the real MCP → Use Case → Adapter → Oracle flow when an
Oracle test environment is available).

**Alternatives considered**:
- `testcontainers-oracle-xe` (`gvenzl/oracle-xe:21-slim-faststart`) — still
  supported, functionally similar, but Oracle Free is the newer/recommended
  module for current Oracle Database Free releases.
- A shared/manual Oracle test instance — rejected; violates Constitution
  Principle XI (testability without requiring a live, hand-provisioned
  Oracle database) and Principle XIX (reproducibility from a clean
  environment).

---

## 6. Oracle-compatible row limiting strategy

**Decision**: Enforce the row-limit using **JDBC `Statement`/
`PreparedStatement.setMaxRows(maxRows)`** at the Oracle adapter layer (driver-
level, database-agnostic — Oracle's JDBC driver implements it via an
internal ROWNUM-style restriction), combined with fetching **one extra row**
beyond the configured maximum purely to detect truncation, so the
application can report "result limited" rather than silently returning a
possibly-truncated set as if it were complete.

**Rationale**: The plan (Section 16) explicitly warns against blindly
appending PostgreSQL/MySQL-style `LIMIT` clauses, since Oracle does not
support that syntax pre-12c and rewriting arbitrary parsed SQL to inject
`FETCH FIRST n ROWS ONLY` is fragile against CTEs/`ORDER BY`/set operations.
`setMaxRows` is a standard `java.sql.Statement` method honored by the Oracle
JDBC driver without needing to rewrite the validated SQL text at all — it
composes cleanly with the "adapter must not alter/rewrite the already-
validated query" constraint from plan Section 11.

**Alternatives considered**:
- Rewriting SQL to wrap it as
  `SELECT * FROM (<validated-sql>) WHERE ROWNUM <= :max` — works on all
  Oracle versions but requires re-serializing the parsed AST, and interacts
  poorly with `ORDER BY` semantics at the outer level (Oracle applies
  `ROWNUM` before `ORDER BY` unless wrapped again). Rejected as unnecessary
  complexity given `setMaxRows` already satisfies FR-014 without touching
  the SQL text.
- `FETCH FIRST n ROWS ONLY` injection — same AST-rewriting fragility, and
  only valid on Oracle 12c+; rejected for the same reason.

---

## 7. Query timeout mechanism

**Decision**: `Statement.setQueryTimeout(timeoutSeconds)` (standard JDBC,
honored by the Oracle driver), applied at the point of statement preparation
in the Oracle adapter, immediately before execution.

**Rationale**: This is the JDBC-standard, driver-agnostic timeout mechanism,
applied "as close as possible to the database execution layer" per plan
Section 17. A `SQLTimeoutException` thrown by the driver is caught and
translated to the application-level `QueryTimeoutException` at the adapter
boundary (Constitution Principle XVI).

**Alternatives considered**:
- Application-level `Future`/thread-interrupt timeout wrapping the JDBC
  call — does not reliably cancel the in-flight Oracle server-side
  execution and can leak a running query on the database after the client
  gives up; rejected in favor of the driver-native mechanism.

---

## 8. Virtual threads

**Decision**: Enable `spring.threads.virtual.enabled: true`, while keeping
HikariCP's `maximum-pool-size` as the hard ceiling on concurrent Oracle
connections/queries.

**Rationale**: The workload is I/O-bound (waiting on Oracle), which is the
case virtual threads are designed for (Constitution Principle XII). Virtual
threads reduce platform-thread overhead for concurrent MCP tool invocations,
but — per plan Section 32 and Constitution Principle VIII — they must not be
read as license to raise database concurrency; the connection pool remains
the actual backpressure/concurrency limit regardless of how many virtual
threads are runnable.

**Alternatives considered**:
- Leave virtual threads disabled (platform threads only) — simpler, but
  forgoes a low-risk, architecturally-justified improvement for an I/O-bound
  workload; enabling it costs one config flag and doesn't change the
  concurrency ceiling (Hikari still gates it).

---

## 9. Observability stack

**Decision**: Spring Boot Actuator + Micrometer (already implied by the
Technical Context) with a custom `HealthIndicator` for Oracle reachability
(FR-031) layered on top of the standard `db` health contributor, and
`Counter`/`Timer` Micrometer meters for the metric names listed in plan
Section 24 (`mcp.tool.invocations`, `query.executions`, `query.rejections`,
`query.errors`, `query.timeouts`, `query.execution.time`,
`query.rows.returned`).

**Rationale**: Standard, well-documented Spring Boot/Micrometer integration
— no external research risk; the only project-specific decision is the
metric naming convention, which is already dictated by the plan and encoded
here as fixed vocabulary to avoid drift during implementation.

**Alternatives considered**: N/A — this is a direct application of
already-mandated technology (Actuator, Micrometer), not an open choice.

---

## Summary of resolved unknowns

| Technical Context field | Resolution |
|---|---|
| Language/Version | Java 21 (already in `pom.xml`) |
| Primary Dependencies | Spring Boot 4.1.1, Spring AI 2.0.0 (`spring-ai-starter-mcp-server`), Spring JDBC, HikariCP, `ojdbc11` (23.x), JSqlParser 4.9 |
| Storage | Oracle Database (external, read-only user) — not owned/migrated by this project |
| Testing | JUnit 5, Mockito, AssertJ, Spring Boot Test, `testcontainers-oracle-free` |
| Target Platform | JVM 21 server process (stdio MCP subprocess; containerizable via Docker) |
| Project Type | Single Maven module, hexagonal-architecture backend service |
| Performance Goals | No explicit throughput SLA in spec; bounded by resource-limit requirements (FR-013–FR-016) rather than a raw req/s target |
| Constraints | Read-only only (FR-006–FR-012), configurable max SQL length / max rows / timeout (FR-013–FR-015), fail-closed authorization (FR-023) |
| Scale/Scope | Single Oracle instance per deployment (per spec Assumptions), 4 MCP tools |

No `NEEDS CLARIFICATION` markers remain.
