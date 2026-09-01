# Application Use Cases & Ports Contract

**Feature**: [Specification 003 — Oracle MCP Configuration Wizard](../spec.md)  
**Date**: 2026-09-01  

## Application Inbound Ports (Use Cases)

```java
package com.vdev.mcp_oracle.application.port.in.setup;

public interface GetSetupStatusUseCase {
    SetupSummary getSetupSummary();
    SetupState getSetupState();
}

public interface SaveOracleConnectionUseCase {
    void saveOracleConnection(OracleConnectionProfile profile);
}

public interface TestOracleConnectionUseCase {
    ConnectionTestOutcome testConnection(OracleConnectionProfile profile);
}

public interface SaveLlmProviderUseCase {
    void saveLlmProvider(LlmProviderProfile profile);
}

public interface TestLlmProviderUseCase {
    LlmTestOutcome testLlmProvider(LlmProviderProfile profile);
}

public interface CompleteSetupUseCase {
    void completeSetup();
}
```

---

## Application Outbound Ports

```java
package com.vdev.mcp_oracle.application.port.out.setup;

public interface SetupStateRepositoryPort {
    SetupState getSetupState();
    void updateSetupState(SetupState state);
    Optional<OracleConnectionProfile> getActiveOracleProfile();
    void saveOracleProfile(OracleConnectionProfile profile);
    Optional<LlmProviderProfile> getActiveLlmProfile();
    void saveLlmProfile(LlmProviderProfile profile);
}

public interface OracleConnectivityPort {
    ConnectionTestOutcome testConnectivity(OracleConnectionProfile profile);
}

public interface LlmConnectivityPort {
    LlmTestOutcome testConnectivity(LlmProviderProfile profile);
}
```

---

## Result DTOs

```java
public record ConnectionTestOutcome(
    boolean successful,
    String message,
    Long latencyMs
) {}

public record LlmTestOutcome(
    boolean successful,
    String message,
    Long latencyMs
) {}
```
