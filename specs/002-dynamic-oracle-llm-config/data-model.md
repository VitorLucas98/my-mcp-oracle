# Data Model: Dynamic Oracle Connections and LLM Provider Configuration

**Date**: 2026-08-31 | **Feature**: [spec.md](./spec.md) | **Research**: [research.md](./research.md)

Scope: domain-level models only (`com.vdev.mcp_oracle.domain.model`,
`domain.exception`), per research.md §7 and Constitution Principle II/VI —
these types MUST NOT depend on Spring, JDBC, MCP, or Oracle. This document
covers only what Spec 002 **adds or changes** relative to
`specs/001-oracle-mcp-server/data-model.md`, which remains the source of
truth for `Query`, `QueryResult`, `QueryColumn`, `QueryRow`,
`QueryExecutionMetadata`, `TableInfo`, `TableMetadata`, `ColumnMetadata`,
and `AccessPolicy` — all unchanged by this feature.

---

## Entity summary

| Entity | Corresponds to spec Key Entity | Produced/consumed by |
|---|---|---|
| `ConnectionProfile` | Database Connection Profile | Input/output of all six connection-management use cases |
| `Secret` | (credential material, deliberately outside Key Entities) | Sibling parameter to `ConnectionProfile`/`LlmProviderProfile` on register/update/test |
| `ConnectionRuntimeStatus` | (part of Database Connection Profile: "status") | Nested in `ConnectionSummary` |
| `ConnectionSummary` | Database Connection Profile (client-facing view) | Output of `ListConnectionsUseCase`, `RegisterConnectionUseCase`, `UpdateConnectionUseCase` |
| `ConnectionTestOutcome` | (test result) | Output of `TestConnectionUseCase` |
| `ConnectionContext` | Active Connection Context | Threaded through `MetadataPort`, `QueryExecutionPort` |
| `LlmProviderType` | (part of LLM Provider Profile) | Field of `LlmProviderProfile` |
| `LlmProviderProfile` | LLM Provider Profile | Input/output of all four LLM-management use cases |
| `LlmTestOutcome` | (test result) | Output of `TestLlmProviderUseCase` |
| `QueryAuditEvent` (modified) | Audit Entry | Produced by all application services, gains `connectionId` |

---

## 1. `ConnectionProfile`

Represents the configuration required to connect to one Oracle database
instance (spec Key Entity: Database Connection Profile). **Structurally
carries no credential** — see `Secret` (§2) and research.md §7.

```java
public record ConnectionProfile(
    String id,
    String name,
    String host,
    Integer port,
    String serviceName,
    String sid,
    String connectionUrl,
    String username,
    String schema,
    Map<String, String> connectionProperties
) {}
```

**Fields**:
- `id` — unique profile identifier, caller-supplied on `register` (e.g.
  `"development"`, `"homologation"`). Non-blank, matches
  `^[a-zA-Z0-9_-]{1,64}$` (safe to use as a Micrometer tag value and a
  Hikari pool name — research.md §10).
- `name` — human-readable display name (e.g. `"Development"`).
- `host`, `port`, `serviceName`, `sid` — standard connection parameters
  (FR-002). Either (`host` + `port` + one of `serviceName`/`sid`) or
  `connectionUrl` must be supplied — see Validation rules.
- `connectionUrl` — a full JDBC URL (`jdbc:oracle:thin:@//host:port/service`),
  alternative to the structured fields (FR-002).
- `username` — the Oracle read-only user for this profile.
- `schema` — optional default schema hint (does not itself grant access;
  `AccessPolicy` — unchanged, still global per research.md §6 — is the sole
  authorization authority).
- `connectionProperties` — free-form key/value JDBC properties (e.g.
  `oracle.net.CONNECT_TIMEOUT`), forward-compatible extension point (plan
  input §6: "evitar acoplamento excessivo ao formato específico").

**Validation rules** (enforced by `ConnectionManagementService` before
delegating to `ConnectionManagementPort`, raising
`InvalidConnectionConfigurationException` — not by this record itself, which
is a plain carrier):
- `id`, `name`, `username` must be non-blank.
- Exactly one connection-addressing form must be present: `connectionUrl`
  non-blank, **or** `host` non-blank + `port` in `1..65535` + exactly one of
  `serviceName`/`sid` non-blank. Missing host, invalid port, and
  missing service (spec Edge Case: "Empty or Incomplete Profile Fields")
  are all rejected at this stage, before any network attempt.
- `id` must not already exist for `register` (→
  `ConnectionAlreadyExistsException`, spec Edge Case: "Duplicate Profile
  Identifiers"); must already exist for `update`/`remove`/`test`/`activate`
  (→ `ConnectionNotFoundException`).

**State transitions**: `register` (validated, stored, status `UNTESTED`,
no pool created) → `test`/`activate`/first tool use (pool lazily created,
status becomes `AVAILABLE`/`UNAVAILABLE` per research.md §3) → `update`
(pool closed and evicted if connection-affecting fields or the secret
changed, re-created lazily on next use) → `remove` (pool closed, entry
evicted — plan input §12, Risk 1: no abandoned pools).

---

## 2. `Secret`

A redacted-by-construction wrapper for credential material (passwords, API
keys). Not itself a spec Key Entity — it exists specifically so no
credential-carrying type can be accidentally serialized (research.md §7).

```java
public final class Secret {
    private final char[] value;

    public static Secret of(String plaintext) { ... }
    public char[] reveal() { ... }        // only OracleConnectionFactory
                                            // and LLM connectivity adapters
                                            // may call this
    @Override public String toString() { return "Secret[REDACTED]"; }
    @Override public boolean equals(Object o) { ... }  // constant-time compare
    @Override public int hashCode() { return 0; }       // never derived from value
}
```

**Fields**: an internal `char[]` only, never exposed via `toString()`,
`equals()`-derived hash, or any getter other than `reveal()`.

**Validation rules**:
- `Secret.of(null)` / `Secret.of("")` is a valid, explicit "no secret"
  representation used for local/self-hosted LLM providers that do not
  require an API key (FR-013, spec Acceptance Scenario US3.2) — modeled as
  `Optional<Secret>` at every call site rather than a magic empty value.
- Never appears as a field of `ConnectionProfile`, `LlmProviderProfile`,
  `ConnectionSummary`, `ConnectionTestOutcome`, `LlmTestOutcome`, or
  `QueryAuditEvent` — always a sibling parameter (register/update/test
  method signatures), never embedded in a type that is itself returned to
  a caller.

---

## 3. `ConnectionRuntimeStatus`

```java
public enum ConnectionRuntimeStatus {
    UNTESTED,
    AVAILABLE,
    UNAVAILABLE
}
```

**Values**:
- `UNTESTED` — registered, no successful/failed connectivity probe yet
  (initial state).
- `AVAILABLE` — most recent probe (explicit `test_connection`, `activate`,
  or an actual tool call) succeeded.
- `UNAVAILABLE` — most recent probe failed (spec Edge Case: "Database
  Offline During Switch" — the profile stays selectable/activatable; only
  its status reflects reachability).

---

## 4. `ConnectionSummary`

The safe, client-facing projection of one connection profile (spec Key
Entity: Database Connection Profile, response shape) — returned by
`list_connections`, `register_connection`, `update_connection`.

```java
public record ConnectionSummary(
    ConnectionProfile profile,
    ConnectionRuntimeStatus status,
    boolean active
) {}
```

**Fields**:
- `profile` — already credential-free by construction (§1); safe to return
  as-is.
- `status` — see §3.
- `active` — `true` iff this profile's id equals the server's current
  active-connection id (research.md §2).

**Validation rules**: MUST NOT be constructed from, or expose, any `Secret`
value — enforced by construction, since `ConnectionProfile` has no
credential field to leak.

---

## 5. `ConnectionTestOutcome`

Output of a connectivity probe, whether against a registered profile or an
ad-hoc candidate not yet stored (FR-003: "sem armazenar o perfil como
ativo").

```java
public record ConnectionTestOutcome(
    boolean success,
    String databaseType,
    String errorType
) {}
```

**Fields**:
- `success` — whether the probe connection was established and a trivial
  query succeeded.
- `databaseType` — database product identification (e.g. `"Oracle Database
  23ai Free"`) from `Connection.getMetaData().getDatabaseProductName()`,
  populated only on success.
- `errorType` — one of the connection error categories (see
  [contracts/errors.md](./contracts/errors.md)), populated only on failure;
  never the raw driver exception message/`ORA-xxxxx` text (Constitution
  Principle I).

---

## 6. `ConnectionContext`

The resolved routing value for one tool invocation (spec Key Entity: Active
Connection Context).

```java
public record ConnectionContext(String connectionId) {}
```

**Fields**:
- `connectionId` — always a non-blank, already-resolved id by the time this
  record is constructed; resolution (explicit request field, or fall back
  to the shared active-connection pointer) happens once, in the application
  service, before this record is created (research.md §2).

**Validation rules / invariants**:
- Never constructed with a connectionId that has not been validated to
  exist (`ConnectionNotFoundException` is thrown during resolution, before
  a `ConnectionContext` is built).
- Carries no `Secret`, `ConnectionProfile`, or pool reference — purely a
  routing key, safe to log/tag (research.md §10).
- Passed as an explicit method argument through
  `MetadataPort`/`QueryExecutionPort`; never stored as instance or
  `ThreadLocal` state (research.md §2).

---

## 7. `LlmProviderType`

```java
public enum LlmProviderType {
    OPENAI,
    ANTHROPIC,
    GEMINI,
    OLLAMA,
    OPENAI_COMPATIBLE
}
```

Per research.md §9: all five values are fully supported for
configuration (FR-011/FR-012); only `OPENAI`, `OPENAI_COMPATIBLE`, and
`OLLAMA` have a live `LlmConnectivityPort` implementation in this
iteration.

---

## 8. `LlmProviderProfile`

Represents the configuration for one AI language model provider (spec Key
Entity: LLM Provider Profile). Structurally carries no API key — same
pattern as `ConnectionProfile`/`Secret` (§1, §2).

```java
public record LlmProviderProfile(
    String id,
    String name,
    LlmProviderType providerType,
    String model,
    String baseUrl,
    Double temperature,
    Integer maxTokens
) {}
```

**Fields**:
- `id`, `name` — same shape/rules as `ConnectionProfile.id`/`name`.
- `providerType` — see §7.
- `model` — provider-specific model identifier (e.g. `"gpt-4.1"`,
  `"llama3.1"`).
- `baseUrl` — required for `OLLAMA` and `OPENAI_COMPATIBLE` (custom
  gateway endpoint); optional (defaults to the provider's standard API
  endpoint) for `OPENAI`/`ANTHROPIC`/`GEMINI`.
- `temperature`, `maxTokens` — nullable; `null` means "use the provider's
  own default," never coerced to a fabricated numeric default here.

**Validation rules** (`InvalidConnectionConfigurationException`'s LLM
counterpart, `LlmConfigurationException`, raised by
`LlmProviderManagementService` before delegating to
`LlmProviderManagementPort`):
- `id`, `name`, `model`, `providerType` must be non-blank/non-null.
- `baseUrl` is required when `providerType` is `OLLAMA` or
  `OPENAI_COMPATIBLE` (FR-012); its absence for those two types is rejected
  before any network attempt.
- An API key (`Secret`, passed alongside — never a field here) is required
  for `OPENAI`, `ANTHROPIC`, `GEMINI`, and `OPENAI_COMPATIBLE`, and
  explicitly optional for `OLLAMA` (FR-013, spec Acceptance Scenario
  US3.2) — modeled as `Optional<Secret>`.

---

## 9. `LlmTestOutcome`

```java
public record LlmTestOutcome(
    boolean success,
    String modelId,
    String errorType
) {}
```

**Fields**: mirrors `ConnectionTestOutcome` (§5) — `modelId` populated on
success (confirms the configured model actually resolved on the provider
side), `errorType` populated on failure, including the dedicated
not-yet-implemented category for `ANTHROPIC`/`GEMINI` in this iteration
(research.md §9; see [contracts/errors.md](./contracts/errors.md)).

---

## 10. `QueryAuditEvent` (modified)

Extends the Spec 001 audit record (spec Key Entity: Audit Entry) with the
connection dimension required by FR-016.

```java
public record QueryAuditEvent(
    Instant timestamp,
    String tool,
    String connectionId,
    boolean allowed,
    String queryHash,
    long executionTimeMillis,
    int rowCount,
    boolean success,
    String errorType
) {}
```

**Added field**:
- `connectionId` — the `ConnectionContext.connectionId()` the invocation
  resolved to; `null` for connection/LLM-management tool calls that are not
  themselves scoped to a single Oracle connection (e.g. `list_connections`,
  `register_llm_provider`). Never a password, JDBC URL, or API key
  (Constitution Principle IX; plan input §41).

All other fields, and all validation rules from
`specs/001-oracle-mcp-server/data-model.md` §10, are unchanged.

---

## Relationships

```text
ConnectionProfile ──(+ Secret, sibling param)──> register/update
        │
        ▼
ConnectionManager (infrastructure/connection)
        │                                   │
        │ ConnectionManagementPort          │ DataSourceResolver
        │ (domain-safe types)               │ (adapter-only, JDBC-typed)
        ▼                                   ▼
ConnectionSummary / ConnectionTestOutcome    DataSource (per connectionId)
        │                                          │
        ▼                                          ▼
list_connections / test_connection tools     OracleMetadataAdapter /
                                              OracleQueryAdapter
                                                     │
ConnectionContext ──resolved once, passed explicitly─┘
        │
        ▼
QueryAuditEvent.connectionId (audit) + `connection` Micrometer tag (metrics)

LlmProviderProfile ──(+ Secret, sibling param)──> register/update
        │
        ▼
LlmProviderManager (infrastructure/llm) ──LlmProviderManagementPort──> list/remove
        │
        ▼ (providerType dispatch)
LlmProviderFactory ──LlmConnectivityPort──> OpenAiConnectivityAdapter (OPENAI, OPENAI_COMPATIBLE)
                                          └─> OllamaConnectivityAdapter (OLLAMA)
                                          └─> (ANTHROPIC, GEMINI: LLM_PROVIDER_NOT_FOUND)
        │
        ▼
LlmTestOutcome
```

No entity in this feature's model has a lifecycle beyond the server
process's own lifetime (research.md §4: in-memory only) — `register`
through `remove` is the full state machine for both `ConnectionProfile` and
`LlmProviderProfile`, and neither has a persisted identity across restarts
in this iteration.
