<!-- SPECKIT START -->
## What this project does

MCP server (stdio) exposing four read-only tools over an Oracle database —
`list_tables`, `describe_table`, `find_columns`, `execute_query` — to AI
clients (Claude Desktop, Claude Code), without ever granting the client
direct DB credentials. Every query passes through a
validation → authorization → limits → execution pipeline (structural SQL
parsing, schema/table allow/deny lists, max SQL length/rows/timeout,
sensitive-column masking, safe error translation, structured audit logging)
before touching a defense-in-depth, database-level read-only Oracle user.

Full design: [spec.md](specs/003-oracle-config-wizard/spec.md),
[plan.md](specs/003-oracle-config-wizard/plan.md),
[data-model.md](specs/003-oracle-config-wizard/data-model.md),
[contracts/](specs/003-oracle-config-wizard/contracts/).

## Active Technologies

- **Language**: Java 21
- **Framework**: Spring Boot 4.1.1, Spring AI 2.0.0 (`spring-ai-starter-mcp-server`, stdio/sync MCP transport)
- **Database access**: Spring JDBC + HikariCP, Oracle JDBC (`com.oracle.database.jdbc:ojdbc11` 23.x)
- **SQL validation**: JSqlParser 4.9 (structural parsing, not string matching)
- **Observability**: Spring Boot Actuator + Micrometer, SLF4J/Logback
- **Testing**: JUnit 5, Mockito, AssertJ, Spring Boot Test, `testcontainers-oracle-free`
- **Build**: Maven (`./mvnw`)

## Project Structure

Single Maven module, Hexagonal Architecture, base package `com.vdev.mcp_oracle`:

```text
src/main/java/com/vdev/mcp_oracle/
├── domain/            # model/, policy/ (AccessPolicy), exception/ — zero framework deps
├── application/       # port/in (use cases), port/out, service/
├── adapter/
│   ├── in/mcp/        # tool/ (@Tool-annotated), contract/ (request/response records)
│   └── out/oracle/    # query/, metadata/, mapping/
└── infrastructure/    # config/, security/ (SQL validation, masking), observability/, exception/
```

Full layout: [plan.md § Project Structure](specs/001-oracle-mcp-server/plan.md).

## Commands

```bash
cp .env.example .env             # configure ORACLE_URL/USERNAME/PASSWORD + security policy
./mvnw clean verify              # build + unit tests + Testcontainers-backed integration tests
./mvnw spring-boot:run           # run the MCP server locally (stdio)
docker compose up --build        # containerized run
curl -s localhost:8080/actuator/health | jq
```

## Code Style & Non-Negotiables

(from `.specify/memory/constitution.md`; see [plan.md § Constitution Check](specs/001-oracle-mcp-server/plan.md) for the full mapping)

- Strictly read-only: any non-`SELECT`/PL-SQL statement is rejected before it reaches the database — never applied, not even attempted.
- Hexagonal Architecture: `domain`/`application` layers have zero Spring/JDBC/Oracle imports; Oracle-specific types (`ojdbc11`, `ALL_TABLES` etc.) stay confined to `adapter.out.oracle`.
- Authorization is centralized in `AccessPolicy`, fail-closed when it cannot be conclusively determined.
- No credentials, stack traces, or full SQL text may ever reach a client response or a log line.
- Domain/application unit tests run with zero live Oracle connection; only adapter/integration tests use `testcontainers-oracle-free`.
- Java 21 records for all domain models.

## Recent Changes

- feat: implement User Story 5 (T050-T053) - centralized `IdentifierValidator` (Oracle unquoted-identifier syntax) wired into `DescribeTableService`/`FindColumnsService`, plus cross-tool `AccessPolicyEnforcementTest`
- feat(US4): implement find_columns tool (T043-T049)
- feat: implement User Story 3 (T032-T042) - execute read-only queries safely
- feat: implement DescribeTableTool with request/response contracts and integration tests
- feat: implement describe table service with schema resolution and access control support
- feat: add Docker infrastructure for containerized Oracle database with read-only user setup and initial schema
<!-- SPECKIT END -->
