package com.vdev.mcp_oracle.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.vdev.mcp_oracle.adapter.in.web.setup.model.LlmSetupForm;
import com.vdev.mcp_oracle.adapter.in.web.setup.model.OracleSetupForm;
import com.vdev.mcp_oracle.domain.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CredentialConcealmentTest - Zero Credential Leakage Verification")
class CredentialConcealmentTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    @DisplayName("Secret.toString() masks sensitive content with Secret[REDACTED]")
    void secretMasksContentInToString() {
        Secret secret = Secret.of("super_secret_oracle_password_123");
        assertThat(secret.toString()).isEqualTo("Secret[REDACTED]");
        assertThat(secret.toString()).doesNotContain("super_secret");
    }

    @Test
    @DisplayName("SetupSummary JSON serialization never includes password or apiKey keys")
    void setupSummaryExcludesPasswordsAndApiKeys() throws Exception {
        SetupSummary summary = new SetupSummary(
                SetupState.READY,
                true,
                "ProdDB",
                "db.internal.corp",
                1521,
                "PRODPDB",
                "db_user",
                "FINANCE",
                true,
                "OpenAI",
                "gpt-4o",
                "https://api.openai.com/v1",
                Instant.now()
        );

        String json = objectMapper.writeValueAsString(summary);

        assertThat(json)
                .doesNotContain("password")
                .doesNotContain("apiKey")
                .doesNotContain("secret")
                .contains("db_user")
                .contains("ProdDB")
                .contains("READY");
    }

    @Test
    @DisplayName("OracleConnectionProfile masks secret password in string representations")
    void oracleConnectionProfileMasksPassword() {
        OracleConnectionProfile profile = new OracleConnectionProfile(
                "prod-db",
                "Production",
                "dbhost.example.com",
                1521,
                OracleConnectionType.SERVICE_NAME,
                "ORCLPDB",
                null,
                null,
                "app_user",
                Secret.of("sensitive_db_pass"),
                "HR"
        );

        assertThat(profile.toString()).doesNotContain("sensitive_db_pass");
        assertThat(profile.toString()).contains("Secret[REDACTED]");
        assertThat(profile.buildJdbcUrl()).doesNotContain("sensitive_db_pass");
    }

    @Test
    @DisplayName("QueryAuditEvent uses SHA-256 hash instead of raw SQL or credentials")
    void queryAuditEventMasksRawSql() {
        QueryAuditEvent event = new QueryAuditEvent(
                Instant.now(),
                "execute_query",
                "default",
                true,
                "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                12L,
                5,
                true,
                null
        );

        assertThat(event.queryHash()).hasSize(64);
        assertThat(event.toString()).doesNotContain("SELECT");
        assertThat(event.toString()).doesNotContain("password");
    }
}
