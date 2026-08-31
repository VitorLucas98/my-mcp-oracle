---
description: "Task list for Dynamic Oracle Database and LLM Configuration"
---

# Tasks: Dynamic Oracle Database and LLM Configuration

**Input**: Design documents from `/specs/002-dynamic-oracle-llm-config/`

**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/](./contracts/), [quickstart.md](./quickstart.md)

**Tests**: Included and REQUIRED — constitution Principle X ("Segurança Orientada a Testes") and plan.md explicitly define test matrices for connection isolation, security policy enforcement, and credential redaction across all profiles.

**Base package**: `com.vdev.mcp_oracle`. All paths below are rooted at `src/main/java/com/vdev/mcp_oracle/` and `src/test/java/com/vdev/mcp_oracle/` unless otherwise noted.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Maps the task to a spec.md user story (US1–US5)
- Every task names an exact file path

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Prepare Maven dependencies and package structures required for dynamic Oracle pools, Spring AI programmatic clients, and multi-profile isolation.

- [ ] T001 Add `spring-ai-openai` and `spring-ai-ollama` dependencies to `pom.xml` (research.md §8)
- [ ] T002 [P] Create directory structure for new packages under `src/main/java/com/vdev/mcp_oracle/`: `adapter/out/oracle/connection/`, `adapter/out/llm/openai/`, `adapter/out/llm/ollama/`, `infrastructure/connection/`, `infrastructure/llm/`
- [ ] T003 [P] Verify and update `src/main/resources/application.yaml` and `.env.example` to ensure compatibility with legacy datasource properties and new in-memory profile defaults (research.md §5)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core domain records, credential abstraction (`Secret`), error mapping, connection factory, and registry manager that MUST be complete before ANY user story can be implemented.

**⚠️ CRITICAL**: All user stories depend on `Secret`, `ConnectionProfile`, `ConnectionManager`, and the updated domain exception mapper.

- [ ] T004 [P] Create `Secret` value type with redacted `toString()`, safe equals/hashCode, and controlled `reveal()` in `src/main/java/com/vdev/mcp_oracle/domain/model/Secret.java` (data-model.md §2)
- [ ] T005 [P] Unit test `SecretTest` in `src/test/java/com/vdev/mcp_oracle/domain/model/SecretTest.java` verifying toString redaction, reveal behavior, null/empty handling, and constant-time equals
- [ ] T006 [P] Create domain records `ConnectionProfile`, `ConnectionRuntimeStatus`, `ConnectionSummary`, `ConnectionTestOutcome`, `ConnectionContext` in `src/main/java/com/vdev/mcp_oracle/domain/model/` (data-model.md §1, §3–§6)
- [ ] T007 [P] Create domain exceptions `ConnectionNotFoundException`, `ConnectionAlreadyExistsException`, `ConnectionTestFailedException`, `ConnectionNotAvailableException`, `InvalidConnectionConfigurationException`, `LlmConfigurationException`, `LlmProviderNotFoundException`, `LlmConnectionFailedException` in `src/main/java/com/vdev/mcp_oracle/domain/exception/`
- [ ] T008 [P] Update `ErrorCode` enum and `ExceptionToErrorMapper` in `src/main/java/com/vdev/mcp_oracle/infrastructure/exception/ExceptionToErrorMapper.java` to map new domain exceptions to safe error codes without leaking credentials or stack traces (contracts/errors.md)
- [ ] T009 [P] Unit test `ExceptionToErrorMapperTest` in `src/test/java/com/vdev/mcp_oracle/infrastructure/exception/ExceptionToErrorMapperTest.java` for all new error codes and credential sanitization
- [ ] T010 Define `ConnectionManagementPort` out-port interface in `src/main/java/com/vdev/mcp_oracle/application/port/out/ConnectionManagementPort.java` (domain-safe types only, research.md §3)
- [ ] T011 [P] Define `DataSourceResolver` interface in `src/main/java/com/vdev/mcp_oracle/infrastructure/connection/DataSourceResolver.java` (`DataSource resolve(String connectionId)`)
- [ ] T012 Implement `OracleConnectionFactory` in `src/main/java/com/vdev/mcp_oracle/adapter/out/oracle/connection/OracleConnectionFactory.java` for building Hikari pools and temporary connectivity probes from `ConnectionProfile` and `Secret`
- [ ] T013 Implement `ConnectionManager` in `src/main/java/com/vdev/mcp_oracle/infrastructure/connection/ConnectionManager.java` implementing `ConnectionManagementPort` and `DataSourceResolver` with thread-safe registry, lazy pool initialization, and resource eviction
- [ ] T014 Unit test `ConnectionManagerTest` in `src/test/java/com/vdev/mcp_oracle/infrastructure/connection/ConnectionManagerTest.java` verifying thread safety, lazy pool creation, update eviction, removal cleanup, and probe execution

**Checkpoint**: Foundation ready — user story implementation can now begin in parallel.

---

## Phase 3: User Story 1 - Configure and Test Oracle Connection Profiles (Priority: P1) 🎯 MVP

**Goal**: Allow users to register, update, list, remove, and test Oracle database connection profiles dynamically without leaking credentials or storing unverified pools as active.

**Independent Test**: Register a profile, list connections to verify `UNTESTED` status, run `test_connection` with valid/invalid parameters to verify sanitized outcome, update and remove profiles verifying pool resource eviction.

### Tests for User Story 1

- [ ] T015 [P] [US1] Unit test `ConnectionManagementServiceTest` in `src/test/java/com/vdev/mcp_oracle/application/service/ConnectionManagementServiceTest.java` verifying identifier format validation, host/port/service vs connectionUrl validation, duplicate ID rejection, not found handling, and test probe delegation
- [ ] T016 [P] [US1] Unit test `ConnectionManagementToolsTest` in `src/test/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/ConnectionManagementToolsTest.java` verifying MCP tool contract mapping and ensuring zero credential leakage in responses

### Implementation for User Story 1

- [ ] T017 [P] [US1] Define connection use-case in-ports `RegisterConnectionUseCase`, `UpdateConnectionUseCase`, `RemoveConnectionUseCase`, `ListConnectionsUseCase`, `TestConnectionUseCase` in `src/main/java/com/vdev/mcp_oracle/application/port/in/`
- [ ] T018 [US1] Implement `ConnectionManagementService` in `src/main/java/com/vdev/mcp_oracle/application/service/ConnectionManagementService.java` implementing connection use cases, input validation, and `ConnectionManagementPort` delegation
- [ ] T019 [P] [US1] Create MCP request/response contract records `RegisterConnectionRequest`/`RegisterConnectionResponse`, `UpdateConnectionRequest`/`UpdateConnectionResponse`, `RemoveConnectionRequest`/`RemoveConnectionResponse`, `ListConnectionsResponse`, `TestConnectionRequest`/`TestConnectionResponse` in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/contract/` (contracts/*.md)
- [ ] T020 [P] [US1] Implement `@Tool` classes `RegisterConnectionTool`, `UpdateConnectionTool`, `RemoveConnectionTool`, `ListConnectionsTool`, `TestConnectionTool` in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/`
- [ ] T021 [US1] Integration test `OracleConnectionManagementIT` in `src/test/java/com/vdev/mcp_oracle/adapter/out/oracle/connection/OracleConnectionManagementIT.java` using Testcontainers verifying end-to-end profile registration and connectivity testing

**Checkpoint**: User Story 1 is fully functional and testable independently — MVP deliverable.

---

## Phase 4: User Story 2 - Select Active Database Context and Route Operations Dynamically (Priority: P1)

**Goal**: Allow users to select an active database context, and dynamically route all metadata discovery and query executions (`list_tables`, `describe_table`, `find_columns`, `execute_query`) via explicit `connectionId` or active connection fallback with complete pool and metadata cache isolation.

**Independent Test**: Configure two database profiles, activate Profile A and list tables, activate Profile B and list tables, and execute queries with explicit `connectionId` overriding the active connection without cross-contamination.

### Tests for User Story 2

- [ ] T022 [P] [US2] Unit test dynamic routing in `src/test/java/com/vdev/mcp_oracle/application/service/DynamicRoutingExecutionServiceTest.java` verifying `ConnectionContext` resolution from explicit parameter or active fallback, and `ConnectionNotFoundException` / `ConnectionNotAvailableException` handling

### Implementation for User Story 2

- [ ] T023 [P] [US2] Define `ActivateConnectionUseCase` in `src/main/java/com/vdev/mcp_oracle/application/port/in/ActivateConnectionUseCase.java` and implement activation logic in `src/main/java/com/vdev/mcp_oracle/application/service/ConnectionManagementService.java`
- [ ] T024 [P] [US2] Create `ActivateConnectionRequest`/`ActivateConnectionResponse` in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/contract/ActivateConnectionRequest.java` and implement `ActivateConnectionTool` in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/ActivateConnectionTool.java`
- [ ] T025 [US2] Update `MetadataPort` and `QueryExecutionPort` in `src/main/java/com/vdev/mcp_oracle/application/port/out/` to accept `ConnectionContext` parameter on all methods
- [ ] T026 [US2] Refactor `OracleMetadataAdapter` and `OracleQueryAdapter` in `src/main/java/com/vdev/mcp_oracle/adapter/out/oracle/` to resolve `DataSource` dynamically via `DataSourceResolver` using `ConnectionContext.connectionId()` per invocation
- [ ] T027 [US2] Update application services `ListTablesService`, `DescribeTableService`, `FindColumnsService`, `ExecuteQueryService` in `src/main/java/com/vdev/mcp_oracle/application/service/` to resolve `ConnectionContext` and pass it to output ports
- [ ] T028 [P] [US2] Update existing MCP tool request contracts (`ListTablesRequest` [new], `DescribeTableRequest`, `FindColumnsRequest`, `ExecuteQueryRequest`) in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/contract/` to add optional `connectionId` field (contracts/existing_tools_addendum.md)
- [ ] T029 [US2] Update existing MCP tools `ListTablesTool`, `DescribeTableTool`, `FindColumnsTool`, `ExecuteQueryTool` in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/` to forward `connectionId` to use-case calls
- [ ] T030 [US2] Integration test `MultiDatabaseRoutingIT` in `src/test/java/com/vdev/mcp_oracle/adapter/out/oracle/connection/MultiDatabaseRoutingIT.java` using two Testcontainers Oracle instances verifying metadata and query isolation across profiles

**Checkpoint**: User Stories 1 and 2 are fully functional and integrated.

---

## Phase 5: User Story 3 - Configure, Validate, and Switch LLM Providers (Priority: P2)

**Goal**: Configure decoupled LLM provider profiles (OpenAI, Anthropic, Gemini, Ollama, OpenAI-compatible), test model connectivity for supported providers (OpenAI, OpenAI-compatible, Ollama), and ensure Oracle database tools operate with 100% availability even when LLM providers are offline or unconfigured.

**Independent Test**: Register an Ollama profile without API key and test connectivity; register an OpenAI profile with API key and test connectivity; verify Oracle tools function normally with an unconfigured or failing LLM provider.

### Tests for User Story 3

- [ ] T031 [P] [US3] Unit test `LlmProviderManagementServiceTest` in `src/test/java/com/vdev/mcp_oracle/application/service/LlmProviderManagementServiceTest.java` verifying provider configuration validation (baseUrl requirements, optional/required API key per provider type, upsert semantics)
- [ ] T032 [P] [US3] Unit test `LlmConnectivityAdaptersTest` in `src/test/java/com/vdev/mcp_oracle/adapter/out/llm/LlmConnectivityAdaptersTest.java` using mock HTTP stubs for OpenAI/OpenAI-compatible and Ollama endpoints verifying model identification and error mapping

### Implementation for User Story 3

- [ ] T033 [P] [US3] Create domain records and enums `LlmProviderType`, `LlmProviderProfile`, `LlmTestOutcome` in `src/main/java/com/vdev/mcp_oracle/domain/model/` (data-model.md §7–§9)
- [ ] T034 [P] [US3] Define LLM use-case in-ports `RegisterLlmProviderUseCase`, `ListLlmProvidersUseCase`, `RemoveLlmProviderUseCase`, `TestLlmProviderUseCase` in `src/main/java/com/vdev/mcp_oracle/application/port/in/` and out-ports `LlmProviderManagementPort`, `LlmConnectivityPort` in `src/main/java/com/vdev/mcp_oracle/application/port/out/`
- [ ] T035 [US3] Implement `LlmProviderManagementService` in `src/main/java/com/vdev/mcp_oracle/application/service/LlmProviderManagementService.java` implementing all 4 LLM use cases with audit event emission
- [ ] T036 [P] [US3] Implement `LlmProviderManager` in `src/main/java/com/vdev/mcp_oracle/infrastructure/llm/LlmProviderManager.java` implementing `LlmProviderManagementPort` (in-memory registry)
- [ ] T037 [P] [US3] Implement `LlmProviderFactory` in `src/main/java/com/vdev/mcp_oracle/infrastructure/llm/LlmProviderFactory.java` to dispatch `LlmConnectivityPort` by `LlmProviderType` (returning `LLM_PROVIDER_NOT_FOUND` error for Anthropic/Gemini in v1)
- [ ] T038 [P] [US3] Implement `OpenAiConnectivityAdapter` in `src/main/java/com/vdev/mcp_oracle/adapter/out/llm/openai/OpenAiConnectivityAdapter.java` using Spring AI programmatic `OpenAiApi` builder supporting custom `baseUrl`
- [ ] T039 [P] [US3] Implement `OllamaConnectivityAdapter` in `src/main/java/com/vdev/mcp_oracle/adapter/out/llm/ollama/OllamaConnectivityAdapter.java` using Spring AI programmatic `OllamaApi` builder
- [ ] T040 [P] [US3] Create MCP request/response contract records `RegisterLlmProviderRequest`/`RegisterLlmProviderResponse`, `ListLlmProvidersResponse`, `RemoveLlmProviderRequest`/`RemoveLlmProviderResponse`, `TestLlmProviderRequest`/`TestLlmProviderResponse` in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/contract/` (contracts/*.md)
- [ ] T041 [P] [US3] Implement `@Tool` classes `RegisterLlmProviderTool`, `ListLlmProvidersTool`, `RemoveLlmProviderTool`, `TestLlmProviderTool` in `src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/`

**Checkpoint**: LLM provider subsystem is functional and verified independent of Oracle tools.

---

## Phase 6: User Story 4 - Multi-Profile Isolation and Audit Observability (Priority: P2)

**Goal**: Thread `connectionId` through audit logs and Micrometer metrics for every tool execution while ensuring zero secret exposure in observability outputs and verifying thread-safe concurrent profile isolation.

**Independent Test**: Issue concurrent queries against distinct connection profiles and verify that audit entries contain the safe profile identifier and metric tags reflect `connection=<id>` without credential leakage.

### Tests for User Story 4

- [ ] T042 [P] [US4] Unit test `ObservabilityConnectionContextTest` in `src/test/java/com/vdev/mcp_oracle/infrastructure/observability/ObservabilityConnectionContextTest.java` verifying `MetricsAspect` extracts `connectionId` tag from `ConnectionContext` and `LoggingAuditAdapter` logs safe connection identifiers

### Implementation for User Story 4

- [ ] T043 [US4] Modify `QueryAuditEvent` in `src/main/java/com/vdev/mcp_oracle/domain/model/QueryAuditEvent.java` to add nullable `connectionId` field (data-model.md §10)
- [ ] T044 [US4] Update `LoggingAuditAdapter` in `src/main/java/com/vdev/mcp_oracle/infrastructure/observability/LoggingAuditAdapter.java` to log `connectionId` in structured audit log entries
- [ ] T045 [US4] Update `MetricsAspect` in `src/main/java/com/vdev/mcp_oracle/infrastructure/observability/MetricsAspect.java` to inspect `ConnectionContext` arguments and tag metrics with `connection` (falling back to "none")
- [ ] T046 [US4] Integration test `ConcurrentConnectionIsolationIT` in `src/test/java/com/vdev/mcp_oracle/adapter/out/oracle/connection/ConcurrentConnectionIsolationIT.java` with virtual threads and multiple profiles verifying metric tags and audit logs under concurrency

**Checkpoint**: Multi-profile observability and concurrent isolation verified.

---

## Phase 7: User Story 5 - Backward Compatibility and Default Configuration (Priority: P3)

**Goal**: Bootstrap a default active connection profile from environment variables at startup so existing deployments and unmodified Spec 001 MCP clients continue functioning with zero manual reconfiguration.

**Independent Test**: Start application with standard legacy datasource environment variables, verify `"default"` profile is automatically created and activated, and invoke discovery/query tools without providing `connectionId`.

### Tests for User Story 5

- [ ] T047 [P] [US5] Unit test `DefaultConnectionProfileInitializerTest` in `src/test/java/com/vdev/mcp_oracle/infrastructure/config/DefaultConnectionProfileInitializerTest.java` verifying default profile registration and activation when environment properties exist, and graceful skip when absent

### Implementation for User Story 5

- [ ] T048 [US5] Implement `DefaultConnectionProfileInitializer` (`ApplicationRunner`) in `src/main/java/com/vdev/mcp_oracle/infrastructure/config/DefaultConnectionProfileInitializer.java` reading Spring datasource properties, registering `"default"` profile, and activating it (research.md §5)
- [ ] T049 [US5] Remove legacy `DataSourceConfig.java` in `src/main/java/com/vdev/mcp_oracle/infrastructure/config/DataSourceConfig.java` (superseded by `ConnectionManager` and `DefaultConnectionProfileInitializer`)
- [ ] T050 [US5] Integration test `BackwardCompatibilityIT` in `src/test/java/com/vdev/mcp_oracle/BackwardCompatibilityIT.java` verifying that legacy 001 tool invocations without `connectionId` execute seamlessly against the bootstrapped default profile

**Checkpoint**: 100% backward compatibility with Spec 001 verified.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Documentation updates, quickstart end-to-end scenario validation, and full test suite verification.

- [ ] T051 [P] Update `README.md` and architecture documentation with dynamic connection management and LLM provider tools
- [ ] T052 [P] Validate all manual and automated quickstart scenarios in `specs/002-dynamic-oracle-llm-config/quickstart.md`
- [ ] T053 Run full automated build and verification suite (`./mvnw clean verify`)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately.
- **Foundational (Phase 2)**: Depends on Setup (Phase 1) — BLOCKS all user stories.
- **User Story 1 (Phase 3 - P1)**: Depends on Foundational (Phase 2). Delivers MVP connection profile management.
- **User Story 2 (Phase 4 - P1)**: Depends on User Story 1 (Phase 3) and Foundational (Phase 2). Delivers active context selection and dynamic query/metadata routing.
- **User Story 3 (Phase 5 - P2)**: Depends on Foundational (Phase 2). Can execute in parallel with or after US1/US2 (completely decoupled subsystem).
- **User Story 4 (Phase 6 - P2)**: Depends on User Story 2 (Phase 4). Threads connection routing into audit logs and metrics.
- **User Story 5 (Phase 7 - P3)**: Depends on User Story 1 and 2 (Phase 3 & 4). Automates default startup bootstrap.
- **Polish (Phase 8)**: Depends on all user stories being complete.

### User Story Dependencies

```
Foundational (Phase 2)
  │
  ├───────────────────────────────┐
  ▼                               ▼
User Story 1 (P1 - MVP)     User Story 3 (P2 - LLM)
  │                               │
  ▼                               │
User Story 2 (P1 - Routing)       │
  │                               │
  ├───────────────┬───────────────┘
  ▼               ▼
User Story 4    User Story 5
(P2 - Observ.)  (P3 - Compat.)
  │               │
  └───────┬───────┘
          ▼
    Polish (Phase 8)
```

---

## Parallel Execution Opportunities

### User Story 1 (Phase 3)
```bash
# Tests can run in parallel:
T015: Unit test ConnectionManagementServiceTest in src/test/java/com/vdev/mcp_oracle/application/service/ConnectionManagementServiceTest.java
T016: Unit test ConnectionManagementToolsTest in src/test/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/ConnectionManagementToolsTest.java

# Ports, contracts, and tools can be implemented in parallel:
T017: Define connection use-case in-ports in src/main/java/com/vdev/mcp_oracle/application/port/in/
T019: Create MCP request/response contract records in src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/contract/
T020: Implement @Tool classes in src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/
```

### User Story 3 (Phase 5)
```bash
# Adapters and contracts can be written in parallel:
T038: Implement OpenAiConnectivityAdapter in src/main/java/com/vdev/mcp_oracle/adapter/out/llm/openai/OpenAiConnectivityAdapter.java
T039: Implement OllamaConnectivityAdapter in src/main/java/com/vdev/mcp_oracle/adapter/out/llm/ollama/OllamaConnectivityAdapter.java
T040: Create MCP request/response contracts in src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/contract/
T041: Implement LLM @Tool classes in src/main/java/com/vdev/mcp_oracle/adapter/in/mcp/tool/
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)
1. Complete Phase 1: Setup (dependencies & packages).
2. Complete Phase 2: Foundational (`Secret`, domain models, `ConnectionManager`, error mappers).
3. Complete Phase 3: User Story 1 (Register, Update, Remove, List, and Test connection profiles).
4. **STOP and VALIDATE**: Verify connection profile lifecycle and connectivity probe isolation independently.

### Incremental Delivery
1. Foundation + US1 → Connection profile registry and testing functional (MVP).
2. US2 → Dynamic connection switching & routing for all Oracle metadata and query tools.
3. US3 → Decoupled LLM provider configuration and connectivity testing.
4. US4 → Thread-safe multi-profile observability and metrics isolation.
5. US5 → Backward-compatible startup bootstrap from legacy environment variables.
6. Polish → Full test suite verification and documentation.
