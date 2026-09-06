# Tasks: Oracle MCP Configuration Wizard

**Input**: Design documents from `specs/003-oracle-config-wizard/` (`spec.md`, `plan.md`, `research.md`, `data-model.md`, `contracts/`, `quickstart.md`)

**Prerequisites**: `spec.md`, `plan.md`, `data-model.md`, `contracts/`

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (`[US1]`, `[US2]`, `[US3]`, `[US4]`)
- Include exact file paths in descriptions

---

## Phase 1: Setup (Dependencies & Web Starter Infrastructure)

**Purpose**: Add required Maven web/validation dependencies and base configuration.

- [X] T001 Add `spring-boot-starter-web`, `spring-boot-starter-thymeleaf`, and `spring-boot-starter-validation` dependencies in `pom.xml`
- [X] T002 [P] Configure Thymeleaf cache and Web MVC resource handling in `src/main/resources/application.properties`
- [X] T003 [P] Create base design system stylesheet tokens in `src/main/resources/static/css/base.css`
- [X] T004 [P] Create wizard UI styling (stepper, forms, badges, alert cards) in `src/main/resources/static/css/wizard.css`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core domain models, state machine, repository ports, and shared UI layout that MUST be complete before user stories can be implemented.

**⚠️ CRITICAL**: Foundational phase must be complete before User Stories begin.

- [X] T005 [P] Create `SetupState` enum (`NOT_CONFIGURED`, `DATABASE_CONFIGURED`, `LLM_CONFIGURED`, `READY`) in `src/main/java/com/vdev/mcp_oracle/domain/model/SetupState.java`
- [X] T006 [P] Create `SetupStateException` domain exception in `src/main/java/com/vdev/mcp_oracle/domain/exception/SetupStateException.java`
- [X] T007 [P] Create `SetupSummary` sanitized projection record in `src/main/java/com/vdev/mcp_oracle/domain/model/SetupSummary.java`
- [X] T008 [P] Create `SetupStateRepositoryPort` outbound port in `src/main/java/com/vdev/mcp_oracle/application/port/out/setup/SetupStateRepositoryPort.java`
- [X] T009 [P] Create `GetSetupStatusUseCase` inbound port in `src/main/java/com/vdev/mcp_oracle/application/port/in/setup/GetSetupStatusUseCase.java`
- [X] T010 Implement thread-safe `InMemorySetupStateRepository` adapter with environment variable auto-detection in `src/main/java/com/vdev/mcp_oracle/adapter/out/state/InMemorySetupStateRepository.java`
- [X] T011 Implement `SetupStateService` handling state transitions and summary derivation in `src/main/java/com/vdev/mcp_oracle/application/service/setup/SetupStateService.java`
- [X] T012 [P] Create reusable Thymeleaf layout fragment skeleton in `src/main/resources/templates/fragments/layout.html`
- [X] T013 [P] Create 3-step progress stepper component in `src/main/resources/templates/fragments/stepper.html`
- [X] T014 [P] Create accessible alert and status feedback fragments in `src/main/resources/templates/fragments/alerts.html`
- [X] T015 Implement `GlobalWebExceptionHandler` translating uncaught exceptions into safe web error views in `src/main/java/com/vdev/mcp_oracle/infrastructure/exception/GlobalWebExceptionHandler.java`

**Checkpoint**: Foundation ready - Domain lifecycle, ports, state repository, and shared UI layout available.

---

## Phase 3: User Story 1 - Guided Oracle Database Configuration & Testing (Priority: P1) 🎯 MVP

**Goal**: Allow users to input Oracle connection parameters via a friendly web form, test database connectivity in isolation, and save valid profiles.

**Independent Test**: Launch the wizard, access `/setup/database`, fill in Oracle credentials, click "Test Connection" to verify feedback within 5s, and click "Save & Continue" to transition state to `DATABASE_CONFIGURED`.

### Tests for User Story 1
- [X] T016 [P] [US1] Unit test `OracleConnectionProfile` JDBC URL generation in `src/test/java/com/vdev/mcp_oracle/domain/model/OracleConnectionProfileTest.java`
- [X] T017 [P] [US1] Unit test `OracleSetupService` test connection and save logic in `src/test/java/com/vdev/mcp_oracle/application/service/setup/OracleSetupServiceTest.java`
- [X] T018 [P] [US1] Controller test for `DatabaseSetupController` (`GET /setup/database`, `POST /setup/database/test`, `POST /setup/database/save`) in `src/test/java/com/vdev/mcp_oracle/adapter/in/web/setup/DatabaseSetupControllerTest.java`

### Implementation for User Story 1
- [X] T019 [P] [US1] Create `OracleConnectionType` enum (`SERVICE_NAME`, `SID`, `DIRECT_URL`) in `src/main/java/com/vdev/mcp_oracle/domain/model/OracleConnectionType.java`
- [X] T020 [P] [US1] Update `OracleConnectionProfile` record to support `OracleConnectionType`, `serviceName`, `sid`, and `buildJdbcUrl()` in `src/main/java/com/vdev/mcp_oracle/domain/model/OracleConnectionProfile.java`
- [X] T021 [P] [US1] Create `SaveOracleConnectionUseCase` inbound port in `src/main/java/com/vdev/mcp_oracle/application/port/in/setup/SaveOracleConnectionUseCase.java`
- [X] T022 [P] [US1] Create `TestOracleConnectionUseCase` inbound port in `src/main/java/com/vdev/mcp_oracle/application/port/in/setup/TestOracleConnectionUseCase.java`
- [X] T023 [P] [US1] Create `OracleConnectivityPort` outbound port in `src/main/java/com/vdev/mcp_oracle/application/port/out/setup/OracleConnectivityPort.java`
- [X] T024 [US1] Implement `OracleConnectivityAdapter` with isolated DataSource connection test and 5s login timeout in `src/main/java/com/vdev/mcp_oracle/adapter/out/oracle/OracleConnectivityAdapter.java`
- [X] T025 [US1] Implement `OracleSetupService` handling Oracle connection testing and persistence in `src/main/java/com/vdev/mcp_oracle/application/service/setup/OracleSetupService.java`
- [X] T026 [P] [US1] Create `OracleSetupForm` backing bean with Bean Validation annotations in `src/main/java/com/vdev/mcp_oracle/adapter/in/web/setup/model/OracleSetupForm.java`
- [X] T027 [US1] Implement `DatabaseSetupController` handling `GET /setup/database`, `POST /setup/database/test`, and `POST /setup/database/save` in `src/main/java/com/vdev/mcp_oracle/adapter/in/web/setup/DatabaseSetupController.java`
- [X] T028 [US1] Create `setup/database.html` Thymeleaf template with standard fields, advanced JDBC URL toggle, test action, and validation badges in `src/main/resources/templates/setup/database.html`

**Checkpoint**: User Story 1 complete - Users can configure, test, and save Oracle connections via the web UI.

---

## Phase 4: User Story 2 - Dynamic LLM Provider Configuration & Validation (Priority: P2)

**Goal**: Allow users to select an LLM provider (OpenAI, Anthropic, Gemini, Ollama, OpenAI-compatible), dynamically display only relevant fields, validate configuration, and test provider connectivity.

**Independent Test**: Navigate to `/setup/llm`, change provider selection to verify dynamic field toggling, test provider credentials, and submit valid settings to advance to `LLM_CONFIGURED`.

### Tests for User Story 2
- [X] T029 [P] [US2] Unit test `ProviderDefinitionRegistry` metadata retrieval in `src/test/java/com/vdev/mcp_oracle/adapter/out/llm/ProviderDefinitionRegistryTest.java`
- [X] T030 [P] [US2] Unit test `LlmSetupService` test connection and save logic in `src/test/java/com/vdev/mcp_oracle/application/service/setup/LlmSetupServiceTest.java`
- [X] T031 [P] [US2] Controller test for `LlmSetupController` (`GET /setup/llm`, `POST /setup/llm/test`, `POST /setup/llm/save`) in `src/test/java/com/vdev/mcp_oracle/adapter/in/web/setup/LlmSetupControllerTest.java`

### Implementation for User Story 2
- [X] T032 [P] [US2] Create `ProviderDefinition` domain record in `src/main/java/com/vdev/mcp_oracle/domain/model/ProviderDefinition.java`
- [X] T033 [P] [US2] Create `SaveLlmProviderUseCase` inbound port in `src/main/java/com/vdev/mcp_oracle/application/port/in/setup/SaveLlmProviderUseCase.java`
- [X] T034 [P] [US2] Create `TestLlmProviderUseCase` inbound port in `src/main/java/com/vdev/mcp_oracle/application/port/in/setup/TestLlmProviderUseCase.java`
- [X] T035 [P] [US2] Create `LlmConnectivityPort` outbound port in `src/main/java/com/vdev/mcp_oracle/application/port/out/setup/LlmConnectivityPort.java`
- [X] T036 [US2] Implement `ProviderDefinitionRegistry` loading provider metadata from `contracts/provider-definitions.json` in `src/main/java/com/vdev/mcp_oracle/adapter/out/llm/ProviderDefinitionRegistry.java`
- [X] T037 [US2] Implement `LlmConnectivityAdapter` performing lightweight provider handshakes in `src/main/java/com/vdev/mcp_oracle/adapter/out/llm/LlmConnectivityAdapter.java`
- [X] T038 [US2] Implement `LlmSetupService` handling LLM validation, test connectivity, and state updates in `src/main/java/com/vdev/mcp_oracle/application/service/setup/LlmSetupService.java`
- [X] T039 [P] [US2] Create `LlmSetupForm` backing bean with dynamic validation rules in `src/main/java/com/vdev/mcp_oracle/adapter/in/web/setup/model/LlmSetupForm.java`
- [X] T040 [US2] Implement `LlmSetupController` handling `GET /setup/llm`, `POST /setup/llm/test`, and `POST /setup/llm/save` in `src/main/java/com/vdev/mcp_oracle/adapter/in/web/setup/LlmSetupController.java`
- [X] T041 [US2] Create dynamic field switching JavaScript in `src/main/resources/static/js/wizard.js`
- [X] T042 [US2] Create `setup/llm.html` Thymeleaf template supporting dynamic provider selection, model suggestions, and test actions in `src/main/resources/templates/setup/llm.html`

**Checkpoint**: User Story 2 complete - Dynamic LLM provider configuration and testing fully operational.

---

## Phase 5: User Story 3 - Guided Wizard Flow, Navigation Guards & Setup Completion (Priority: P3)

**Goal**: Enforce step-by-step navigation guards, manage root redirects, prevent skipping incomplete steps, and provide a clear completion dashboard that finalizes setup into the `READY` state.

**Independent Test**: Attempt unauthorized direct access to `/setup/llm` or `/setup/complete` from an unconfigured session (verifying redirect to `/setup/database`), complete both steps, verify safe summary cards, and trigger `/setup/finish` to reach `READY`.

### Tests for User Story 3
- [ ] T043 [P] [US3] Unit test `SetupNavigationInterceptor` redirect rules in `src/test/java/com/vdev/mcp_oracle/adapter/in/web/setup/interceptor/SetupNavigationInterceptorTest.java`
- [ ] T044 [P] [US3] Controller test for `SetupCompletionController` and root setup redirects in `src/test/java/com/vdev/mcp_oracle/adapter/in/web/setup/SetupCompletionControllerTest.java`
- [ ] T045 [P] [US3] Integration test for `SetupStatusRestController` (`GET /api/v1/setup/status`) in `src/test/java/com/vdev/mcp_oracle/adapter/in/web/setup/SetupStatusRestControllerTest.java`

### Implementation for User Story 3
- [ ] T046 [P] [US3] Create `CompleteSetupUseCase` inbound port in `src/main/java/com/vdev/mcp_oracle/application/port/in/setup/CompleteSetupUseCase.java`
- [ ] T047 [US3] Implement `CompleteSetupUseCase` in `SetupStateService` to validate prerequisites and transition state to `READY` in `src/main/java/com/vdev/mcp_oracle/application/service/setup/SetupStateService.java`
- [ ] T048 [US3] Implement `SetupNavigationInterceptor` enforcing prerequisite check redirects in `src/main/java/com/vdev/mcp_oracle/adapter/in/web/setup/interceptor/SetupNavigationInterceptor.java`
- [ ] T049 [US3] Configure `WebMvcConfig` to register `SetupNavigationInterceptor` for `/setup/**` routes in `src/main/java/com/vdev/mcp_oracle/infrastructure/config/WebMvcConfig.java`
- [ ] T050 [US3] Implement `SetupCompletionController` handling `GET /`, `GET /setup`, `GET /setup/complete`, and `POST /setup/finish` in `src/main/java/com/vdev/mcp_oracle/adapter/in/web/setup/SetupCompletionController.java`
- [ ] T051 [US3] Implement `SetupStatusRestController` exposing `GET /api/v1/setup/status` in `src/main/java/com/vdev/mcp_oracle/adapter/in/web/setup/SetupStatusRestController.java`
- [ ] T052 [US3] Create `setup/complete.html` Thymeleaf template displaying safe status badges, connection summaries, and activation button in `src/main/resources/templates/setup/complete.html`

**Checkpoint**: User Story 3 complete - Guided wizard flow, navigation security, and completion flow fully operational.

---

## Phase 6: User Story 4 - Seamless Runtime MCP Tool Integration & Credential Protection (Priority: P4)

**Goal**: Connect the wizard-configured active Oracle connection to the MCP tool execution pipeline while ensuring zero credential exposure across logs, HTML, JSON responses, and HTTP session data.

**Independent Test**: Complete setup via the wizard, invoke `list_tables` and `execute_query` MCP tools against the configured database, verify successful query execution, and audit all logs and responses for 0% secret leakage.

### Tests for User Story 4
- [ ] T053 [P] [US4] Security test verifying zero plain-text passwords or API keys in logs, JSON responses, or HTML attributes in `src/test/java/com/vdev/mcp_oracle/infrastructure/security/CredentialConcealmentTest.java`
- [ ] T054 [P] [US4] Integration test verifying MCP tools execute queries using wizard-configured profile in `src/test/java/com/vdev/mcp_oracle/adapter/in/mcp/WizardConfiguredMcpExecutionIT.java`
- [ ] T055 [P] [US4] Security regression test verifying all Specification 001 read-only restrictions on wizard-configured connection in `src/test/java/com/vdev/mcp_oracle/infrastructure/security/WizardSecurityPolicyRegressionIT.java`

### Implementation for User Story 4
- [ ] T056 [US4] Implement dynamic DataSource provider lookup in `DynamicDataSourceManager` backed by active profile in `src/main/java/com/vdev/mcp_oracle/adapter/out/oracle/DynamicDataSourceManager.java`
- [ ] T057 [US4] Configure CSRF protection and endpoint security in `src/main/java/com/vdev/mcp_oracle/infrastructure/config/SecurityConfig.java`
- [ ] T058 [US4] Update MCP query execution pipeline to resolve the active connection profile from `SetupStateService` in `src/main/java/com/vdev/mcp_oracle/application/service/query/ExecuteQueryService.java`
- [ ] T059 [US4] Verify and sanitize all audit and error log formatters in `src/main/java/com/vdev/mcp_oracle/infrastructure/observability/LoggingQueryAuditListener.java`

**Checkpoint**: User Story 4 complete - MCP server securely executes queries against the wizard-configured database without credential leaks.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: End-to-end quickstart validation, documentation updates, and build verification.

- [ ] T060 [P] Update `README.md` and `README.pt-BR.md` with Web Setup Wizard instructions, supported LLM providers, and MCP client setup
- [ ] T061 [P] Verify responsive design and accessibility on desktop, notebook, and tablet viewports
- [ ] T062 Execute end-to-end validation scenarios documented in `specs/003-oracle-config-wizard/quickstart.md`
- [ ] T063 Run `./mvnw clean verify` to ensure build, unit tests, and integration tests all pass without regressions

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies - can start immediately.
- **Foundational (Phase 2)**: Depends on Phase 1 completion - **BLOCKS** all user stories.
- **User Stories (Phase 3–6)**: Depend on Phase 2 completion.
  - **User Story 1 (P1)**: Foundation ready → implements Oracle configuration & testing.
  - **User Story 2 (P2)**: Foundation ready → implements LLM provider configuration & testing.
  - **User Story 3 (P3)**: Depends on US1 and US2 models/services → implements navigation guards, stepper flow, and completion dashboard.
  - **User Story 4 (P4)**: Depends on US1, US2, and US3 → binds active wizard configuration to runtime MCP tool execution and verifies security.
- **Polish (Phase 7)**: Depends on all user stories being complete.

### Parallel Opportunities

- In Phase 1: `T002`, `T003`, `T004` can run in parallel after `T001`.
- In Phase 2: Domain models, exceptions, records, and ports (`T005`, `T006`, `T007`, `T008`, `T009`, `T012`, `T013`, `T014`) can be created in parallel.
- In User Story 1: Tests (`T016`, `T017`, `T018`), domain models (`T019`, `T020`), and ports (`T021`, `T022`, `T023`, `T026`) can run in parallel before adapter/service implementation.
- In User Story 2: Tests (`T029`, `T030`, `T031`), records (`T032`), and ports (`T033`, `T034`, `T035`, `T039`) can run in parallel.
- In User Story 3: Tests (`T043`, `T044`, `T045`) and ports (`T046`) can run in parallel.
- In User Story 4: Security test suites (`T053`, `T054`, `T055`) can run in parallel.

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete **Phase 1: Setup** (dependencies & styling tokens).
2. Complete **Phase 2: Foundational** (domain lifecycle, state repository, base layout).
3. Complete **Phase 3: User Story 1** (Oracle configuration form & connection test).
4. **Validate MVP**: Test `/setup/database` independently.

### Incremental Delivery

1. Foundation + US1 (Oracle Setup MVP) → Test independently.
2. Add US2 (Dynamic LLM Provider Setup) → Test independently.
3. Add US3 (Wizard Navigation Guards & Setup Completion) → Test full wizard flow.
4. Add US4 (MCP Runtime Integration & Credential Protection) → Validate MCP queries and security.
5. Final Polish & Quickstart validation (`./mvnw clean verify`).
