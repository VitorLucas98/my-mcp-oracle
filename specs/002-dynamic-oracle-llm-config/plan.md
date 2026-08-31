# Implementation Plan: Dynamic Oracle Connections and LLM Provider Configuration

**Branch**: `002-dynamic-oracle-llm-config` | **Date**: 2026-08-31 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from
`/specs/002-dynamic-oracle-llm-config/spec.md`, evolving the already-shipped
Specification 001 baseline (`specs/001-oracle-mcp-server/`,
`src/main/java/com/vdev/mcp_oracle/`).

**Note**: This template is filled in by the `/speckit-plan` command. See
`.specify/templates/plan-template.md` for the execution workflow.

## Summary

Evolve the Oracle MCP Server from "one server bound to one statically
configured Oracle database" into a server that manages **multiple,
independently isolated, runtime-configurable Oracle connection profiles**
and an **optional, decoupled LLM provider abstraction** — without
reimplementing or weakening anything Spec 001 already delivers (read-only
SQL pipeline, schema/table authorization, resource limits, masking, audit,
observability). The four existing tools (`list_tables`, `describe_table`,
`find_columns`, `execute_query`) keep their exact contracts, gaining only
one optional `connectionId` field each; six new tools
(`register_connection`, `update_connection`, `remove_connection`,
`list_connections`, `test_connection`, `activate_connection`) manage the
new `ConnectionProfile` lifecycle; four more
(`register_llm_provider`, `list_llm_providers`, `test_llm_provider`,
`remove_llm_provider`) manage an independent `LlmProviderProfile` lifecycle
that no Oracle tool ever depends on (ADR005). The single eagerly-created
Hikari `DataSource` bean is replaced by a thread-safe, lazily-populated
registry (`ConnectionManager`) that the legacy static configuration is
automatically converted into at startup, preserving 100% backward
compatibility for existing deployments. See [research.md](./research.md)
for every resolved design decision and its rationale.

## Technical Context

**Language/Version**: Java 21 (unchanged)

**Primary Dependencies**: Everything already in `pom.xml` for Spec 001 —
Spring Boot 4.1.1, Spring AI 2.0.1 (`spring-ai-starter-mcp-server`,
stdio/sync MCP transport), Spring JDBC, HikariCP, Oracle JDBC
(`com.oracle.database.jdbc:ojdbc11`, 23.x), JSqlParser 4.9 — **plus**
`spring-ai-openai` and `spring-ai-ollama` (Spring AI's model-integration
modules, used for their programmatic client-builder APIs, deliberately
*not* their Spring Boot autoconfiguration starters — research.md §8).

**Storage**: Unchanged: external Oracle Database(s), read-only user(s),
this project owns no schema/migrations. Now **N** Oracle connection
profiles instead of 1, plus LLM provider profiles — both registries held
**in-memory only** for this iteration (research.md §4), matching spec.md's
own Assumptions.

**Testing**: Unchanged toolchain — JUnit 5, Mockito, AssertJ, Spring Boot
Test, `testcontainers-oracle-free` (now exercised with **two** concurrently
running Oracle containers for connection-isolation integration tests, per
plan input §44/§46). LLM connectivity adapter tests use a local HTTP stub
(WireMock or equivalent) — no live external API calls in the unit/CI suite
(research.md §8).

**Target Platform**: Unchanged — JVM 21 process, launched as a local stdio
subprocess by an MCP client (research.md §2 explains why this makes
cross-*client* isolation free and narrows the real concurrency concern to
intra-process, concurrent tool calls); also packaged as a Docker image.

**Project Type**: Single Maven module, Hexagonal Architecture (unchanged
shape, expanded package set — see Project Structure below).

**Performance Goals**: Connection activation/switch takes effect on the
very next request (`AtomicReference` read — SC-002, <100ms). Oracle pools
are created **lazily**, on first `test`/`activate`/use of a profile, not at
`register` time (research.md §3; plan input §53) — registering many unused
profiles must not itself consume Oracle-side session/connection resources.

**Constraints**: Every Spec 001 constraint (strictly read-only, configurable
max SQL length/rows/timeout, fail-closed authorization, no credentials/
stack traces ever reach a client) re-verified as applying **identically to
every connection profile**, not just a default one (FR-009, FR-010) —
connection selection is a pure routing concern layered *before* the
unchanged security pipeline, never a bypass of it (plan input §54 Security
Model). Secrets (`Secret` value type, data-model.md §2) are structurally
excluded from every type that can appear in a tool response (FR-008).

**Scale/Scope**: Multiple Oracle profiles and multiple LLM provider
profiles per deployment; 4 existing MCP tools (contract-compatible) + 10
new MCP tools; live LLM connectivity limited to `OPENAI`/
`OPENAI_COMPATIBLE`/`OLLAMA` in this iteration, with `ANTHROPIC`/`GEMINI`
fully configurable but not yet connectivity-tested (research.md §9 — a
deliberate, documented scope decision, not an omission).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Status evaluated against this plan **and** the Phase 1 design artifacts
(data-model.md, contracts/, quickstart.md), specifically for what Spec 002
**adds** on top of the Spec 001 baseline (already constitution-compliant
per `specs/001-oracle-mcp-server/plan.md`'s own check, unchanged here).

| # | Principle | Status | How this plan satisfies it |
|---|---|---|---|
| I | Segurança em Primeiro Lugar | PASS | Connection selection is layered strictly *before* the unchanged validation→authorization→limits→execution pipeline, never after or instead of it (contracts/existing_tools_addendum.md); `test_connection`/`test_llm_provider` never fabricate a `success: true` for a probe that didn't actually run (contracts/errors.md, `LLM_PROVIDER_NOT_FOUND`); secrets excluded from every response type by construction (data-model.md §2). |
| II | Arquitetura Hexagonal | PASS | New ports (`ConnectionManagementPort`, `LlmProviderManagementPort`, `LlmConnectivityPort`) live in `application/port/out`; `DataSourceResolver` (JDBC-typed) is confined to `infrastructure/connection`, consumed only by adapter-layer classes — never by `application`/`domain` (research.md §3). |
| III | Acesso ao Banco de Dados Apenas para Leitura | PASS | `AccessPolicy`/`SqlValidator` are entirely unchanged and still run for every connection (research.md §6); connection routing determines *which* database the same read-only pipeline executes against, never whether it runs. |
| IV | MCP como uma Fronteira de Aplicação | PASS | All 10 new tool contracts (contracts/*.md) contain no SQL/JDBC/Hikari details — only translation to/from application-layer use-case calls. |
| V | Casos de Uso Explícitos | PASS | 10 new explicit `application/port/in` use-case interfaces (one per tool capability), each with defined input/output/errors in contracts/*.md. |
| VI | Isolamento Oracle | PASS | `OracleConnectionFactory` (Hikari/`ojdbc11` URL assembly) is the only new Oracle-specific class, confined to `adapter/out/oracle/connection` (research.md §3); the generic `ConnectionManager` registry has zero Oracle-specific code. |
| VII | Defesa em Profundidade | PASS | Connection resolution adds a layer strictly *before* the existing 9-stage pipeline (contracts/existing_tools_addendum.md "Resolution rule"), it does not replace any existing layer. |
| VIII | Consultas Determinísticas e Limitadas | PASS | `OracleSecurityProperties` limits (max SQL length/rows/timeout) are unchanged and apply per-connection identically; pool sizing is bounded per profile the same way it was for the single legacy pool. |
| IX | Observabilidade e Auditabilidade | PASS | `QueryAuditEvent.connectionId` and the `connection` Micrometer tag (data-model.md §10, research.md §10) are safe, non-secret identifiers only. |
| X | Segurança Orientada a Testes | PASS (planned) | Test matrix (plan Section 42-46 of the input, inherited into the Phase 2 `/speckit-tasks` output) explicitly adds connection-isolation and per-connection security-policy-enforcement tests on top of the unchanged Spec 001 SQL-command test matrix. |
| XI | Testabilidade | PASS | `ConnectionManagementPort`/`LlmProviderManagementPort`/`LlmConnectivityPort` let application-layer use cases be unit-tested with mocks, with zero live Oracle/HTTP dependency; `testcontainers-oracle-free` (two containers) isolated to adapter/integration tests. |
| XII | Java Moderno | PASS | All new domain types (`ConnectionProfile`, `Secret`, `ConnectionSummary`, `ConnectionContext`, `LlmProviderProfile`, etc.) are Java 21 records/enums except `Secret` itself, which is deliberately a plain final class specifically *because* a record's auto-generated `toString()`/component accessors would defeat its redaction purpose (data-model.md §2). |
| XIII | Spring Boot e Spring AI | PASS | LLM integration uses Spring AI's own client-builder classes rather than a bespoke HTTP client (research.md §8); Spring AI's Boot-level autoconfiguration is deliberately bypassed only because it cannot express *dynamic, multi-profile* configuration — not out of preference for a custom abstraction. |
| XIV | Configuração e Segredos | PASS | No new secret ever needs to reach `.env`/`application.yaml` — profiles are registered at runtime via MCP tools; `.env.example`/`docker-compose.yml` need zero changes for the legacy default-profile path (research.md §5). `Secret` (data-model.md §2) is the enforcement mechanism, not just a convention. |
| XV | Código Limpo e SOLID | PASS | One `ConnectionManagementService` implements all six connection use-case interfaces (and one `LlmProviderManagementService` implements all four LLM use-case interfaces) rather than six/four near-duplicate trivial classes — a deliberate cohesion-over-boilerplate call documented in research.md, not a violation of Principle V (which requires explicit use cases, not 1:1 classes). |
| XVI | Tratamento de Erros | PASS | Eight new domain exceptions match plan input §39 exactly (`ConnectionNotFoundException`, `ConnectionAlreadyExistsException`, `ConnectionTestFailedException`, `ConnectionNotAvailableException`, `InvalidConnectionConfigurationException`, `LlmConfigurationException`, `LlmProviderNotFoundException`, `LlmConnectionFailedException`); every one maps to a safe `errorCode` (contracts/errors.md). |
| XVII | Estabilidade de Contratos de API e Ferramentas | PASS | The four existing tools' contracts change by exactly one optional field (contracts/existing_tools_addendum.md) — a strictly additive, non-breaking change; all 10 new tools have their own explicit, documented contracts. |
| XVIII | Documentação como Entregável | PASS (planned) | This plan + research.md + data-model.md + contracts/ + quickstart.md constitute the design documentation set; README/architecture-diagram updates (plan input §48/§49) are explicit deliverables for the Phase 2 task list. |
| XIX | Reprodutibilidade da Infraestrutura | PASS | quickstart.md Section 7 confirms Docker/Compose need no new required configuration for the backward-compatible path; multi-profile scenarios are exercised through MCP tool calls at runtime, not through new required environment variables. |
| XX | Desenvolvimento Incremental | PASS | LLM provider scope is deliberately narrowed to configuration-only for `ANTHROPIC`/`GEMINI` in this iteration rather than building four speculative adapters at once (research.md §9) — directly this principle's "não criar grandes quantidades de infraestrutura não utilizada" in practice. |

**Result**: No violations. Complexity Tracking table below is empty — no
gate required a justified exception. The one deliberate scope narrowing
(§9 of research.md: `ANTHROPIC`/`GEMINI` configuration-only, no live
connectivity adapter yet) is flagged here for visibility before
`/speckit-tasks` runs, but is a spec-compatible incremental-delivery
choice (Principle XX), not a constitution violation requiring
justification.

## Post-Design Constitution Re-Check

*Re-evaluated after Phase 1 (data-model.md, contracts/, quickstart.md).*

No new violations were introduced by the detailed design:
- `Secret` (data-model.md §2) being a hand-written class rather than a
  record was the one place the "prefer records" guidance (Principle XII)
  needed a documented exception — justified directly by the same
  principle's "quando melhorarem... correção... segurança" clause: a
  record's implicit `toString()`/accessors would actively undermine the
  type's entire purpose.
- The upsert semantics chosen for `register_llm_provider` (contracts/
  register_llm_provider.md, deliberately asymmetric with
  `register_connection`'s reject-on-duplicate behavior) was checked
  against spec Edge Case "Duplicate Profile Identifiers," which is written
  specifically about *database* profiles — no equivalent LLM-profile
  requirement exists, so the asymmetry does not violate any FR.
- `test_connection`/`test_llm_provider`'s `success: false` (not an
  `errorCode` envelope) response shape for a *failed probe* was checked
  against Principle XVI/XVII — this is not an inconsistent error contract,
  it is a deliberate distinction between "the request itself was invalid"
  (→ `errorCode`) and "the request was valid and the tool did exactly its
  job, which is to report reachability" (→ `success: false`), documented
  explicitly in both contract files.

No entries were added to Complexity Tracking.

## Project Structure

### Documentation (this feature)

```text
specs/002-dynamic-oracle-llm-config/
├── plan.md                          # This file (/speckit-plan command output)
├── research.md                      # Phase 0 output (/speckit-plan command)
├── data-model.md                    # Phase 1 output (/speckit-plan command)
├── quickstart.md                    # Phase 1 output (/speckit-plan command)
├── contracts/                       # Phase 1 output (/speckit-plan command)
│   ├── errors.md                    # New error codes (extends 001's errors.md)
│   ├── existing_tools_addendum.md   # connectionId field addition to the 4 existing tools
│   ├── register_connection.md
│   ├── update_connection.md
│   ├── remove_connection.md
│   ├── list_connections.md
│   ├── test_connection.md
│   ├── activate_connection.md
│   ├── register_llm_provider.md
│   ├── list_llm_providers.md
│   ├── remove_llm_provider.md
│   └── test_llm_provider.md
└── tasks.md                         # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

Same single Maven module / Hexagonal layout as Spec 001
(`src/main/java/com/vdev/mcp_oracle/`); entries below are **additions and
modifications only** — everything from
`specs/001-oracle-mcp-server/plan.md`'s Project Structure not mentioned
here is unchanged.

```text
src/main/java/com/vdev/mcp_oracle/
├── domain/
│   ├── model/
│   │   ├── ConnectionProfile.java          # NEW — data-model.md §1
│   │   ├── Secret.java                     # NEW — data-model.md §2
│   │   ├── ConnectionRuntimeStatus.java    # NEW — data-model.md §3
│   │   ├── ConnectionSummary.java          # NEW — data-model.md §4
│   │   ├── ConnectionTestOutcome.java      # NEW — data-model.md §5
│   │   ├── ConnectionContext.java          # NEW — data-model.md §6
│   │   ├── LlmProviderType.java            # NEW — data-model.md §7
│   │   ├── LlmProviderProfile.java         # NEW — data-model.md §8
│   │   ├── LlmTestOutcome.java             # NEW — data-model.md §9
│   │   └── QueryAuditEvent.java            # MODIFIED — + connectionId field, data-model.md §10
│   └── exception/
│       ├── ConnectionNotFoundException.java            # NEW
│       ├── ConnectionAlreadyExistsException.java       # NEW
│       ├── ConnectionTestFailedException.java          # NEW
│       ├── ConnectionNotAvailableException.java        # NEW
│       ├── InvalidConnectionConfigurationException.java # NEW
│       ├── LlmConfigurationException.java              # NEW
│       ├── LlmProviderNotFoundException.java           # NEW
│       └── LlmConnectionFailedException.java           # NEW
│
├── application/
│   ├── port/
│   │   ├── in/
│   │   │   ├── RegisterConnectionUseCase.java   # NEW
│   │   │   ├── UpdateConnectionUseCase.java     # NEW
│   │   │   ├── RemoveConnectionUseCase.java     # NEW
│   │   │   ├── ListConnectionsUseCase.java      # NEW
│   │   │   ├── TestConnectionUseCase.java       # NEW
│   │   │   ├── ActivateConnectionUseCase.java   # NEW
│   │   │   ├── RegisterLlmProviderUseCase.java  # NEW
│   │   │   ├── ListLlmProvidersUseCase.java     # NEW
│   │   │   ├── RemoveLlmProviderUseCase.java    # NEW
│   │   │   └── TestLlmProviderUseCase.java      # NEW
│   │   └── out/
│   │       ├── ConnectionManagementPort.java    # NEW — domain-safe types only, research.md §3
│   │       ├── LlmProviderManagementPort.java   # NEW
│   │       ├── LlmConnectivityPort.java         # NEW — dispatched per LlmProviderType, research.md §8
│   │       ├── MetadataPort.java                # MODIFIED — + ConnectionContext parameter
│   │       └── QueryExecutionPort.java          # MODIFIED — + ConnectionContext parameter
│   └── service/
│       ├── ConnectionManagementService.java     # NEW — implements all 6 connection use cases
│       └── LlmProviderManagementService.java    # NEW — implements all 4 LLM use cases
│
├── adapter/
│   ├── in/mcp/
│   │   ├── tool/
│   │   │   ├── RegisterConnectionTool.java      # NEW
│   │   │   ├── UpdateConnectionTool.java        # NEW
│   │   │   ├── RemoveConnectionTool.java        # NEW
│   │   │   ├── ListConnectionsTool.java         # NEW
│   │   │   ├── TestConnectionTool.java          # NEW
│   │   │   ├── ActivateConnectionTool.java      # NEW
│   │   │   ├── RegisterLlmProviderTool.java     # NEW
│   │   │   ├── ListLlmProvidersTool.java        # NEW
│   │   │   ├── RemoveLlmProviderTool.java       # NEW
│   │   │   ├── TestLlmProviderTool.java         # NEW
│   │   │   ├── ListTablesTool.java              # MODIFIED — + optional connectionId request field
│   │   │   ├── DescribeTableTool.java           # MODIFIED — same
│   │   │   ├── FindColumnsTool.java             # MODIFIED — same
│   │   │   └── ExecuteQueryTool.java            # MODIFIED — same
│   │   └── contract/                            # NEW *Request/*Response records per contracts/*.md
│   │       # + connectionId field added to ListTablesRequest (new),
│   │       #   DescribeTableRequest, FindColumnsRequest, ExecuteQueryRequest
│   └── out/
│       ├── oracle/
│       │   ├── connection/
│       │   │   └── OracleConnectionFactory.java # NEW — Hikari/ojdbc11 pool + probe builder, research.md §3
│       │   ├── query/OracleQueryAdapter.java     # MODIFIED — resolves DataSource via DataSourceResolver per call
│       │   └── metadata/OracleMetadataAdapter.java # MODIFIED — same
│       └── llm/
│           ├── openai/OpenAiConnectivityAdapter.java  # NEW — handles OPENAI + OPENAI_COMPATIBLE
│           └── ollama/OllamaConnectivityAdapter.java  # NEW
│
└── infrastructure/
    ├── config/
    │   └── DefaultConnectionProfileInitializer.java  # NEW — legacy config → "default" profile, research.md §5
    │       # infrastructure/config/DataSourceConfig.java REMOVED — superseded by ConnectionManager
    ├── connection/
    │   ├── ConnectionManager.java              # NEW — implements ConnectionManagementPort + DataSourceResolver
    │   └── DataSourceResolver.java             # NEW — JDBC-typed, adapter-only interface, research.md §3
    ├── llm/
    │   ├── LlmProviderManager.java             # NEW — implements LlmProviderManagementPort
    │   └── LlmProviderFactory.java             # NEW — dispatches LlmConnectivityPort by LlmProviderType
    └── observability/
        ├── MetricsAspect.java                  # MODIFIED — + `connection` tag from ConnectionContext args, research.md §10
        └── LoggingAuditAdapter.java             # MODIFIED — logs connectionId (no behavior change to redaction)

src/test/java/com/vdev/mcp_oracle/
├── domain/                          # + Secret, ConnectionProfile, LlmProviderProfile validation-carrier tests
├── application/                     # + ConnectionManagementService, LlmProviderManagementService unit tests (mocked ports)
├── infrastructure/connection/        # ConnectionManager lifecycle/thread-safety tests (plan input §42, §46)
└── adapter/out/oracle/connection/    # Testcontainers-backed: 2 containers, isolation test matrix (plan input §44)
```

**Structure Decision**: Same single Maven module / Hexagonal shape as Spec
001 — no new project, no new module. Every new class lands inside an
existing top-level package (`domain`, `application`, `adapter`,
`infrastructure`) at the layer its responsibility already dictates per
Constitution Principle II/VI, with exactly two new leaf packages
(`adapter/out/oracle/connection`, `adapter/out/llm`, `infrastructure/
connection`, `infrastructure/llm`) needed to keep Oracle-specific and
LLM-specific adapter code physically separated, matching the existing
`adapter/out/oracle` precedent.

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

No violations were identified — this table is intentionally empty.
