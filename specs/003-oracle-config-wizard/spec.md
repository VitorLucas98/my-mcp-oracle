# Feature Specification: Oracle MCP Configuration Wizard

**Feature Branch**: `003-oracle-config-wizard`  
**Created**: 2026-09-01  
**Status**: Ready for Planning  
**Input**: User description: "Specification 003 — Oracle MCP Configuration Wizard: A guided web-based configuration wizard using Thymeleaf allowing users to configure and test Oracle Database connections and LLM provider settings, maintaining strict security and MCP tool compatibility."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Guided Oracle Database Configuration & Testing (Priority: P1)

As a database user or AI practitioner with limited technical knowledge of JDBC or connection pools,  
I want to configure and test an Oracle Database connection through an intuitive web form with clear labels and immediate validation,  
So that I can connect the MCP server to my Oracle database without manually editing configuration files or exposing credentials.

**Why this priority**: Establishing a valid, tested Oracle database connection is the foundational prerequisite for all MCP database querying operations.

**Independent Test**: Can be tested independently by launching the setup wizard, entering Oracle connection parameters (Host, Port, Service Name / SID, Username, Password, Schema), clicking "Test Connection", and verifying that successful connections allow continuing while failed connections display friendly, actionable error messages without exposing passwords or stack traces.

**Acceptance Scenarios**:

1. **Given** the application is in an unconfigured state, **When** the user accesses the web setup wizard, **Then** the Oracle database configuration form is presented with friendly field descriptions, sensible defaults (port 1521), and masked password input.
2. **Given** valid Oracle connection details, **When** the user clicks "Test Connection", **Then** the system establishes a test connection, verifies connectivity, closes test resources, and displays a clear success confirmation (`Connection successful. The Oracle database is available.`).
3. **Given** invalid or unreachable Oracle connection details (e.g., incorrect port or credentials), **When** the user tests or submits the connection, **Then** a friendly, non-technical failure message is displayed (`Unable to connect to the Oracle database. Check the host, port, service name, username and password.`), non-secret fields remain populated, passwords are not redisplayed, and progression to the next step remains blocked.
4. **Given** incomplete form fields (e.g., missing host or port), **When** the user attempts to submit or test the form, **Then** localized client- and server-side validation errors highlight the missing required fields before any database connection attempt.

---

### User Story 2 - Dynamic LLM Provider Configuration & Validation (Priority: P2)

As a user setting up AI-assisted workflows,  
I want to select and configure my preferred LLM provider (e.g., OpenAI, Anthropic, Google Gemini, Ollama, or OpenAI-compatible gateways) through dynamically adapting form fields,  
So that I can configure LLM connectivity without cognitive overload from irrelevant fields or hardcoded provider assumptions.

**Why this priority**: Configuring an LLM provider enables downstream AI integrations while accommodating both cloud and local LLM options (e.g., Ollama without mandatory API keys).

**Independent Test**: Can be tested independently after Oracle configuration by selecting different LLM providers, confirming that only relevant fields (e.g., Base URL and Model for Ollama; API Key and Model for OpenAI) are rendered, and validating provider configuration via a "Test Configuration" action.

**Acceptance Scenarios**:

1. **Given** the user has successfully configured Oracle and navigated to the LLM step, **When** the user selects an LLM provider from the dropdown, **Then** the form dynamically updates to display only the configuration fields required by that specific provider.
2. **Given** a local provider such as Ollama is selected, **When** the form updates, **Then** Base URL and Model fields are shown with sensible defaults (e.g., `http://localhost:11434`), and the API Key field is marked optional.
3. **Given** a cloud provider requiring credentials (e.g., OpenAI, Anthropic, Gemini), **When** the form updates, **Then** API Key (as a secret masked field) and Model selection/input are presented as mandatory.
4. **Given** valid LLM configuration parameters, **When** the user clicks "Test Configuration", **Then** the system performs lightweight validation/connectivity testing and returns a safe success confirmation (`LLM configuration is valid.`).
5. **Given** invalid LLM parameters (e.g., bad API key or unreachable Base URL), **When** the user clicks "Test Configuration", **Then** a safe error message is displayed without exposing provider SDK stack traces or secrets, and completion is prevented until resolved.

---

### User Story 3 - Guided Wizard Flow, Navigation Guards & Setup Completion (Priority: P3)

As a user progressing through the setup process,  
I want the wizard to enforce sequential prerequisite completion, preserve state across page reloads, and provide a clear completion summary,  
So that I cannot accidentally skip essential steps or lose my configuration progress.

**Why this priority**: Ensures robust user experience, prevents incomplete server initialization, and enforces fail-closed configuration state machine transitions (`NOT_CONFIGURED` → `DATABASE_CONFIGURED` → `LLM_CONFIGURED` → `READY`).

**Independent Test**: Can be tested by attempting direct URL navigation to `/setup/llm` or `/setup/complete` when prerequisites are unmet (verifying redirect to `/setup/database`), refreshing pages during setup to confirm state persistence, and completing the wizard to verify the summary dashboard and `READY` status transition.

**Acceptance Scenarios**:

1. **Given** Oracle is not yet configured, **When** the user attempts to directly access `/setup/llm` or `/setup/complete`, **Then** the application redirects the user to `/setup/database`.
2. **Given** Oracle is configured but LLM is not, **When** the user accesses `/setup/database`, **Then** the user can navigate forward to `/setup/llm` or adjust existing database parameters.
3. **Given** both Oracle and LLM configurations are valid, **When** the user finishes the wizard, **Then** the application transitions to the `READY` state and displays a confirmation summary showing green checkmarks for Oracle (Connected) and LLM (Configured) without disclosing any secret values.
4. **Given** an active wizard session, **When** the user refreshes the browser or navigates backward, **Then** the current step's valid non-sensitive configuration state is retained without data loss.

---

### User Story 4 - Seamless Runtime MCP Tool Integration & Credential Protection (Priority: P4)

As an MCP client (such as Claude Desktop, Claude Code, Roo Code, or OpenCode),  
I want the MCP server to immediately use the wizard-configured Oracle connection for read-only database tools,  
So that existing MCP tools (`list_tables`, `describe_table`, `find_columns`, `execute_query`) function seamlessly under strict Specification 001 security guarantees without credential leakage.

**Why this priority**: Bridges the web configuration experience to the core MCP server capabilities while preserving zero-trust read-only security constraints.

**Independent Test**: Can be tested by completing wizard setup, connecting an MCP client, invoking `list_tables` and `execute_query`, verifying that queries execute against the newly configured Oracle database, and confirming that non-SELECT operations are rejected and credentials never leak into MCP logs or responses.

**Acceptance Scenarios**:

1. **Given** the application has reached the `READY` setup state, **When** an MCP client invokes `list_tables`, `describe_table`, `find_columns`, or `execute_query`, **Then** the query executes against the active Oracle database connection established during setup.
2. **Given** any query executed via MCP tools, **When** a prohibited SQL operation (DML, DDL, PL/SQL, multi-statement) is submitted, **Then** the operation is rejected before touching the database, adhering strictly to Specification 001.
3. **Given** configured Oracle credentials and LLM API keys, **When** inspecting application logs, HTTP responses, MCP tool responses, or HTML output, **Then** no plain-text passwords, tokens, or stack traces are present.

---

### Edge Cases

- **Database Connection Timeout**: If the configured Oracle database host is unreachable or firewalled, the connection test must abort cleanly within a configurable timeout (e.g., 5 seconds) without hanging the web server or crashing the session.
- **Connection Resource Leaks**: Test connection attempts must strictly close all temporary sockets, statements, and connection handles, preventing connection exhaustion on the target database.
- **Concurrent Wizard Access / Race Conditions**: If multiple requests or simultaneous browser tabs attempt configuration, session management and state locking must ensure consistent state transitions without credential overwrite corruption.
- **Legacy Configuration Fallback**: If the server starts with pre-existing `spring.datasource.*` environment variables (Specification 001 mode), the system should recognize them as a default pre-configured profile or allow smooth adoption into the wizard.
- **Local Network / Self-Signed SSL for LLMs**: When connecting to custom OpenAI-compatible endpoints or local Ollama servers over HTTPS with private certificates or non-standard ports, clear connection diagnostics should be provided without exposing sensitive network internals.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST provide a guided web-based configuration wizard using server-side Thymeleaf templates and Spring MVC without requiring a single-page application (SPA) framework.
- **FR-002**: The wizard MUST implement an explicit setup lifecycle state machine (`NOT_CONFIGURED`, `DATABASE_CONFIGURED`, `LLM_CONFIGURED`, `READY`).
- **FR-003**: The Oracle configuration step MUST collect connection parameters: Connection Name, Host, Port (default 1521), Connection Type (Service Name vs SID), Service Name / SID, Username, Password (masked secret), and optional Schema.
- **FR-004**: The system MAY support advanced direct JDBC URL input as an optional alternate mode while keeping standard friendly fields as the primary experience.
- **FR-005**: The Oracle configuration step MUST provide an explicit "Test Connection" action that validates inputs, tests database connectivity in isolation, closes all test resources, and provides user-friendly success or failure feedback.
- **FR-006**: The system MUST enforce navigation guards preventing users from accessing subsequent wizard steps until previous prerequisites are validated and saved.
- **FR-007**: The LLM configuration step MUST support selectable providers including OpenAI, Anthropic, Google Gemini, Ollama, and OpenAI-compatible endpoints.
- **FR-008**: The LLM configuration form MUST dynamically adapt to display only the fields required for the selected provider (e.g., API Key, Base URL, Model).
- **FR-009**: The LLM configuration step MUST support local providers (e.g., Ollama) with optional API keys and configurable Base URLs and Models.
- **FR-010**: The LLM configuration step MUST support OpenAI-compatible gateways requiring Base URL, Model, and provider-dependent API keys.
- **FR-011**: The LLM configuration step MUST provide a "Test Configuration" action to validate provider connectivity and credentials via a lightweight check without exposing SDK stack traces on failure.
- **FR-012**: The wizard MUST provide a final Setup Completion page displaying a safe readiness summary (Oracle Connected, LLM Configured, Status Ready) without displaying sensitive credentials.
- **FR-013**: Upon reaching the `READY` state, the MCP server MUST make the configured Oracle connection available to all MCP tools (`list_tables`, `describe_table`, `find_columns`, `execute_query`).
- **FR-014**: The system MUST treat all passwords, API keys, and tokens as secrets: never logging them, never displaying them in plain text in HTML/JSON/URLs, and never returning them in error messages.
- **FR-015**: The system MUST implement backend validation as the authoritative boundary for all configuration fields, treating client-side validations strictly as UX enhancements.
- **FR-016**: The configuration web endpoints MUST include CSRF protection for all state-modifying requests.
- **FR-017**: The web interface MUST follow semantic HTML and accessibility standards (accessible labels, visible focus states, keyboard navigation, high-contrast indicators).
- **FR-018**: The system architecture MUST adhere to Hexagonal Architecture, exposing web controllers as input adapters that delegate to explicit application use cases without leaking JDBC, Oracle, or LLM SDK details into domain or controller layers.
- **FR-019**: All Specification 001 security controls (strict read-only enforcement, SQL parsing, schema/table authorization, query row/timeout limits, sensitive column masking, audit logging) MUST remain strictly enforced and unaltered.
- **FR-020**: The architecture MUST support named configuration profiles (e.g., `Default`, `Development`, `Homologation`) allowing future extension while operating with a single active profile in the initial implementation.

### Key Entities *(include if feature involves data)*

- **OracleConnectionConfig**: Represents the parameters required to connect to an Oracle database (Connection Name, Host, Port, Connection Type, Service Name/SID, Username, Password [Encrypted/Protected], Default Schema, Custom JDBC URL).
- **LlmProviderConfig**: Represents LLM provider settings (Provider Type, Display Name, API Key [Encrypted/Protected], Base URL, Selected Model, Organization/Project ID).
- **ProviderDefinition**: Metadata describing a supported LLM provider, its human-readable label, required/optional fields (requiresApiKey, requiresBaseUrl, requiresModel), and default endpoints/models.
- **WizardSetupState**: Represents the current phase and progress of the configuration wizard (`NOT_CONFIGURED`, `DATABASE_CONFIGURED`, `LLM_CONFIGURED`, `READY`) and active profile associations.
- **SetupSummary**: A sanitized view model presenting the active configuration status to the user and health endpoints without exposing any sensitive credentials.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Non-technical users can complete end-to-end database and LLM setup through the web wizard in under 3 minutes without consulting JDBC documentation or editing raw properties files.
- **SC-002**: 100% of invalid connection parameters (bad host, invalid port, bad credentials, unreachable LLM endpoint) are intercepted with clear, actionable error messages before reaching the final setup stage.
- **SC-003**: 0% credential leakage: Zero instances of plain-text passwords or API keys appear in application logs, browser URLs, HTML source attributes, or MCP JSON responses across all test suites.
- **SC-004**: Database connection tests complete and return user feedback in under 5 seconds, cleanly releasing 100% of test connection resources upon completion.
- **SC-005**: 100% backward compatibility with Specification 001: All existing MCP tools execute against the wizard-configured database with zero regressions in SQL validation, authorization, or read-only constraints.
- **SC-006**: Form validation and dynamic provider field switching function smoothly across desktop, notebook, and tablet screen resolutions (minimum viewport width 768px).

## Assumptions

- The configuration wizard is primarily accessed locally or within a trusted network environment where the user running the MCP server has authority to configure local database and LLM connections.
- The web wizard is served by the same Spring Boot process hosting the MCP server, running on a standard local port (e.g., 8080) with web MVC and Thymeleaf enabled.
- Database connectivity test requires the Oracle database instance to be network-accessible from the host machine running the Spring Boot application.
- LLM connectivity test performs a lightweight, low-cost API handshake (such as listing available models or sending a minimal token probe) when network access is available.
- Existing environment-based configuration from Specification 001 (e.g. `.env` / `spring.datasource.*`) can automatically populate the initial wizard state or serve as the default profile if present at startup.
