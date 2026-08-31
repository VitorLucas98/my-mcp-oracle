# Research: Dynamic Oracle Connections and LLM Provider Configuration

**Date**: 2026-08-31 | **Feature**: [spec.md](./spec.md)

Purpose: resolve every technology/design choice needed before Phase 1 design,
building strictly on top of the Specification 001 baseline (already
implemented — see `specs/001-oracle-mcp-server/`) rather than re-deriving it.
Findings below reference the actual current code
(`src/main/java/com/vdev/mcp_oracle/...`) so decisions are grounded in what
exists today, not a hypothetical starting point.

---

## 1. Baseline architecture confirmed (input to every decision below)

**Finding**: The 001 implementation wires a single eagerly-created
`HikariDataSource` bean (`infrastructure/config/DataSourceConfig`, bound from
`spring.datasource.*`/`ORACLE_*` env vars) directly into `OracleMetadataAdapter`
and `OracleQueryAdapter` as a constructor-injected singleton (`JdbcTemplate`/
`DataSource`). `AccessPolicyProvider` similarly wraps one global,
startup-bound `AccessPolicy`. There is no per-request routing concept at all
today — every tool call implicitly targets "the" database.

**Implication**: Spec 002 does not need to introduce routing where none
existed — it needs to *replace* the single eager `DataSource` bean with a
registry of lazily-created, per-profile pools, and thread a routing value
(`ConnectionContext`) through the four existing use cases and their output
ports without changing their MCP-facing contracts. This is the single
architectural pivot the rest of this document works out.

---

## 2. Connection selection & concurrency model, given the actual MCP transport

**Decision**: Selection is **per-request and explicit**: every Oracle tool
request (`list_tables`, `describe_table`, `find_columns`, `execute_query`,
and the new connection-management tools) carries an **optional**
`connectionId` field. If present, it is validated and used for that call
only. If absent, the server falls back to a single shared "active connection"
pointer (`AtomicReference<String>`) set by `activate_connection`. No use case,
port, or adapter method ever reads a thread-local or otherwise implicit
"current connection" — `ConnectionContext` is always an explicit method
argument, resolved once per invocation and passed down the call chain
(`Tool → UseCase → Port → Adapter`).

**Rationale**:
- `application.yaml` pins `spring.ai.mcp.server.type: SYNC` and only
  `spring-ai-starter-mcp-server` (no `-webmvc`/`-webflux` variant) is on the
  classpath, so the server runs over **stdio**. Every MCP client named in the
  spec (Claude Desktop, Claude Code, Roo Code, OpenCode) launches its own
  local subprocess per session — there is **no cross-client state sharing**
  at the JVM level; each server process already belongs to exactly one
  client. This eliminates the "Request A / Request B from different clients"
  cross-contamination risk (plan input §14) as a *process-level* concern; it
  survives only as an *intra-process* concern — one client pipelining or
  parallelizing multiple tool calls against different profiles.
- `spring.threads.virtual.enabled: true` is already set, so concurrent tool
  invocations inside one process are a real, expected case (not an edge
  case) — this rules out a single mutable "active DataSource" field being
  swapped in place (plan input §13's explicit warning), and rules out
  storing "last query result" or similar per-call state on any singleton
  bean.
- An explicit-parameter design satisfies FR-004/FR-005 (explicit selection,
  immediate routing) while the `AtomicReference` default satisfies the "no
  ambiguity" requirement for FR bootstrap/backward-compatibility (US5): a
  freshly-started server with only the legacy default profile has exactly
  one unambiguous choice.

**Alternatives considered**:
- Global mutable `activeConnection` field consulted by every call with no
  override — explicitly rejected by the plan input (§13/§14); breaks under
  concurrent calls targeting different profiles within one session.
- Session/`ThreadLocal`-scoped context set by a separate "enter session"
  call — unnecessary given stdio's one-process-per-client model, and fragile
  under virtual threads (a `ThreadLocal` set on one virtual thread is not
  visible to another handling a concurrent request in the same "session").
- MCP transport-level session/user context — no such concept is exposed by
  `spring-ai-starter-mcp-server`'s sync stdio server for per-tool-call
  metadata beyond the tool's own declared input schema; explicit request
  fields are the only mechanism actually available.

---

## 3. Dynamic DataSource management pattern

**Decision**: Replace `infrastructure/config/DataSourceConfig`'s single
`@Bean DataSource` with a thread-safe registry component,
`infrastructure/connection/ConnectionManager`, holding
`ConcurrentHashMap<String, ManagedConnection>` (id → profile + secret +
status + lazily-created `HikariDataSource`). Pool creation is **lazy**: a
profile can be `register`ed and `list`ed with zero pool/network activity;
a pool is created on first `test`, `activate`, or actual tool-call use of
that connectionId. `ConnectionManager` implements two narrow interfaces:
- `application/port/out/ConnectionManagementPort` — domain-safe types only
  (`ConnectionProfile`, `ConnectionSummary`, `ConnectionTestOutcome`, plain
  `String` ids), consumed by the application-layer connection use cases.
- `infrastructure/connection/DataSourceResolver` — `DataSource
  resolve(String connectionId)`, a JDBC-typed interface consumed only by
  `OracleMetadataAdapter`/`OracleQueryAdapter` (both already adapter-layer
  code, so a JDBC-typed dependency there is constitutionally fine —
  Principle II only forbids JDBC types in `domain`/`application`).

Oracle-specific pool/URL construction (`HikariDataSource` + `ojdbc11` JDBC
URL assembly from host/port/serviceName/sid, or a direct `connectionUrl`)
lives in a new `adapter/out/oracle/connection/OracleConnectionFactory`,
**not** in `ConnectionManager` itself — this keeps `ALL_TABLES`-style
Oracle-specific concerns confined to `adapter.out.oracle` (Principle VI)
while the generic registry/lifecycle bookkeeping stays a plain,
framework-light infrastructure component.

**Rationale**: Mirrors the plan input's own "Connection Factory → DataSource
→ Oracle" flow (§8) while keeping the split the existing codebase already
uses elsewhere: generic cross-cutting state (`infrastructure/config`,
`infrastructure/security`) versus Oracle-specific data access
(`adapter/out/oracle`). Lazy creation directly satisfies the plan input's
Performance Considerations (§53: "não criar um pool Oracle simplesmente
porque um profile existe").

**Alternatives considered**:
- Eager pool creation on `register` — simpler, but directly contradicts
  plan input §53 and risks exhausting Oracle-side session limits when many
  profiles are registered but rarely used.
- One `ConnectionManagementPort` returning `DataSource` directly to the
  application layer — rejected: leaks a JDBC type into `application`,
  violating Constitution Principle II, for zero benefit (the application
  layer never needs a live `DataSource`, only a `connectionId` to route
  with).

---

## 4. Registry/profile persistence

**Decision**: In-memory only for this feature (`ConcurrentHashMap`-backed
`ConnectionManager`/`LlmProviderManager`), matching spec.md's own Assumptions
("Connection profile state is maintained in-memory for the server
lifecycle... extensible for persistent profile storage").

**Rationale**: Per plan input §36, persistence is explicitly *not* required
for this iteration. Given the server is a local, per-client stdio
subprocess (§2 above), server-lifetime-scoped in-memory state matches how
the client actually uses it — profiles configured "for this session." The
`ConnectionManagementPort`/`LlmProviderManagementPort` interfaces are the
extension seam: a future persistent adapter (e.g., an encrypted file store)
implements the same port with zero change to any application/domain code.

**Alternatives considered**:
- File/DB-backed profile store now — adds a secrets-at-rest design problem
  (encryption key management) that is explicitly out of scope per the input
  document's own framing of persistence as a later decision; would also
  block on a storage technology choice not given by Technical Context.

---

## 5. Backward compatibility with the Spec 001 static configuration

**Decision**: A new `infrastructure/config/DefaultConnectionProfileInitializer`
(`ApplicationRunner`) reads the existing `spring.datasource.url` /
`spring.datasource.username` / `spring.datasource.password` properties
(still populated by the unchanged `ORACLE_URL`/`ORACLE_USERNAME`/
`ORACLE_PASSWORD` env vars and `.env.example`) at startup, builds a
`ConnectionProfile` with a fixed id `"default"`, registers it through
`RegisterConnectionUseCase`, and immediately activates it through
`ActivateConnectionUseCase`. No env var, `.env.example`, or
`docker-compose.yml` entry needs to change.

**Rationale**: Directly implements plan input §37/§6-Phase-6/ADR-006 and
spec FR-017/US5. Because the four existing tools resolve to the *active*
connection whenever the caller omits `connectionId` (§2 above), an
unmodified 001-era MCP client continues to work with zero contract change —
it never has to learn about `connectionId` at all.

**Alternatives considered**: None materially different — this is the only
approach that satisfies "zero manual reconfiguration" (spec SC-007) given
the explicit-parameter-with-fallback design already chosen in §2.

---

## 6. Security policy scope per connection

**Decision**: Keep `AccessPolicyProvider`/`AccessPolicy` **global** (one
policy for every connection) in this iteration, exactly as it is today.
`ConnectionContext` is threaded through the query/metadata pipeline
independently of, and in addition to, the existing authorization step —
the two concerns (which database vs. which rows/tables are visible) stay
orthogonal.

**Rationale**: Plan input §22 explicitly allows a global policy for the
first implementation while requiring the abstraction not to *foreclose* a
future per-connection policy. `AccessPolicyProvider.getAccessPolicy()`'s
existing signature already satisfies that — a per-connection variant can be
added later as an overload/default method (`getAccessPolicy(String
connectionId)`) without breaking `ExecuteQueryService`/`DescribeTableService`
callers. Building per-connection policy storage now, with no spec
requirement driving it, would be exactly the kind of unused infrastructure
Constitution Principle XX warns against.

**Alternatives considered**:
- Per-connection `AccessPolicy` map from day one — rejected as premature
  given no functional requirement in spec 002 asks for it; the global
  policy still applies identically and fail-closed to every profile, so
  FR-009/FR-010 are fully satisfied without it.

---

## 7. Secret handling

**Decision**: Introduce a domain value type `Secret` (`domain/model/Secret`)
that wraps a `char[]`/`String` and overrides `toString()`/`equals()`/
`hashCode()` to redact its contents (`"Secret[REDACTED]"`), never exposing
the wrapped value except through an explicit `reveal()` accessor called only
at the two points that need the raw value: `OracleConnectionFactory`
(building a JDBC connection) and the LLM connectivity adapters (building an
HTTP client). Structurally, `ConnectionProfile` and `LlmProviderProfile`
**do not have a password/apiKey field at all** — a `Secret` is always a
sibling parameter passed alongside the profile to `register`/`update`/`test`
calls, never embedded in the profile object that flows back out through
`list`/`get`.

**Rationale**: This closes an entire class of accidental-leak bugs by
construction (Constitution Principle I: "nunca expor credenciais...";
FR-008) — a future response type, log statement, or audit event that
naively serializes "the profile" cannot leak a secret it was never given.
This is stronger than filtering secrets out at the serialization boundary
(the approach that would be needed if `ConnectionProfile` *did* carry a
password field), which depends on every future call site remembering to
filter.

**Alternatives considered**:
- Password field on `ConnectionProfile` with a custom `@JsonIgnore`-style
  serialization filter — rejected: relies on every response path
  remembering to apply the filter; also conflicts with `Secret` needing
  redacted `toString()` for log safety, which a raw `String` field cannot
  provide.

---

## 8. LLM integration: Spring AI usage pattern

**Decision**: Use Spring AI's **programmatic client construction** — build
`OpenAiApi`/`OllamaApi` (and, for the fast-follow Anthropic/Gemini adapters,
`AnthropicApi`/the Vertex/Google GenAI client) objects directly per
`LlmProviderProfile`, the same way `OracleConnectionFactory` builds a
`HikariDataSource` per `ConnectionProfile` — **not** by relying on Spring
Boot's autoconfigured, single-static-config `ChatModel` bean (e.g.
`spring-ai-starter-model-openai`'s default autoconfiguration binds exactly
one `OpenAiChatModel` from `spring.ai.openai.*` properties fixed at
startup). Add `spring-ai-openai` and `spring-ai-ollama` (the underlying
model-integration modules, not their Spring Boot *starters*, to avoid
pulling in the single-instance autoconfiguration this design intentionally
bypasses) to `pom.xml`.

**Rationale**: Directly analogous to, and consistent with, the dynamic
`DataSource` decision (§3) — both problems are "one JVM, N runtime-configured
external-service clients," and Spring AI's low-level API classes
(`OpenAiApi.builder()...build()`, `OllamaApi.builder()...build()`) are
designed to be constructed this way outside of autoconfiguration. This
satisfies plan input §31's explicit "use Spring AI's own abstraction, don't
build a bespoke one" instruction while still supporting *dynamic,
multi-profile* configuration, which Spring AI's Boot-level autoconfiguration
alone cannot provide.

**Alternatives considered**:
- `spring-ai-starter-model-openai` + `spring.ai.openai.*` properties for a
  single static LLM config — rejected: this is exactly the "one Oracle
  DataSource at startup" problem the whole feature exists to move away
  from, applied to LLM instead; cannot support "multiple providers,
  switchable at runtime" (US3).
- A hand-rolled HTTP client per provider instead of Spring AI — rejected;
  contradicts plan input §31 ("não criar uma abstração própria
  desnecessária caso Spring AI já forneça").

---

## 9. LLM provider scope for this iteration

**Decision**: `LlmProviderType` enum declares all five types required by
FR-011 (`OPENAI`, `ANTHROPIC`, `GEMINI`, `OLLAMA`, `OPENAI_COMPATIBLE`), and
`register_llm_provider`/`update`/`list`/`remove` work uniformly for all five
(configuration-level support, satisfying FR-011/FR-012/FR-013 in full). Only
**`OPENAI`/`OPENAI_COMPATIBLE`** (via Spring AI's `OpenAiApi` with a custom
`baseUrl`, which is exactly what "OpenAI-compatible" means — no separate
adapter class needed) **and `OLLAMA`** get a live `LlmConnectivityPort`
implementation (i.e., `test_llm_provider` actually calls out to the
provider) in this plan. Calling `test_llm_provider` against an `ANTHROPIC`
or `GEMINI` profile returns a safe, explicit `LLM_PROVIDER_NOT_FOUND`-style
error rather than a fabricated success or a crash.

**Rationale**: Plan input §29/§10/§55 (Definition of Done) explicitly scope
the *first* implementation's live providers to "OpenAI-compatible and
Ollama, or whichever Spring AI supports best," while requiring only that
*configuring* every listed provider type works. Faking a successful
connectivity test for a provider with no real adapter would violate
Constitution Principle I ("nunca... falhar de forma insegura" /
never claim a security-relevant success that wasn't actually verified).
Anthropic/Gemini adapters are a structurally trivial fast-follow: implement
one more `LlmConnectivityPort` bean; no other code changes.

**Alternatives considered**:
- Implement all five adapters now — larger surface than Technical Context's
  Primary Dependencies justify up front and risks violating Principle XX
  (incremental delivery, no unused/speculative infrastructure) for two
  provider types the plan input itself deprioritizes.
- Silently return `success: true` for unimplemented providers — rejected
  outright as a safety violation (a caller would believe connectivity was
  verified when it was not).

---

## 10. Audit & metrics: threading `connectionId` through cross-cutting code

**Decision**: `QueryAuditEvent` (`domain/model`) gains a `connectionId`
field (nullable — `null` for connection/LLM-management operations that are
not scoped to a single Oracle connection, e.g. `list_connections`).
`MetricsAspect`'s existing generic `@Around("execution(... application.
service.*Service.*(..))")` pointcut is extended to inspect
`joinPoint.getArgs()` for a `ConnectionContext`-typed argument and, when
present, add it as a `connection` Micrometer tag (falling back to the
literal tag value `"none"` when absent) — no per-service special-casing
needed, consistent with how the aspect already dispatches on
`ExecuteQueryService` by type today.

**Rationale**: Satisfies FR-016 and plan input §40/§41 while reusing the
existing generic-aspect mechanism rather than adding bespoke instrumentation
per service. Because `ConnectionContext` only ever wraps a plain, already-
validated connection id string (never a password or JDBC URL), it is safe
to use directly as a Micrometer tag value without an allow-list check.

**Alternatives considered**:
- Manual metric calls inside each service — rejected; duplicates logic the
  aspect already centralizes (Constitution Principle XV: avoid duplicated
  logic).

---

## Summary of resolved unknowns

| Technical Context field | Resolution |
|---|---|
| Language/Version | Java 21 (unchanged) |
| Primary Dependencies | Everything from Spec 001 (Spring Boot 4.1.1, Spring AI 2.0.1, Spring JDBC, HikariCP, `ojdbc11`, JSqlParser 4.9) **plus** `spring-ai-openai` and `spring-ai-ollama` (model-integration modules, not Boot starters — §8) |
| Storage | Unchanged: external Oracle Database(s), now N profiles instead of 1, still no schema owned by this project. Profile/LLM-config registries are in-memory only (§4). |
| Testing | Unchanged toolchain (JUnit 5, Mockito, AssertJ, Spring Boot Test, `testcontainers-oracle-free`); LLM adapter tests use WireMock or Spring AI's own test doubles to avoid live external API calls in the unit/CI suite. |
| Target Platform | Unchanged: JVM 21 stdio subprocess per MCP client (§2), Docker image. |
| Project Type | Unchanged: single Maven module, Hexagonal Architecture. |
| Performance Goals | Connection activation/switch takes effect for the *next* request immediately (`AtomicReference` read, no restart) — SC-002. Pool creation is lazy (§3) to bound resource use as profile count grows (plan input §53). |
| Constraints | All Spec 001 constraints unchanged and re-verified per-connection (§6); secrets structurally excluded from response-shaped types (§7); LLM entirely optional/decoupled (ADR005, ADR004). |
| Scale/Scope | Multiple Oracle profiles per deployment (new); multiple LLM provider profiles per deployment (new, configuration-only for Anthropic/Gemini in v1 — §9); 4 existing MCP tools (contract-compatible) + 10 new MCP tools (§ data-model.md / contracts/). |

No `NEEDS CLARIFICATION` markers remain. Item §9 (LLM provider scope) is a
deliberate, documented scope decision — not an open unknown — flagged here
and in `plan.md`'s Constitution Check for visibility before `/speckit-tasks`
runs.
