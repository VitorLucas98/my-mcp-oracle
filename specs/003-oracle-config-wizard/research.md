# Research: Oracle MCP Configuration Wizard

**Feature**: [Specification 003 — Oracle MCP Configuration Wizard](spec.md)  
**Branch**: `003-oracle-config-wizard`  
**Date**: 2026-09-01  

## Executive Summary

Specification 003 introduces a user-friendly, server-rendered configuration wizard built with Thymeleaf, Spring MVC, and vanilla CSS/JS. It allows non-technical administrators and developers to configure and test Oracle database connections and LLM providers without manually editing raw property files or risking credential leakage.

This research consolidates technology decisions, integration strategies, architectural patterns, and security guardrails to guide the implementation.

---

## Technical Decisions & Rationale

### 1. Web Technology & Template Engine: Thymeleaf + Spring MVC

- **Decision**: Use `spring-boot-starter-thymeleaf` and `spring-boot-starter-web` (Spring MVC) with server-rendered HTML5 templates and Vanilla CSS.
- **Rationale**:
  - Eliminates SPA toolchain complexity (Node/NPM/Vite build steps in Maven).
  - Keeps the MCP server as a lightweight single Spring Boot executable artifact.
  - Native Spring MVC form binding (`th:object`, `th:field`, `th:errors`) provides robust server-side validation error rendering.
  - Fully conforms to the project specification requirement to avoid frontend SPA frameworks.
- **Alternatives Considered**:
  - *React/Vue/Vite SPA*: Adds build complexity, separate runtime or bundle tooling, and unnecessary decoupling for a local 3-step configuration wizard.
  - *HTMX*: Useful, but vanilla Spring MVC form submissions with standard HTTP POST/redirect-after-post are simpler and sufficient for this 3-step linear flow.

### 2. Setup State & Wizard Lifecycle Management

- **Decision**: Implement a centralized, thread-safe `SetupStateService` backed by a `SetupStateRepository` that tracks the lifecycle:
  `NOT_CONFIGURED` → `DATABASE_CONFIGURED` → `LLM_CONFIGURED` → `READY`.
- **Rationale**:
  - The setup state must reflect true system readiness, not transient UI cookies or unvalidated session flags.
  - Navigation interceptor / guards (`SetupFlowInterceptor` or controller guards) can inspect the current setup state and enforce strict redirect rules (e.g., direct navigation to `/setup/llm` when `NOT_CONFIGURED` redirects to `/setup/database`).
  - Allows the application to initialize directly into `READY` when pre-existing environment variables (`spring.datasource.url` or active configuration profiles) are detected at startup.
- **Alternatives Considered**:
  - *Pure HTTP Session state*: Fragile across browser restarts and does not represent server-wide readiness for MCP tools.
  - *URL query params*: Insecure; could expose configuration parameters and allows trivial tampering.

### 3. Dynamic LLM Provider Field Rendering

- **Decision**: Use a metadata-driven `ProviderDefinitionRegistry` exposing provider metadata (`id`, `displayName`, `requiresApiKey`, `requiresBaseUrl`, `requiresModel`, `defaultBaseUrl`, `defaultModels`) combined with lightweight Vanilla JS in the Thymeleaf template to dynamically toggle field visibility and required attributes.
- **Rationale**:
  - Keeps provider rules centralized in the backend (Single Source of Truth) rather than duplicating conditional checks in HTML templates and controllers.
  - Provides instant, seamless UI responsiveness when switching between Ollama (Base URL + Model) and OpenAI/Anthropic/Gemini (API Key + Model) without full page reloads.
  - Progressive enhancement: Form submission performs authoritative server-side validation against the selected provider definition.
- **Alternatives Considered**:
  - *Server-side reload on change (`th:onchange="this.form.submit()"`)*: Clunky UX causing page flicker and potential loss of uncommitted input.
  - *Custom Web Components*: Overkill for a single dropdown toggle.

### 4. Oracle JDBC Connection Assembly & Safe Testing

- **Decision**: Provide standard user-friendly fields (Host, Port [1521], Connection Type [SERVICE_NAME vs SID], Service Name, SID, Username, Password, Schema) with an optional collapsible "Advanced Direct JDBC URL" toggle. Connection testing is performed via a dedicated `TestOracleConnectionUseCase` using an isolated `HikariDataSource` or direct `DriverManager` connection with a 5-second login timeout (`DriverManager.setLoginTimeout(5)`), executing `SELECT 1 FROM DUAL`, and immediately closing all resources.
- **Rationale**:
  - Prevents non-technical users from having to construct complex Oracle Thin JDBC URLs (`jdbc:oracle:thin:@//host:port/service_name` or `jdbc:oracle:thin:@host:port:sid`).
  - Enforces strict cleanup in `try-with-resources` blocks to avoid connection pool exhaustion or dangling sockets.
  - Returns safe, categorized messages (e.g. "Unable to connect to the Oracle database. Check the host, port, service name, username and password.") instead of raw `ORA-xxxxx` driver exception stack traces.
- **Alternatives Considered**:
  - *Testing with the main application DataSource pool*: Risk of polluting or exhausting main pool threads before configuration is validated.

### 5. Credential & Secret Protection

- **Decision**: Encapsulate all database passwords and LLM API keys in the domain `Secret` value object, utilizing masked input fields (`type="password"`), non-redisplay on validation errors, and custom `toString()` masking (`[PROTECTED]`).
- **Rationale**:
  - Prevents secrets from appearing in log statements, stack traces, Thymeleaf debug attributes, HTTP redirect query strings, or JSON serialization.
  - Adheres strictly to Constitution Principle I (Security First) and Principle XIV (Configuration and Secrets).

### 6. CSRF & Session Security

- **Decision**: Enable Spring Security CSRF tokens for all state-modifying POST requests in Thymeleaf (`th:action` automatically injects `_csrf` hidden input), while keeping MCP stdio transport unhindered.
- **Rationale**:
  - Protects local configuration endpoints from malicious cross-origin requests while the wizard is running locally.

---

## Resolved Clarifications & Constraints

| Area | Resolution | Impact |
|---|---|---|
| **Supported LLM Providers** | OpenAI, Anthropic, Google Gemini, Ollama, OpenAI-Compatible | Extensible via `LlmProviderType` enum and `ProviderDefinitionRegistry`. |
| **Default Oracle Port** | 1521 | Pre-populated in form defaults. |
| **Startup Behavior** | If `spring.datasource.url` is present, initialize default profile and mark database as configured. | Preserves 100% backward compatibility with Specification 001. |
| **Navigation Guard** | Interceptor / Controller redirect rules based on `SetupStateService`. | Prevents bypassing prerequisite wizard steps. |
| **Visual Styling** | Clean, modern Vanilla CSS design system with curated color palette, subtle gradients, and semantic accessible HTML. | Independent visual identity respecting non-copying constraints. |
