# Implementation Plan: Oracle MCP Server

**Branch**: `001-oracle-mcp-server` | **Date**: 2026-08-27 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-oracle-mcp-server/spec.md`

**Note**: This template is filled in by the `/speckit-plan` command. See `.specify/templates/plan-template.md` for the execution workflow.

## Summary

Expose a Spring AI–based MCP server, over stdio, that lets AI clients
(Claude Desktop, Claude Code) discover Oracle database structure and run
governed, read-only `SELECT` queries through four tools —
`list_tables`, `describe_table`, `find_columns`, `execute_query` — without
ever granting the client direct database credentials. Read-only-ness and
authorization are enforced through a dedicated SQL validation/authorization
pipeline (structural parsing via JSqlParser, not string matching) sitting
strictly inside a Hexagonal Architecture application core, backed by an
Oracle adapter (Spring JDBC + HikariCP + `ojdbc11`) that is itself
constrained by a database-level read-only user (defense in depth). Resource
limits (SQL length, row count, timeout), sensitive-column masking, safe
error translation, structured audit logging, and Actuator/Micrometer
observability are cross-cutting requirements layered onto that same
pipeline. See [research.md](./research.md) for the resolved technology
choices behind each of these decisions.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 4.1.1, Spring AI 2.0.0
(`spring-ai-starter-mcp-server`, stdio/sync MCP transport), Spring JDBC,
HikariCP, Oracle JDBC (`com.oracle.database.jdbc:ojdbc11`, 23.x), JSqlParser
4.9 (SQL structural validation), Spring Boot Actuator, Micrometer,
SLF4J/Logback. See [research.md](./research.md) for version-selection
rationale.

**Storage**: Oracle Database (external, single instance per deployment per
spec Assumptions) — accessed read-only through a dedicated, minimally-
privileged Oracle user; this project owns no schema/migrations of its own.

**Testing**: JUnit 5, Mockito, AssertJ, Spring Boot Test,
`testcontainers-oracle-free` for adapter/integration tests that require a
real Oracle instance (research.md §5).

**Target Platform**: JVM 21 server process, launched as a local stdio
subprocess by an MCP client; also packaged as a Docker image for
containerized deployment (configuration via environment variables only).

**Project Type**: Single Maven module, Hexagonal-Architecture backend
service (no separate frontend — MCP tool calls are the only external
interface).

**Performance Goals**: No explicit throughput SLA specified; the system is
optimized for *bounded, predictable* resource usage per query (configurable
max SQL length / max rows / timeout) rather than a raw requests/sec target.
Virtual threads (`spring.threads.virtual.enabled: true`) are enabled for the
I/O-bound Oracle-call workload, with HikariCP's `maximum-pool-size` as the
actual concurrency ceiling (research.md §8).

**Constraints**: Strictly read-only (constitution Principle III; FR-006–
FR-012); every query bounded by configurable max SQL length, max rows, and
timeout (FR-013–FR-016); authorization is fail-closed when it cannot be
conclusively determined (FR-023); no credentials or stack traces may ever
reach a client response (FR-025, FR-026, FR-034); domain/application layers
must remain testable without a live Oracle connection (FR-038, constitution
Principle XI).

**Scale/Scope**: Single Oracle instance per deployment; 4 MCP tools; no
multi-tenancy, authentication, or RBAC in this version (spec Assumptions;
plan Section 38 lists these as future extensibility targets only).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

The constitution (`.specify/memory/constitution.md`, v1.0.1) was authored
specifically for this feature, so every principle below maps directly onto
a plan/design decision rather than being a generic external constraint.
Status is evaluated against this plan **and** the Phase 1 design artifacts
(data-model.md, contracts/, quickstart.md).

| # | Principle | Status | How this plan satisfies it |
|---|---|---|---|
| I | Segurança em Primeiro Lugar | PASS | Full validation→authorization→limits→execution pipeline (Sections 33–34 below); errors never expose internals ([contracts/errors.md](./contracts/errors.md)); masking is a first-class stage (data-model.md §3 `QueryRow`). |
| II | Arquitetura Hexagonal | PASS | Package structure (Section 3 below) enforces Adapters → Application → Domain; domain models (data-model.md) have zero framework imports. |
| III | Acesso ao Banco de Dados Apenas para Leitura | PASS | `UnsupportedSqlCommandException` path rejects all write/DDL/PL-SQL before execution (contracts/execute_query.md); read-only Oracle user documented as a required deployment step (quickstart.md §Prerequisites). |
| IV | MCP como uma Fronteira de Aplicação | PASS | MCP adapter contracts (contracts/*.md) contain no SQL/JDBC — only translation to/from application input/output. |
| V | Casos de Uso Explícitos | PASS | `ListTablesUseCase`, `DescribeTableUseCase`, `FindColumnsUseCase`, `ExecuteQueryUseCase` are the sole entry points from the MCP adapter (plan Section 5). |
| VI | Isolamento Oracle | PASS | `ALL_TABLES`/`ALL_TAB_COLUMNS`/etc. and `ojdbc11` types are confined to `adapter.out.oracle` (plan Section 3); output ports (`MetadataPort`, `QueryExecutionPort`) speak only domain types. |
| VII | Defesa em Profundidade | PASS | 9-stage pipeline in Section 33 below; no single stage is treated as sufficient (also backed by the Oracle-level read-only user, Principle III). |
| VIII | Consultas Determinísticas e Limitadas | PASS | `setMaxRows` + `setQueryTimeout` at the JDBC layer (research.md §6–7); all limits externalized (Section 20 below). |
| IX | Observabilidade e Auditabilidade | PASS | `QueryAuditEvent` (data-model.md §10) excludes sensitive data/full SQL by construction; metrics vocabulary fixed in research.md §9. |
| X | Segurança Orientada a Testes | PASS (planned) | Test matrix inherited verbatim from plan Section 27 into the Phase 9 testing task set (to be generated by `/speckit-tasks`); not yet code, but explicitly scoped here. |
| XI | Testabilidade | PASS | Unit tests target domain/application layers with zero Oracle dependency; `testcontainers-oracle-free` isolated to adapter/integration tests (research.md §5). |
| XII | Java Moderno | PASS | Records used throughout domain model (data-model.md); Java 21 already pinned in `pom.xml`. |
| XIII | Spring Boot e Spring AI | PASS | Spring AI 2.0.0 selected specifically for Spring Boot 4.1.1 compatibility (research.md §1); framework code confined to adapters/infrastructure packages. |
| XIV | Configuração e Segredos | PASS | `ORACLE_URL`/`ORACLE_USERNAME`/`ORACLE_PASSWORD` via env vars, `.env.example` required (quickstart.md §1); no secrets in this plan or its artifacts. |
| XV | Código Limpo e SOLID | PASS | `AccessPolicy` centralizes normalization/authorization logic once (data-model.md §9) specifically to avoid the duplicated-validation-logic anti-pattern this principle warns against. |
| XVI | Tratamento de Erros | PASS | Exception set matches the constitution's list exactly (contracts/errors.md); rejected-command responses explicitly state "received but never executed." |
| XVII | Estabilidade de Contratos de API e Ferramentas | PASS | contracts/*.md define stable, structured request/response shapes with no `ResultSet`/`Connection`/driver leakage. |
| XVIII | Documentação como Entregável | PASS (planned) | quickstart.md + contracts/ + this plan constitute the initial documentation set; README/architecture docs are explicit Phase 11 deliverables (plan Section 35). |
| XIX | Reprodutibilidade da Infraestrutura | PASS (planned) | quickstart.md's steps 1–7 are exactly "clone → configure → build → test → run → Docker"; Docker/Compose are explicit Phase 10 deliverables. |
| XX | Desenvolvimento Incremental | PASS | This plan's Implementation Sequence (Section 35 below, unchanged from the input) is preserved as-is and will drive `/speckit-tasks` phasing. |

**Result**: No violations. Complexity Tracking table below is empty — no
gate required a justified exception.

## Post-Design Constitution Re-Check

*Re-evaluated after Phase 1 (data-model.md, contracts/, quickstart.md).*

No new violations were introduced by the detailed design:
- The `AccessPolicy` domain record (data-model.md §9) contains only
  `Set<String>` fields and pure functions — still zero framework
  dependency, re-confirming Principle II/VI.
- `QueryRow`'s CLOB/BLOB safe-serialization strategy (data-model.md §3) was
  added to close the spec's Edge Case around oversized LOB rows without
  introducing an unbounded-response path — reinforces Principle VIII rather
  than weakening it.
- The `describe_table` ambiguous-schema resolution rule (contracts/
  describe_table.md) resolves the spec's Edge Case by returning
  `INVALID_INPUT` (ask the caller to disambiguate) rather than guessing or
  leaking cross-schema existence — consistent with fail-closed (FR-023,
  Principle I).

No entries were added to Complexity Tracking.

## Project Structure

### Documentation (this feature)

```text
specs/001-oracle-mcp-server/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md        # Phase 1 output (/speckit-plan command)
├── quickstart.md        # Phase 1 output (/speckit-plan command)
├── contracts/           # Phase 1 output (/speckit-plan command)
│   ├── errors.md
│   ├── list_tables.md
│   ├── describe_table.md
│   ├── find_columns.md
│   └── execute_query.md
└── tasks.md             # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

Single Maven project (matches the existing `pom.xml` scaffold), organized by
Hexagonal Architecture layer per plan Section 3:

```text
src/main/java/com/vdev/mcp_oracle/
├── domain/
│   ├── model/            # Query, QueryResult, QueryColumn, QueryRow,
│   │                      # QueryExecutionMetadata, TableInfo, TableMetadata,
│   │                      # ColumnMetadata  (data-model.md)
│   ├── policy/            # AccessPolicy  (data-model.md §9)
│   └── exception/          # InvalidSqlException, UnauthorizedSchemaException,
│                            # UnauthorizedTableException, QueryLimitExceededException,
│                            # QueryTimeoutException, UnsupportedSqlCommandException
│
├── application/
│   ├── port/
│   │   ├── in/             # ListTablesUseCase, DescribeTableUseCase,
│   │   │                    # FindColumnsUseCase, ExecuteQueryUseCase
│   │   └── out/            # QueryExecutionPort, MetadataPort, AuthorizationPort,
│   │                        # AuditPort
│   └── service/            # ListTablesService, DescribeTableService,
│                            # FindColumnsService, ExecuteQueryService
│
├── adapter/
│   ├── in/mcp/
│   │   ├── tool/           # ListTablesTool, DescribeTableTool, FindColumnsTool,
│   │   │                    # ExecuteQueryTool (@Tool-annotated)
│   │   └── contract/       # *Request / *Response records (contracts/*.md)
│   └── out/oracle/
│       ├── query/          # OracleQueryAdapter (implements QueryExecutionPort)
│       ├── metadata/       # OracleMetadataAdapter (implements MetadataPort)
│       └── mapping/        # JDBC ResultSet → domain type mapping (FR-017/018)
│
├── infrastructure/
│   ├── config/             # OracleProperties, QuerySecurityProperties,
│   │                        # MaskingProperties (plan Section 20)
│   ├── security/            # SqlValidationPort impl (JSqlParser-based),
│   │                        # SqlSecurityPolicy, masking pipeline
│   ├── observability/       # Micrometer meters, custom Oracle HealthIndicator
│   └── exception/           # MCP-facing exception → errorCode translation
│                              # (contracts/errors.md)
│
└── McpOracleApplication.java

src/main/resources/
└── application.yaml        # profiles + oracle.* / spring.datasource.hikari.* config

src/test/java/com/vdev/mcp_oracle/
├── domain/                 # unit tests — no Spring context, no Oracle
├── application/             # unit tests — mocked ports
├── infrastructure/security/ # SQL validation / policy test matrix (plan Section 27)
├── adapter/out/oracle/      # Testcontainers-backed adapter tests
└── adapter/in/mcp/          # MCP tool contract tests (Spring Boot Test)
```

**Structure Decision**: Single Maven module (Option 1 shape), package-rooted
at the existing `com.vdev.mcp_oracle` base package from the scaffolded
`pom.xml`/`McpOracleApplication.java`, organized internally by the four
Hexagonal layers (`domain`, `application`, `adapter`, `infrastructure`)
exactly as specified in plan Section 3. No web/mobile split applies — MCP
tool calls over stdio are the only external interface, so there is no
separate frontend project.

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

No violations were identified — this table is intentionally empty.
