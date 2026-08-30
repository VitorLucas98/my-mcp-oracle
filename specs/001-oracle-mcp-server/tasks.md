---

description: "Task list for Oracle MCP Server implementation"
---

# Tasks: Oracle MCP Server

**Input**: Design documents from `/specs/001-oracle-mcp-server/`

**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/](./contracts/)

**Tests**: Included and REQUIRED — constitution Principle X ("Segurança Orientada a Testes") mandates a minimum security test matrix before any SQL-executing functionality is considered done, and spec Success Criteria SC-002–SC-008 are explicitly verified "across the automated test suite."

**Base package**: `com.vdev.mcp_oracle` (existing scaffold — `pom.xml`, `McpOracleApplication.java`). All paths below are rooted at `src/main/java/com/vdev/mcp_oracle/` and `src/test/java/com/vdev/mcp_oracle/` unless otherwise noted.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Maps the task to a spec.md user story (US1–US6)
- Every task names an exact file path

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Get the Maven project ready to hold the hexagonal package structure and external configuration described in plan.md.

- [X] T001 Add core dependencies to `pom.xml`: `spring-ai-starter-mcp-server`, `spring-boot-starter-jdbc`, `com.oracle.database.jdbc:ojdbc11` (23.x), `net.sf.jsqlparser:jsqlparser:4.9`, `spring-boot-starter-actuator`; add test-scope `org.testcontainers:junit-jupiter` and `org.testcontainers:oracle-free` (research.md §1–§5)
- [X] T002 [P] Create the Hexagonal package skeleton under `src/main/java/com/vdev/mcp_oracle/`: `domain/model/`, `domain/policy/`, `domain/exception/`, `application/port/in/`, `application/port/out/`, `application/service/`, `adapter/in/mcp/tool/`, `adapter/in/mcp/contract/`, `adapter/out/oracle/query/`, `adapter/out/oracle/metadata/`, `adapter/out/oracle/mapping/`, `infrastructure/config/`, `infrastructure/security/`, `infrastructure/observability/`, `infrastructure/exception/` (plan.md Project Structure)
- [X] T003 [P] Create `.env.example` at repository root documenting `ORACLE_URL`, `ORACLE_USERNAME`, `ORACLE_PASSWORD`, and the security-policy variables from quickstart.md §1 (`allowed-schemas`, `denied-tables`, `max-sql-length`, `max-rows`, `timeout-seconds`) — no real values, per constitution Principle XIV (FR-033, FR-034)
- [X] T004 Configure base `src/main/resources/application.yaml`: `spring.application.name`, `spring.ai.mcp.server` (stdio, `SYNC` type — research.md §2), `spring.threads.virtual.enabled: true` (research.md §8), `spring.datasource.url/username/password` bound to `ORACLE_*` env vars, `management.endpoints.web.exposure.include: health,metrics`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Domain models, access-control policy, configuration, audit, and error translation shared by every tool. No user story may start before this phase is complete.

**⚠️ CRITICAL**: All four MCP tools depend on `AccessPolicy`, the audit port, and the error-translation layer built here.

- [X] T005 [P] Create domain records `TableInfo`, `ColumnMetadata`, `TableMetadata` in `domain/model/` (data-model.md §6–8) — zero framework imports
- [X] T006 [P] Create domain records `Query`, `QueryColumn`, `QueryRow`, `QueryExecutionMetadata`, `QueryResult` in `domain/model/` (data-model.md §1–5), including `QueryRow`'s CLOB/BLOB-safe serialization contract as documented field comments
- [X] T007 [P] Create `QueryAuditEvent` record in `domain/model/QueryAuditEvent.java` (data-model.md §10) — no field capable of holding sensitive values or full SQL text (FR-028, FR-029)
- [X] T008 [P] Create domain exceptions `InvalidSqlException`, `UnauthorizedSchemaException`, `UnauthorizedTableException`, `QueryLimitExceededException`, `QueryTimeoutException`, `OracleQueryException`, `InvalidToolInputException`, `UnsupportedSqlCommandException` in `domain/exception/` (constitution Principle XVI)
- [X] T009 Create `AccessPolicy` domain policy record with `isSchemaAllowed`, `isTableDenied`, `isColumnMasked`, and identifier `normalize` in `domain/policy/AccessPolicy.java` (data-model.md §9)
- [X] T010 [P] Unit test `AccessPolicy` in `test/.../domain/policy/AccessPolicyTest.java`: case-insensitive matching, deny-over-allow precedence, empty/missing `allowedSchemas` fails closed (spec Assumptions)
- [X] T011 Create `OracleSecurityProperties` (`@ConfigurationProperties(prefix = "oracle.security")`) binding `allowed-schemas`, `denied-tables`, `masked-columns`, `max-sql-length`, `max-rows`, `timeout-seconds` in `infrastructure/config/OracleSecurityProperties.java`, defaulting to empty `allowed-schemas` (fail-closed, FR-021–FR-023)
- [X] T012 Create `AccessPolicyProvider` out port in `application/port/out/AccessPolicyProvider.java` plus its Spring implementation building `AccessPolicy` from `OracleSecurityProperties` in `infrastructure/config/ConfiguredAccessPolicyProvider.java`
- [X] T013 Configure the Oracle `DataSource` + HikariCP pool (`infrastructure/config/DataSourceConfig.java` and `application.yaml` `spring.datasource.hikari.*`), reading `ORACLE_URL`/`ORACLE_USERNAME`/`ORACLE_PASSWORD`, with configurable pool size/timeout (FR-035)
- [X] T014 [P] Create `AuditPort` out port in `application/port/out/AuditPort.java`
- [X] T015 [P] Implement `LoggingAuditAdapter` (structured SLF4J log line per `QueryAuditEvent`) implementing `AuditPort` in `infrastructure/observability/LoggingAuditAdapter.java` (FR-027)
- [X] T016 [P] Implement `ErrorCode` enum + `ExceptionToErrorMapper` translating each domain exception (and the `NOT_FOUND` outcome) to the `{errorCode, message}` shape in `infrastructure/exception/ExceptionToErrorMapper.java` (contracts/errors.md)
- [X] T017 [P] Unit test `ExceptionToErrorMapper` in `test/.../infrastructure/exception/ExceptionToErrorMapperTest.java` verifying no stack trace, Oracle error text, or connection detail ever appears in a mapped message (FR-025, FR-026)

**Checkpoint**: Foundation ready — user story implementation can now begin.

---

## Phase 3: User Story 1 - List Available Tables (Priority: P1) 🎯 MVP

**Goal**: Return schema-qualified table names, restricted to allowed schemas and excluding denied tables.

**Independent Test**: Invoke `list_tables` with no parameters against a database configured with known allowed schemas and blocked tables; verify only authorized, non-blocked tables are returned.

### Tests for User Story 1

- [x] T018 [P] [US1] Unit test `ListTablesServiceTest` (mocked `MetadataPort` + `AccessPolicyProvider`) in `test/.../application/service/ListTablesServiceTest.java`: only allowed-schema tables returned, denied table excluded, empty `allowedSchemas` ⇒ empty result (spec Acceptance Scenarios US1.1–US1.3)

### Implementation for User Story 1

- [x] T019 [US1] Define `MetadataPort` out port with `findTables(Set<String> allowedSchemas)` in `application/port/out/MetadataPort.java`
- [x] T020 [US1] Define `ListTablesUseCase` in port in `application/port/in/ListTablesUseCase.java`
- [x] T021 [US1] Implement `ListTablesService` in `application/service/ListTablesService.java`: calls `MetadataPort`, filters through `AccessPolicy` (allowed schema + not denied), emits an `AuditPort` event (depends on T019, T020)
- [x] T022 [US1] Implement `OracleMetadataAdapter.findTables()` in `adapter/out/oracle/metadata/OracleMetadataAdapter.java` querying `ALL_TABLES` scoped to allowed schemas via `JdbcTemplate`, translating `SQLException` → `OracleQueryException`
- [x] T023 [US1] Implement `ListTablesTool` (`@Tool`) in `adapter/in/mcp/tool/ListTablesTool.java` and `ListTablesResponse` record in `adapter/in/mcp/contract/ListTablesResponse.java` (contracts/list_tables.md), using `ExceptionToErrorMapper` for `DATABASE_ERROR`
- [x] T024 [US1] Integration test `OracleMetadataAdapterListTablesIT` (Testcontainers `oracle-free`) in `test/.../adapter/out/oracle/metadata/OracleMetadataAdapterListTablesIT.java` verifying only authorized, non-blocked tables are returned end-to-end

**Checkpoint**: `list_tables` is independently functional and testable — MVP deliverable.

---

## Phase 4: User Story 2 - Inspect Table Structure (Priority: P1)

**Goal**: Return column name/type/size/nullability/ordinal position for an authorized table, resolving an unqualified name across allowed schemas.

**Independent Test**: Request the structure of a known authorized table and verify the returned column metadata; request a blocked or nonexistent table and verify a safe rejection.

### Tests for User Story 2

- [X] T025 [P] [US2] Unit test `DescribeTableServiceTest` in `test/.../application/service/DescribeTableServiceTest.java`: authorized table returns columns ordered by `ordinalPosition`; unqualified name resolved across allowed schemas; zero authorized matches → `NOT_FOUND`; more than one authorized match → `INVALID_INPUT` (disambiguate); denied/unauthorized table → `UNAUTHORIZED_*`; blank `table` → `INVALID_INPUT` (spec Acceptance Scenarios US2.1–US2.4; contracts/describe_table.md Resolution rules)

### Implementation for User Story 2

- [X] T026 [US2] Extend `MetadataPort` with `describeTable(schema, table)` and `findSchemasContaining(table)` in `application/port/out/MetadataPort.java`
- [X] T027 [US2] Define `DescribeTableUseCase` in `application/port/in/DescribeTableUseCase.java`
- [X] T028 [US2] Implement `DescribeTableService` in `application/service/DescribeTableService.java` applying the schema-resolution rules (contracts/describe_table.md) plus `AccessPolicy` checks and `AuditPort` emission (depends on T026, T027)
- [X] T029 [US2] Extend `OracleMetadataAdapter` with `describeTable()` (`ALL_TAB_COLUMNS` ordered by `column_id`) and `findSchemasContaining()` (`ALL_TABLES` existence check) in `adapter/out/oracle/metadata/OracleMetadataAdapter.java`
- [x] T030 [US2] Implement `DescribeTableTool` + `DescribeTableRequest`/`DescribeTableResponse` records in `adapter/in/mcp/tool/DescribeTableTool.java` and `adapter/in/mcp/contract/` (contracts/describe_table.md)
- [x] T031 [US2] Integration test `OracleMetadataAdapterDescribeTableIT` (Testcontainers) in `test/.../adapter/out/oracle/metadata/OracleMetadataAdapterDescribeTableIT.java`: authorized table, ambiguous unqualified name, nonexistent table, denied table

**Checkpoint**: US1 + US2 both independently functional.

---

## Phase 5: User Story 3 - Execute Read-Only Queries Safely (Priority: P1)

**Goal**: Execute a single validated `SELECT` and return structured columns/rows/row count, rejecting every write/DDL/PL-SQL/administrative/multi-statement request before it reaches the database.

**Independent Test**: Submit a valid `SELECT` and verify structured results; submit write/DDL/administrative/multi-statement SQL and verify rejection before database contact.

### Tests for User Story 3

- [X] T032 [P] [US3] Unit test `SqlValidatorTest` in `test/.../infrastructure/security/SqlValidatorTest.java`: accepts `SELECT` (with `JOIN`, subquery, `WHERE`, `ORDER BY`); rejects `INSERT`, `UPDATE`, `DELETE`, `MERGE`, `DROP`, `ALTER`, `TRUNCATE`, `CREATE`, `GRANT`, `REVOKE`, `COMMIT`, `ROLLBACK`, `EXECUTE`, `CALL`, any PL/SQL block, `SELECT ... FOR UPDATE`, and multi-statement input (constitution Principle X test matrix; spec Acceptance Scenarios US3.2–US3.3)
- [X] T033 [P] [US3] Unit test `ExecuteQueryServiceTest` (mocked `SqlValidator`, `QueryExecutionPort`, `AccessPolicyProvider`, `AuditPort`) in `test/.../application/service/ExecuteQueryServiceTest.java` verifying the 8-stage pipeline (contracts/execute_query.md) short-circuits at the first failing stage and no rejected command ever reaches `QueryExecutionPort`

### Implementation for User Story 3

- [X] T034 [US3] Implement `SqlValidator` (JSqlParser 4.9) in `infrastructure/security/SqlValidator.java`: single-statement check, `SELECT`-only statement-type check (rejecting `FOR UPDATE`), `TablesNamesFinder`-based table extraction — throws `InvalidSqlException` / `UnsupportedSqlCommandException` (FR-007–FR-009; research.md §3)
- [X] T035 [US3] Define `QueryExecutionPort` out port in `application/port/out/QueryExecutionPort.java`
- [X] T036 [US3] Define `ExecuteQueryUseCase` in `application/port/in/ExecuteQueryUseCase.java`
- [X] T037 [US3] Implement `ExecuteQueryService` in `application/service/ExecuteQueryService.java` executing the normative pipeline (length check → parse → statement-type → schema/table authorization → execute → map + mask → audit — always, even on rejection) (depends on T009, T011, T034, T035, T036)
- [X] T038 [US3] Implement `OracleQueryAdapter` in `adapter/out/oracle/query/OracleQueryAdapter.java` implementing `QueryExecutionPort` via JDBC: `setMaxRows(maxRows + 1)` to detect truncation, `setQueryTimeout(timeoutSeconds)`, translating `SQLTimeoutException` → `QueryTimeoutException` and other `SQLException` → `OracleQueryException` (research.md §6–7)
- [X] T039 [US3] Implement `QueryResultMapper` in `adapter/out/oracle/mapping/QueryResultMapper.java` mapping JDBC `ResultSet` → `QueryColumn`/`QueryRow` for `VARCHAR`/`CHAR`/`NUMBER`/`DATE`/`TIMESTAMP`/`TIMESTAMP WITH TIME ZONE`/`NULL`, plus the CLOB (inline-with-truncation-marker) and BLOB (size-marker) safe-serialization strategy from data-model.md §3 (FR-017, FR-018)
- [X] T040 [US3] Apply the masking stage inside `ExecuteQueryService`/`QueryResultMapper`: replace `AccessPolicy`-masked column values with the fixed placeholder before a `QueryRow` is finalized (FR-019)
- [X] T041 [US3] Implement `ExecuteQueryTool` + `ExecuteQueryRequest`/`ExecuteQueryResponse` records in `adapter/in/mcp/tool/ExecuteQueryTool.java` and `adapter/in/mcp/contract/`, ensuring `UNSUPPORTED_SQL_COMMAND` responses state the command was received but never executed (constitution Principle XVI)
- [X] T042 [US3] Integration test `OracleQueryAdapterIT` (Testcontainers) in `test/.../adapter/out/oracle/query/OracleQueryAdapterIT.java`: valid `SELECT` returns structured rows; result exceeding `max-rows` is truncated with `resultLimited=true`; a deliberately slow query triggers `QueryTimeoutException`

**Checkpoint**: US1 + US2 + US3 functional — the core discovery-and-query workflow is complete.

---

## Phase 6: User Story 4 - Find Tables Containing a Specific Column (Priority: P2)

**Goal**: Return every authorized table containing a given column name, case-insensitively.

**Independent Test**: Search for a column known to exist in multiple authorized tables and one blocked table; verify only authorized matches are returned.

### Tests for User Story 4

- [X] T043 [P] [US4] Unit test `FindColumnsServiceTest` in `test/.../application/service/FindColumnsServiceTest.java`: column present in several authorized tables returns all of them; column only in a blocked table returns no match; case-insensitive search matches consistently (spec Acceptance Scenarios US4.1–US4.3)

### Implementation for User Story 4

- [X] T044 [US4] Extend `MetadataPort` with `findTablesByColumn(columnName)` in `application/port/out/MetadataPort.java`
- [X] T045 [US4] Define `FindColumnsUseCase` in `application/port/in/FindColumnsUseCase.java`
- [X] T046 [US4] Implement `FindColumnsService` in `application/service/FindColumnsService.java` applying `AccessPolicy` filtering and `AuditPort` emission (depends on T044, T045)
- [X] T047 [US4] Extend `OracleMetadataAdapter` with `findTablesByColumn()` querying `ALL_TAB_COLUMNS WHERE UPPER(column_name) = UPPER(?)` in `adapter/out/oracle/metadata/OracleMetadataAdapter.java`
- [X] T048 [US4] Implement `FindColumnsTool` + `FindColumnsRequest`/`FindColumnsResponse` records in `adapter/in/mcp/tool/FindColumnsTool.java` and `adapter/in/mcp/contract/` (contracts/find_columns.md)
- [X] T049 [US4] Integration test `OracleMetadataAdapterFindColumnsIT` (Testcontainers) in `test/.../adapter/out/oracle/metadata/OracleMetadataAdapterFindColumnsIT.java`: multi-table match, blocked-table exclusion, case-insensitivity

**Checkpoint**: US1 + US2 + US3 + US4 functional.

---

## Phase 7: User Story 5 - Restrict Access to Authorized Schemas and Tables (Priority: P2)

**Goal**: Prove that access-control enforcement is centralized and structural — not bypassable through crafted tool parameters — across all four tools.

**Independent Test**: Configure allowed schemas and denied tables, then verify through each tool that unauthorized objects are never returned or queryable, regardless of how the request is phrased.

### Tests for User Story 5

- [X] T052 [P] [US5] Unit test `IdentifierValidatorTest` in `test/.../infrastructure/security/IdentifierValidatorTest.java`: injection-style inputs (e.g. `"CUSTOMERS; DROP TABLE X"`, quoted/escaped strings) rejected structurally; valid identifiers accepted case-insensitively (spec Acceptance Scenario US5.3)
- [X] T053 [US5] Cross-tool test `AccessPolicyEnforcementTest` in `test/.../application/AccessPolicyEnforcementTest.java` verifying, for each of `list_tables`/`describe_table`/`find_columns`/`execute_query`: unauthorized-schema rejection, denied-table rejection (including deny-over-allow precedence when a table's schema is allowed but the table itself is denied), and fail-closed behavior when `allowedSchemas` is empty (spec Acceptance Scenarios US5.1–US5.2; Edge Case: conflicting rules)

### Implementation for User Story 5

- [X] T050 [P] [US5] Implement `IdentifierValidator` in `infrastructure/security/IdentifierValidator.java` enforcing Oracle unquoted-identifier syntax (letters/digits/`_`/`$`/`#`, starts with a letter, ≤128 chars) for schema/table/column tool parameters, throwing `InvalidToolInputException` on structural violations (FR-011)
- [X] T051 [US5] Wire `IdentifierValidator` into `DescribeTableService` and `FindColumnsService` input handling, rejecting malformed identifiers as `INVALID_INPUT` before any `AccessPolicy`/database access (depends on T050, T028, T046)

**Checkpoint**: Authorization enforcement is independently verified as centralized and structural across all four tools.

---

## Phase 8: User Story 6 - Protect Sensitive Data and Operate Within Resource Limits (Priority: P3)

**Goal**: Prove masking, resource limits, safe error handling, and audit logging hold across the whole system — the hardening layer for production use.

**Independent Test**: Configure a masked column and verify it never appears unmasked; submit SQL longer than the configured maximum and verify rejection; execute a query exceeding the configured row/timeout limits and verify safe enforcement.

### Tests for User Story 6

- [X] T054 [P] [US6] Unit test `MaskingTest` in `test/.../infrastructure/security/MaskingTest.java` verifying a configured masked column never returns its original value through `QueryResultMapper`/`ExecuteQueryService` output (spec Acceptance Scenario US6.1)
- [X] T055 [P] [US6] Unit test `ResourceLimitsTest` in `test/.../application/service/ResourceLimitsTest.java`: SQL longer than `max-sql-length` rejected with `QUERY_LIMIT_EXCEEDED` before parsing; a result set exceeding `max-rows` returns exactly `max-rows` rows with `resultLimited=true` (spec Acceptance Scenarios US6.2–US6.3)
- [X] T056 [US6] Integration test `QueryTimeoutIT` (Testcontainers) in `test/.../adapter/out/oracle/query/QueryTimeoutIT.java`: a query exceeding the configured `timeout-seconds` is stopped and returns `QUERY_TIMEOUT`, not a hang or crash (spec Acceptance Scenario US6.4)
- [X] T057 [P] [US6] Unit test `ErrorSafetyTest` in `test/.../infrastructure/exception/ErrorSafetyTest.java` verifying no client-facing response (success or error), across all four tool contracts, ever contains credentials, connection strings, or stack traces (SC-005; spec Acceptance Scenario US6.5)
- [X] T058 [US6] Unit test `AuditContentTest` in `test/.../application/service/AuditContentTest.java` verifying every allowed and blocked invocation of each tool produces a `QueryAuditEvent` with the required fields, using `queryHash` instead of full SQL text and never containing sensitive column values (FR-027–FR-029; spec Acceptance Scenario US6.6)

### Implementation for User Story 6

- [X] T059 [US6] Introduce a `MaskingStrategy` extension point (interface + default `FixedPlaceholderMaskingStrategy`) in `domain/policy/MaskingStrategy.java`, replacing the inline masking check from T040, satisfying FR-020's extensibility requirement without redesigning the pipeline
- [X] T060 [P] [US6] Document the masking/resource-limit configuration example (`masked-columns`, `max-sql-length`, `max-rows`, `timeout-seconds`) with inline comments in `src/main/resources/application.yaml`, matching quickstart.md §1

**Checkpoint**: All six user stories are independently functional and the system is hardened for production use.

---

## Phase 9: Polish & Cross-Cutting Concerns

**Purpose**: Observability, containerization, and documentation deliverables that span every user story (FR-030–FR-032, FR-037; constitution Principles IX, XVIII, XIX).

- [X] T061 [P] Implement a custom Oracle `HealthIndicator` layered on Actuator's `db` health contributor in `infrastructure/observability/OracleHealthIndicator.java`, exposed at `/actuator/health` (FR-031)
- [X] T062 [P] Wire Micrometer `Counter`/`Timer` meters — `mcp.tool.invocations`, `query.executions`, `query.rejections`, `query.errors`, `query.timeouts`, `query.execution.time`, `query.rows.returned` — instrumented around each application service in `infrastructure/observability/` (FR-032; research.md §9)
- [X] T063 [P] Create `Dockerfile` at repository root (multi-stage Maven build → JRE 21 runtime image), accepting all configuration via environment variables only (FR-037)
- [X] T064 [P] Create `docker-compose.yml` at repository root wiring the application container's environment variables (and, optionally, a local `gvenzl/oracle-free` container for manual end-to-end testing)
- [X] T065 [P] Write `README.md` covering architecture (with Mermaid diagrams), the four MCP tools, the security model, SQL validation strategy, Oracle configuration, environment variables, local run, Docker run, testing, MCP client configuration, and known limitations (constitution Principle XVIII)
- [ ] T066 Execute the full [quickstart.md](./quickstart.md) walkthrough (steps 1–7) end-to-end, confirming SC-001 through SC-007 — **not run**: requires a live Oracle instance and a connected MCP client, unavailable in this sandbox; run manually.
- [ ] T067 Run `./mvnw clean verify` and confirm the complete automated test suite (unit + Testcontainers integration) passes with no manual intervention (SC-008) — unit suite (148 tests) verified green here; the Testcontainers-backed `*IT` suite could not run (no Docker in this sandbox). Added the missing `maven-failsafe-plugin` binding so `*IT` tests now actually execute during `verify` (previously silently never ran) — re-run `./mvnw clean verify` with Docker available to confirm.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — start immediately.
- **Foundational (Phase 2)**: Depends on Setup — BLOCKS every user story (domain models, `AccessPolicy`, audit, error translation are shared by all four tools).
- **User Stories (Phase 3–8)**: All depend on Foundational completion.
  - US1, US2, US3, US4 are mutually independent and may proceed in parallel once Foundational is done, though US1→US2→US3→US4 is the natural priority order (P1, P1, P1, P2).
  - **US5** depends on US2 and US4 being implemented (T051 wires `IdentifierValidator` into `DescribeTableService`/`FindColumnsService`) — sequence it after Phase 4 and Phase 6.
  - **US6** depends on US3's masking/limit mechanics existing (T040, T037, T038) — sequence it after Phase 5.
- **Polish (Phase 9)**: Depends on all six user stories being complete.

### User Story Dependencies

- **US1 (P1)**: Foundational only. No dependency on other stories. MVP.
- **US2 (P1)**: Foundational only. Independently testable.
- **US3 (P1)**: Foundational only. Independently testable; the highest-risk tool.
- **US4 (P2)**: Foundational only. Independently testable.
- **US5 (P2)**: Foundational + US2 + US4 (extends their services with identifier validation).
- **US6 (P3)**: Foundational + US3 (hardens its masking/limit/error/audit mechanics).

### Parallel Opportunities

- All `[P]` tasks within Phase 1 and Phase 2 can run in parallel (distinct files).
- US1, US2, US3, US4 can be staffed and built in parallel once Phase 2 is complete, since each owns its own use case/service/adapter method/tool files (only `MetadataPort` and `OracleMetadataAdapter` are shared touch-points — coordinate additions to those two files across US1/US2/US4).
- Within each story, all `[P]`-marked test tasks can run in parallel with each other.

---

## Parallel Example: User Story 1

```bash
# Phase 3 tests (only one test task for US1 — no parallel test batch)
Task: "Unit test ListTablesServiceTest in test/.../application/service/ListTablesServiceTest.java"

# Phase 2 foundational records that unblock US1 can be built in parallel:
Task: "Create domain records TableInfo, ColumnMetadata, TableMetadata in domain/model/"
Task: "Create QueryAuditEvent record in domain/model/QueryAuditEvent.java"
Task: "Create domain exceptions in domain/exception/"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup.
2. Complete Phase 2: Foundational (blocks everything).
3. Complete Phase 3: US1 (`list_tables`).
4. **STOP and VALIDATE**: run T024's integration test and manually exercise `list_tables` via an MCP client (quickstart.md §5a).
5. Demo if ready — this is the smallest slice that delivers standalone value (spec "Why this priority").

### Incremental Delivery

1. Setup + Foundational → foundation ready.
2. US1 → validate independently → demo (MVP).
3. US2 → validate independently → demo (table structure discovery complete).
4. US3 → validate independently → demo (core value proposition: safe query execution).
5. US4 → validate independently → demo (column-based discovery).
6. US5 → validate independently → demo (authorization hardening proven across all tools).
7. US6 → validate independently → demo (masking, limits, error safety, audit hardened).
8. Phase 9 → observability, Docker, documentation → SC-001–SC-008 fully satisfied.

### Parallel Team Strategy

With multiple developers, after Foundational completes:
- Developer A: US1 → US5 (extends US2/US4, so pairs naturally with metadata-tool work)
- Developer B: US2
- Developer C: US3 → US6 (extends US3's pipeline)
- Developer D: US4

---

## Notes

- `[P]` tasks touch different files with no unmet dependency.
- `[Story]` labels trace every implementation task back to its spec.md user story.
- `MetadataPort` and `OracleMetadataAdapter` are extended incrementally by US1, US2, and US4 — this is expected (constitution Principle XX: incremental development) and does not violate tool-contract stability (constitution Principle XVII), since the *MCP-facing* contracts (contracts/*.md) are defined once per tool and don't change shape as the port grows.
- No task lets an MCP tool touch JDBC or SQL directly — every tool method in `adapter/in/mcp/tool/` calls into an application-layer use case (constitution Principle IV).
- Verify each `[P]`-marked or story-scoped test fails before writing the corresponding implementation.
- Commit after each task or logical group; stop at any checkpoint to validate a story independently before moving to the next priority.
