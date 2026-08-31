# Feature Specification: Dynamic Oracle Database and LLM Configuration

**Feature Branch**: `002-dynamic-oracle-llm-config`

**Created**: 2026-08-31

**Status**: Draft

**Input**: User description: "Specify 002 — Configuração Dinâmica de Oracle e LLM. Evoluir o Oracle MCP Server para funcionar como uma ferramenta genérica de acesso a bancos Oracle, permitindo que o usuário configure dinamicamente conexões Oracle (perfis de conexão, teste de conectividade, troca de conexão ativa, isolamento entre pools e metadados, segurança de credenciais) e provedores de LLM (OpenAI, Anthropic, Gemini, Ollama, OpenAI-compatible, teste de LLM, proteção de API keys, desacoplamento do núcleo Oracle), preservando integralmente todas as garantias de segurança e ferramentas da especificação 001."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Configure and Test Oracle Connection Profiles (Priority: P1)

A database user or developer wants to define connection parameters (host, port, service name or SID, username, password, or direct connection string) for any compatible Oracle database and verify connectivity before running discovery or queries, so that they can connect to different environments (e.g., development, test, staging) without modifying server source code or restarting the application.

**Why this priority**: Without the ability to define and validate connection parameters dynamically, the system remains tied to a single static database instance. This capability establishes the foundation for multi-database reusability.

**Independent Test**: Can be fully tested by creating a connection profile with valid credentials and requesting connectivity verification (receiving a successful status with database type confirmation), and by creating a profile with invalid credentials or unreachable host and receiving a safe, sanitized failure message without leaking raw network errors or credentials.

**Acceptance Scenarios**:

1. **Given** valid connection parameters (host, port, service name/SID or connection string, username, and password), **When** a user creates a new database connection profile, **Then** the system registers the profile safely without exposing or logging the plaintext password.
2. **Given** an existing or candidate connection profile, **When** the user requests a connectivity test, **Then** the system establishes a temporary validation probe and reports success along with database product identification.
3. **Given** invalid connection parameters (wrong password, nonexistent service, or unreachable network), **When** the user requests a connectivity test, **Then** the system returns a safe failure indicator and high-level error classification without exposing database stack traces, raw error codes, or connection strings.
4. **Given** an existing connection profile, **When** the user removes or updates it, **Then** the system releases any underlying allocated resources (e.g., connection pools) and removes or updates the profile definition.

---

### User Story 2 - Select Active Database Context and Route Operations Dynamically (Priority: P1)

An AI client or user interacting with multiple configured Oracle databases wants to select which database profile is active, so that subsequent discovery operations (`list_tables`, `describe_table`, `find_columns`) and read-only query executions (`execute_query`) operate strictly against the selected database and return isolated, accurate results.

**Why this priority**: Core operations must dynamically target the intended database instance. If a user switches from Development to Staging, all subsequent metadata and query operations must reflect the new target immediately and completely.

**Independent Test**: Can be fully tested by configuring two distinct database profiles (Database A and Database B), activating Database A and listing tables, then activating Database B and listing tables, verifying that the results of each operation correspond strictly to the active database without cross-contamination.

**Acceptance Scenarios**:

1. **Given** multiple configured database profiles, **When** a user sets Profile A as active, **Then** all subsequent metadata discovery and query execution operations target Profile A.
2. **Given** Profile A is currently active, **When** the user switches the active profile to Profile B, **Then** subsequent operations immediately target Profile B, and cached metadata or session state from Profile A is not returned for Profile B requests.
3. **Given** no active connection profile is selected or available, **When** a user invokes a metadata discovery or query execution tool, **Then** the system returns a safe error indicating that no active database connection is configured.
4. **Given** any active database profile, **When** a user executes a query or metadata request, **Then** all read-only safety rules, SQL validation, resource limits, and column masking from the baseline system are enforced identically regardless of which database is active.

---

### User Story 3 - Configure, Validate, and Switch LLM Providers (Priority: P2)

A developer or administrator wants to configure the AI language model provider (such as OpenAI, Anthropic, Google Gemini, local Ollama, or any OpenAI-compatible endpoint) with provider-specific parameters (API keys, base URL, model name, temperature), and test model connectivity, so that generative AI capabilities can be tailored to the preferred model and infrastructure without altering the core database integration.

**Why this priority**: Decoupling the LLM provider enables users to leverage cloud or local models (e.g., self-hosted Ollama for privacy-sensitive setups, OpenAI/Anthropic/Gemini for advanced reasoning) while keeping the database server agnostic to the AI backend.

**Independent Test**: Can be fully tested by configuring an LLM provider profile, testing provider connectivity, and switching between different providers (e.g., cloud provider with API key vs. local provider without API key), verifying that credentials remain masked and non-database AI interactions utilize the configured provider.

**Acceptance Scenarios**:

1. **Given** valid provider details (provider type, API key, model name, and optional custom base URL), **When** a user registers an LLM configuration, **Then** the system validates the configuration and stores secrets securely without logging or echoing the API key.
2. **Given** a local or self-hosted provider that does not require an API key (e.g., local model runtime), **When** the user configures the provider with a base URL and model name without an API key, **Then** the system accepts the configuration without treating the missing API key as an error.
3. **Given** an LLM configuration, **When** the user requests a provider connectivity test, **Then** the system verifies communication with the provider endpoint and returns a confirmation status with model identification.
4. **Given** an LLM provider is unavailable or unconfigured, **When** a user executes standalone database tools (`list_tables`, `describe_table`, `find_columns`, `execute_query`), **Then** these database tools continue to operate normally without failing due to the LLM state.

---

### User Story 4 - Multi-Profile Isolation and Audit Observability (Priority: P2)

An auditor or operator wants audit logs and system metrics to record which database connection profile handled each operation, while ensuring that simultaneous requests to different profiles do not leak state, share connection pools, or expose secrets in observability data.

**Why this priority**: Enterprise multi-tenant or multi-environment environments require clear audit trails and metric dimensions to distinguish between development, staging, and production database usage while maintaining strict isolation.

**Independent Test**: Can be fully tested by issuing concurrent requests to two distinct profiles and verifying that audit records and metric tags capture the safe profile identifier (e.g., `profile=dev` vs `profile=staging`) while omitting credentials, passwords, and full connection strings.

**Acceptance Scenarios**:

1. **Given** concurrent requests targeting different database profiles, **When** operations execute simultaneously, **Then** each operation uses its own dedicated connection context and connection pool without sharing or bleeding state between profiles.
2. **Given** a query or metadata discovery executed against Profile X, **When** audit records are emitted, **Then** the audit entry includes the safe profile name (`connection: Profile X`), tool name, execution time, row count, and query hash, without including passwords, API keys, or raw credential strings.
3. **Given** operational metrics collected by the system, **When** metrics are recorded for executions, errors, and timeouts, **Then** metric tags include safe profile labels and exclude sensitive connection details.

---

### User Story 5 - Backward Compatibility and Default Configuration (Priority: P3)

A developer running an existing installation or deployment with environment variables or static configuration wants the system to start with a ready-to-use default database and LLM profile automatically, so that existing setups and automated CI/CD pipelines continue to work without manual reconfiguration.

**Why this priority**: Ensures zero regression for existing deployments and containerized environments that supply database credentials and policies at container startup.

**Independent Test**: Can be fully tested by launching the application with standard environment variables configured and verifying that the default profile is automatically created, set as active, and immediately responsive to all discovery and query tools.

**Acceptance Scenarios**:

1. **Given** an environment configured with baseline database connection settings, **When** the application starts, **Then** the system automatically initializes a default active database profile using those settings.
2. **Given** existing discovery and query tool contracts (`list_tables`, `describe_table`, `find_columns`, `execute_query`), **When** an existing MCP client connects, **Then** all tool contracts remain functionally backward compatible.

---

### Edge Cases

- **Database Offline During Switch**: What happens when a user switches to a database profile that is currently unreachable? The system allows profile selection, but subsequent tool executions safely report a connectivity failure without crashing or reverting implicitly to an unintended database.
- **Concurrent Profile Deletion**: What happens if a profile is deleted while an active query is executing on that profile? The active query finishes or reaches its timeout, while subsequent requests for the deleted profile fail safely and pooled resources are decommissioned.
- **LLM Rate Limit / Downtime**: What happens if an external LLM provider encounters rate limits or service outage? Database discovery and query tools remain fully functional and independent; any LLM-dependent features report safe provider failure messages.
- **Duplicate Profile Identifiers**: What happens when a user attempts to create a profile with a name that already exists? The system rejects the duplication or requires explicit overwrite confirmation to avoid configuration ambiguity.
- **Empty or Incomplete Profile Fields**: What happens if required connection parameters are missing? The system performs immediate input validation and rejects incomplete profiles before attempting network connections.

## Requirements *(mandatory)*

### Functional Requirements

#### Database Profile Management
- **FR-001**: System MUST allow users to register, update, list, and delete database connection profiles with unique profile identifiers.
- **FR-002**: System MUST support defining connection parameters via standard host, port, service name/SID, credentials, and custom connection properties, as well as via full connection URL strings.
- **FR-003**: System MUST provide a connectivity test capability to validate connection parameters against an Oracle database without storing the profile as active.
- **FR-004**: System MUST allow designating one connection profile as the active database context for subsequent operations.
- **FR-005**: System MUST ensure that changing the active connection profile immediately directs all subsequent metadata discovery and query operations to the new target database.
- **FR-006**: System MUST maintain isolated connection pools and metadata caches per connection profile, ensuring zero cross-contamination between different databases.
- **FR-007**: System MUST properly decommission and release all underlying database connection pool resources when a connection profile is deleted or updated.

#### Security & Credential Protection
- **FR-008**: System MUST protect all database passwords and LLM API keys as sensitive secrets, never returning them in tool responses, error messages, log lines, audit events, or operational metrics.
- **FR-009**: System MUST enforce all baseline security rules (strictly read-only execution, structural SQL parsing, schema/table authorization, query row limits, query timeouts, maximum SQL length limits, sensitive column masking, and safe error translation) across every configured database connection profile.
- **FR-010**: System MUST fail closed and reject any operation if the active database profile cannot be determined or if access authorization cannot be verified.

#### LLM Provider Abstraction & Management
- **FR-011**: System MUST support configuring LLM providers through a decoupled provider abstraction, including OpenAI, Anthropic, Google Gemini, local models (e.g., Ollama), and OpenAI-compatible services.
- **FR-012**: System MUST allow configuring provider type, model name, API key (where required), custom base URL (for local or compatible gateways), temperature, and maximum token parameters.
- **FR-013**: System MUST allow local or self-hosted LLM configurations to operate without requiring an API key.
- **FR-014**: System MUST provide an LLM connectivity verification capability to test provider responsiveness and model configuration without exposing secrets.
- **FR-015**: System MUST maintain strict decoupling between the LLM provider subsystem and the Oracle database access subsystem, ensuring that database discovery and read-only query execution operate independently of LLM availability.

#### Observability & Backward Compatibility
- **FR-016**: System MUST record the active connection profile identifier in structured audit logs and metric tags for every tool execution, while strictly omitting raw credentials and full connection strings.
- **FR-017**: System MUST automatically initialize a default active connection profile from environment variables or startup configuration to maintain backward compatibility with existing deployments.
- **FR-018**: System MUST preserve existing tool contracts (`list_tables`, `describe_table`, `find_columns`, `execute_query`) so that MCP clients can operate without requiring contract breaking changes.

### Key Entities

- **Database Connection Profile**: Represents the configuration required to connect to a specific Oracle database instance. Includes profile name, host/port/service or connection URL, username, encrypted or securely handled password, schema default, pool configuration parameters, and status (active, inactive, testing).
- **Active Connection Context**: Represents the currently selected database connection state for the active session or server instance, routing requests to the appropriate connection pool and security policy.
- **LLM Provider Profile**: Represents the configuration for an AI language model provider. Includes provider identifier, provider type (OpenAI, Anthropic, Gemini, Ollama, OpenAI-compatible), model identifier, base URL, optional secret token/key, temperature, and token limits.
- **Audit Entry**: Represents a security and operational log event associated with a tool execution. Captures timestamp, safe profile identifier, tool name, operation type, execution duration, row count, query hash, and outcome status (success, error classification).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Users can register and successfully test a new Oracle database connection profile in under 5 seconds when the target database is reachable.
- **SC-002**: Switching active database profiles takes effect instantaneously (under 100 milliseconds) for all subsequent requests without requiring server restart.
- **SC-003**: 100% of discovery and query operations executed after a profile switch reflect exclusively the data and schema of the newly selected database with zero cache leakage from previous connections.
- **SC-004**: 100% of read-only security protections, SQL validations, and authorization policies remain actively enforced across all configured database profiles.
- **SC-005**: 0% of passwords, API keys, or connection credential strings are exposed in client responses, application logs, error payloads, audit logs, or metric tags.
- **SC-006**: Standalone database discovery and query tools maintain 100% availability and success rate when the LLM provider is disconnected or unconfigured.
- **SC-007**: Existing single-database deployment configurations launch and function with 100% backward compatibility without manual migration steps.

## Assumptions

- Users connecting to target Oracle databases possess valid database user credentials with appropriate database-level read-only permissions on the target schemas.
- Local LLM providers (e.g., Ollama) or OpenAI-compatible endpoints adhere to standard HTTP/REST interaction patterns when configured.
- Connection profile state is maintained in-memory for the server lifecycle, with default startup bootstrap loaded from standard environment configuration and extensible for persistent profile storage.
- The underlying Oracle JDBC driver and network environment support the configured database versions and network protocols (TCP/TCPS).
