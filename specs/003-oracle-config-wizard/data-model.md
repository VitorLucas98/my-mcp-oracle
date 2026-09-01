# Data Model: Oracle MCP Configuration Wizard

**Feature**: [Specification 003 — Oracle MCP Configuration Wizard](spec.md)  
**Branch**: `003-oracle-config-wizard`  
**Date**: 2026-09-01  

## Domain Entities, Value Objects & Records

### 1. Wizard Setup State (`domain.model.SetupState`)

Represents the authoritative lifecycle state of the configuration wizard.

```java
public enum SetupState {
    NOT_CONFIGURED,
    DATABASE_CONFIGURED,
    LLM_CONFIGURED,
    READY
}
```

#### State Transition Matrix

```mermaid
stateDiagram-v2
    [*] --> NOT_CONFIGURED: Application Start (No DB)
    [*] --> DATABASE_CONFIGURED: Startup (Existing DB env detected)
    [*] --> READY: Startup (DB + LLM env detected)
    
    NOT_CONFIGURED --> DATABASE_CONFIGURED: Oracle Connection Tested & Saved
    DATABASE_CONFIGURED --> LLM_CONFIGURED: LLM Provider Configured
    DATABASE_CONFIGURED --> NOT_CONFIGURED: Oracle Connection Reset
    
    LLM_CONFIGURED --> READY: Setup Finished / Verified
    LLM_CONFIGURED --> DATABASE_CONFIGURED: Back to DB / DB Edited
    
    READY --> DATABASE_CONFIGURED: Reconfigure DB
    READY --> LLM_CONFIGURED: Reconfigure LLM
```

---

### 2. Oracle Connection Models

#### `OracleConnectionType`
```java
public enum OracleConnectionType {
    SERVICE_NAME,
    SID,
    DIRECT_URL
}
```

#### `OracleConnectionProfile` (Domain Record)
```java
public record OracleConnectionProfile(
    String profileId,
    String connectionName,
    String host,
    int port,
    OracleConnectionType connectionType,
    String serviceName,
    String sid,
    String customJdbcUrl,
    String username,
    Secret password,
    String defaultSchema
) {
    public String buildJdbcUrl() {
        if (connectionType == OracleConnectionType.DIRECT_URL && customJdbcUrl != null && !customJdbcUrl.isBlank()) {
            return customJdbcUrl;
        }
        if (connectionType == OracleConnectionType.SID) {
            return String.format("jdbc:oracle:thin:@%s:%d:%s", host, port, sid);
        }
        // Default SERVICE_NAME
        return String.format("jdbc:oracle:thin:@//%s:%d/%s", host, port, serviceName);
    }
}
```

---

### 3. LLM Provider Models

#### `LlmProviderType`
```java
public enum LlmProviderType {
    OPENAI("OpenAI"),
    ANTHROPIC("Anthropic"),
    GOOGLE_GEMINI("Google Gemini"),
    OLLAMA("Ollama"),
    OPENAI_COMPATIBLE("OpenAI Compatible");

    private final String displayName;
    LlmProviderType(String displayName) { this.displayName = displayName; }
    public String getDisplayName() { return displayName; }
}
```

#### `ProviderDefinition` (Metadata Record)
```java
public record ProviderDefinition(
    LlmProviderType providerType,
    String displayName,
    boolean requiresApiKey,
    boolean requiresBaseUrl,
    boolean requiresModel,
    String defaultBaseUrl,
    List<String> suggestedModels,
    String helperText
) {}
```

#### `LlmProviderProfile` (Domain Record)
```java
public record LlmProviderProfile(
    String profileId,
    LlmProviderType providerType,
    Secret apiKey,
    String baseUrl,
    String modelName,
    String organizationId
) {}
```

---

### 4. Setup Status & Summary

#### `SetupSummary` (Sanitized Projection)
```java
public record SetupSummary(
    SetupState setupState,
    boolean databaseConnected,
    String databaseConnectionName,
    String databaseHost,
    int databasePort,
    String databaseServiceOrSid,
    String databaseUsername,
    String databaseDefaultSchema,
    boolean llmConfigured,
    String llmProviderName,
    String llmModelName,
    String llmBaseUrl,
    Instant lastConfiguredAt
) {}
```

---

## Web Form View Models (Adapter Layer)

### 1. `OracleSetupForm` (`adapter.in.web.setup.model.OracleSetupForm`)
```java
public class OracleSetupForm {
    @NotBlank(message = "Connection name is required")
    private String connectionName = "Development";

    @NotBlank(message = "Host is required")
    private String host = "localhost";

    @Min(value = 1, message = "Port must be at least 1")
    @Max(value = 65535, message = "Port must be at most 65535")
    private int port = 1521;

    @NotNull(message = "Connection type is required")
    private OracleConnectionType connectionType = OracleConnectionType.SERVICE_NAME;

    private String serviceName = "FREEPDB1";
    private String sid;
    private String customJdbcUrl;

    @NotBlank(message = "Username is required")
    private String username;

    @NotBlank(message = "Password is required")
    private String password;

    private String defaultSchema;
    
    // Getters and setters
}
```

### 2. `LlmSetupForm` (`adapter.in.web.setup.model.LlmSetupForm`)
```java
public class LlmSetupForm {
    @NotNull(message = "Provider is required")
    private LlmProviderType providerType = LlmProviderType.OPENAI;

    private String apiKey;
    private String baseUrl;
    private String modelName;
    private String organizationId;

    // Getters and setters
}
```

---

## Validation & Security Rules

1. **Password & API Key Concealment**:
   - `Secret` value objects wrap plain char sequences.
   - Form view models populate `Secret` upon submission, clear raw fields, and never pass raw strings back to HTML attributes on error.
2. **Oracle Connection Type Validation**:
   - If `connectionType == SERVICE_NAME`, `serviceName` must not be blank.
   - If `connectionType == SID`, `sid` must not be blank.
   - If `connectionType == DIRECT_URL`, `customJdbcUrl` must start with `jdbc:oracle:`.
3. **LLM Provider Validation**:
   - If `providerType.requiresApiKey`, `apiKey` must not be blank.
   - If `providerType.requiresBaseUrl`, `baseUrl` must be a valid URL (`http://` or `https://`).
   - If `providerType.requiresModel`, `modelName` must not be blank.
