# Implementation Plan: Oracle MCP Configuration Wizard

**Branch**: `003-oracle-config-wizard` | **Date**: 2026-09-01 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/003-oracle-config-wizard/spec.md`

---

## Summary

Specification 003 introduces a user-friendly, server-rendered configuration wizard using Thymeleaf, Spring MVC, and vanilla CSS. It allows non-technical users to configure and test Oracle Database connections and LLM provider integrations without manually editing configuration files or exposing credentials.

The implementation builds on the Hexagonal Architecture and security foundations established in Specifications 001 and 002. It introduces a dedicated setup state machine (`NOT_CONFIGURED` → `DATABASE_CONFIGURED` → `LLM_CONFIGURED` → `READY`), isolated test-connection ports, metadata-driven LLM provider dynamic forms, and comprehensive navigation guards while preserving 100% of the existing MCP tool contracts and security guarantees.

---

## Technical Context

**Language/Version**: Java 21 (LTS)  
**Primary Dependencies**: Spring Boot 4.1.1 (`spring-boot-starter-web`, `spring-boot-starter-thymeleaf`, `spring-boot-starter-validation`, `spring-boot-starter-jdbc`), Spring AI 2.0.1 (`spring-ai-starter-mcp-server`, `spring-ai-openai`, `spring-ai-ollama`), Oracle JDBC (`ojdbc11` 23.8), JSqlParser 4.9, HikariCP  
**Storage**: In-memory thread-safe `SetupStateRepository` and `ConnectionProfileRepository` with automatic backward-compatible hydration from `spring.datasource.*` environment variables  
**Testing**: JUnit 5, Mockito, AssertJ, Spring Boot Test (`MockMvc` for web wizard flows), Testcontainers (`testcontainers-oracle-free`)  
**Target Platform**: Cross-platform JVM (Linux, macOS, Windows), Docker containerized runtime  
**Project Type**: Server application (MCP Server + Embedded Web Configuration Wizard)  
**Performance Goals**: Connection test feedback < 5s; page render latency < 50ms; 0 thread/connection resource leaks on failed attempts  
**Constraints**: Zero plain-text credentials in logs, URLs, HTML attributes, or JSON responses; strict fail-closed navigation guards; no SPA framework or NPM build toolchain required  
**Scale/Scope**: Local/single-instance server with support for multiple configuration profiles; 3-step linear wizard flow (Database → LLM → Complete)  

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Gate | Status | Architectural Compliance Notes |
|---|:---:|---|
| **I. Segurança em Primeiro Lugar** | PASS | All passwords and API keys wrapped in `Secret`; no plain-text credentials in HTML, URLs, logs, or metrics. Authoritative backend validation. |
| **II. Arquitetura Hexagonal** | PASS | `adapter.in.web.setup` acts as an inbound adapter invoking explicit application use cases (`SaveOracleConnectionUseCase`, etc.) without leaking MVC/Thymeleaf into domain or core application. |
| **III. Acesso Somente Leitura** | PASS | Connection testing executes only benign `SELECT 1 FROM DUAL`; zero DML/DDL execution paths exist. |
| **IV. MCP como Fronteira** | PASS | MCP tools and Web controllers share the application core; MCP contracts remain completely unchanged. |
| **V. Casos de Uso Explícitos** | PASS | Dedicated use cases for each step (`GetSetupStatusUseCase`, `SaveOracleConnectionUseCase`, `TestOracleConnectionUseCase`, `SaveLlmProviderUseCase`, `TestLlmProviderUseCase`, `CompleteSetupUseCase`). |
| **VI. Isolamento Oracle** | PASS | Oracle JDBC URL construction and connection test handling stay confined to `adapter.out.oracle` behind `OracleConnectivityPort`. |
| **VII. Defesa em Profundidade** | PASS | Client-side validation + server-side Bean Validation + domain constraints + CSRF protection + isolated test connection lifecycle. |
| **XII. Java Moderno** | PASS | Java 21 records for domain models, sealed interfaces where applicable, pattern matching. |
| **XIII. Spring Boot & Spring AI** | PASS | Framework features used strictly at adapter layer; domain and use cases remain free of framework annotations/types. |
| **XIV. Configuração e Segredos** | PASS | Sensitive fields masked (`[PROTECTED]`), no hardcoded secrets, smooth fallback to environment variables. |
| **XV. Código Limpo e SOLID** | PASS | Single Responsibility Principle respected across controllers, services, repositories, and adapters. |
| **XVI. Tratamento de Erros** | PASS | User-friendly, localized error translation; internal driver stack traces never exposed to UI. |
| **XVII. Estabilidade de Contratos** | PASS | MCP tool definitions (`list_tables`, `describe_table`, `find_columns`, `execute_query`) remain unchanged. |
| **XIX. Reprodutibilidade** | PASS | Zero extra build prerequisites (pure Maven build, embedded Thymeleaf). |

---

## Project Structure

### Documentation (this feature)

```text
specs/003-oracle-config-wizard/
├── spec.md              # Feature specification
├── plan.md              # This implementation plan
├── research.md          # Technology decisions and architectural rationale
├── data-model.md        # Entities, state transitions, and view models
├── quickstart.md        # End-to-end validation guide
├── contracts/           # Web routes, application ports, provider metadata
│   ├── web-routes-and-endpoints.md
│   ├── use-cases-and-ports.md
│   └── provider-definitions.json
└── checklists/
    └── requirements.md  # Spec quality checklist
```

### Source Code (repository layout)

```text
src/main/java/com/vdev/mcp_oracle/
├── domain/
│   ├── model/
│   │   ├── SetupState.java                   # [NEW] Lifecycle enum (NOT_CONFIGURED, DATABASE_CONFIGURED, etc.)
│   │   ├── OracleConnectionProfile.java      # Connection configuration domain record
│   │   ├── OracleConnectionType.java         # [NEW] SERVICE_NAME, SID, DIRECT_URL
│   │   ├── LlmProviderProfile.java           # LLM configuration domain record
│   │   ├── LlmProviderType.java              # LLM provider type enum
│   │   ├── ProviderDefinition.java           # [NEW] Provider capabilities and field metadata
│   │   ├── SetupSummary.java                 # [NEW] Sanitized status projection
│   │   ├── ConnectionTestOutcome.java        # DB test result record
│   │   ├── LlmTestOutcome.java               # LLM test result record
│   │   └── Secret.java                       # Value object masking sensitive credentials
│   └── exception/
│       └── SetupStateException.java          # [NEW] Invalid state transition exception
│
├── application/
│   ├── port/
│   │   ├── in/setup/
│   │   │   ├── GetSetupStatusUseCase.java        # [NEW] Status & state query
│   │   │   ├── SaveOracleConnectionUseCase.java  # [NEW] Save DB profile & advance state
│   │   │   ├── TestOracleConnectionUseCase.java  # [NEW] Test Oracle DB connection
│   │   │   ├── SaveLlmProviderUseCase.java       # [NEW] Save LLM profile & advance state
│   │   │   ├── TestLlmProviderUseCase.java       # [NEW] Test LLM provider connectivity
│   │   │   └── CompleteSetupUseCase.java         # [NEW] Finalize setup & activate MCP
│   │   └── out/setup/
│   │       ├── SetupStateRepositoryPort.java     # [NEW] State persistence port
│   │       ├── OracleConnectivityPort.java       # [NEW] Isolated DB connectivity test port
│   │       └── LlmConnectivityPort.java          # [NEW] Isolated LLM connectivity test port
│   └── service/setup/
│       ├── SetupStateService.java            # [NEW] Manages state machine & summary
│       ├── OracleSetupService.java           # [NEW] DB connection handling & testing
│       └── LlmSetupService.java              # [NEW] LLM provider handling & testing
│
├── adapter/
│   ├── in/
│   │   ├── mcp/                              # Existing MCP tool adapters
│   │   └── web/setup/
│   │       ├── DatabaseSetupController.java  # [NEW] GET/POST /setup/database
│   │       ├── LlmSetupController.java       # [NEW] GET/POST /setup/llm
│   │       ├── SetupCompletionController.java# [NEW] GET/POST /setup/complete & /setup/finish
│   │       ├── SetupStatusRestController.java# [NEW] GET /api/v1/setup/status
│   │       ├── interceptor/
│   │       │   └── SetupNavigationInterceptor.java # [NEW] State guard redirects
│   │       └── model/
│   │           ├── OracleSetupForm.java      # [NEW] Form backing bean with Bean Validation
│   │           └── LlmSetupForm.java         # [NEW] Form backing bean with Bean Validation
│   └── out/
│       ├── oracle/
│       │   ├── OracleConnectivityAdapter.java # [NEW] Lightweight test connection runner
│       │   └── DynamicDataSourceManager.java  # Dynamic HikariDataSource lifecycle
│       ├── llm/
│       │   ├── LlmConnectivityAdapter.java    # [NEW] Lightweight LLM validation adapter
│       │   └── ProviderDefinitionRegistry.java# [NEW] Exposes provider metadata
│       └── state/
│           └── InMemorySetupStateRepository.java # [NEW] Thread-safe in-memory state repository
│
└── infrastructure/
    ├── config/
    │   ├── WebMvcConfig.java                 # [NEW] Interceptors & static resource config
    │   └── SecurityConfig.java               # [NEW] CSRF protection & endpoint security
    └── exception/
        └── GlobalWebExceptionHandler.java    # [NEW] User-friendly web exception handling

src/main/resources/
├── static/
│   ├── css/
│   │   ├── base.css                          # [NEW] Design tokens, typography, layout
│   │   └── wizard.css                        # [NEW] Stepper, forms, cards, status alerts
│   └── js/
│       └── wizard.js                         # [NEW] Dynamic provider field toggle & UX
└── templates/
    ├── fragments/
    │   ├── layout.html                       # [NEW] Base HTML5 skeleton & navbar
    │   ├── stepper.html                      # [NEW] 3-step progress component
    │   └── alerts.html                       # [NEW] Safe feedback messages & badges
    └── setup/
        ├── database.html                     # [NEW] Step 1: Oracle connection form & test
        ├── llm.html                          # [NEW] Step 2: Dynamic LLM provider form & test
        └── complete.html                     # [NEW] Step 3: Confirmation & summary dashboard
```

---

## Complexity Tracking

*No constitutional violations identified. No complexity exceptions required.*
