package com.vdev.mcp_oracle.adapter.out.state;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.SetupState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class InMemorySetupStateRepositoryTest {

    @Test
    @DisplayName("Starts with NOT_CONFIGURED state when no datasource properties provided")
    void startsWithNotConfiguredState() {
        InMemorySetupStateRepository repository = new InMemorySetupStateRepository(null);
        repository.initFromEnvironment();

        assertThat(repository.getSetupState()).isEqualTo(SetupState.NOT_CONFIGURED);
        assertThat(repository.getActiveOracleProfile()).isEmpty();
        assertThat(repository.getActiveLlmProfile()).isEmpty();
    }

    @Test
    @DisplayName("Auto-detects Oracle Service connection from datasource properties")
    void autoDetectsServiceConnection() {
        DataSourceProperties properties = new DataSourceProperties();
        properties.setUrl("jdbc:oracle:thin:@//dbhost.internal:1521/XEPDB1");
        properties.setUsername("mcp_user");
        properties.setPassword("secret_pwd");

        InMemorySetupStateRepository repository = new InMemorySetupStateRepository(properties);
        repository.initFromEnvironment();

        assertThat(repository.getSetupState()).isEqualTo(SetupState.DATABASE_CONFIGURED);
        Optional<OracleConnectionProfile> profileOpt = repository.getActiveOracleProfile();
        assertThat(profileOpt).isPresent();
        OracleConnectionProfile profile = profileOpt.get();
        assertThat(profile.host()).isEqualTo("dbhost.internal");
        assertThat(profile.port()).isEqualTo(1521);
        assertThat(profile.connectionType()).isEqualTo(OracleConnectionType.SERVICE_NAME);
        assertThat(profile.serviceName()).isEqualTo("XEPDB1");
        assertThat(profile.username()).isEqualTo("mcp_user");
    }

    @Test
    @DisplayName("Auto-detects Oracle SID connection from datasource properties")
    void autoDetectsSidConnection() {
        DataSourceProperties properties = new DataSourceProperties();
        properties.setUrl("jdbc:oracle:thin:@localhost:1521:ORCL");
        properties.setUsername("admin");
        properties.setPassword("pwd");

        InMemorySetupStateRepository repository = new InMemorySetupStateRepository(properties);
        repository.initFromEnvironment();

        assertThat(repository.getSetupState()).isEqualTo(SetupState.DATABASE_CONFIGURED);
        Optional<OracleConnectionProfile> profileOpt = repository.getActiveOracleProfile();
        assertThat(profileOpt).isPresent();
        OracleConnectionProfile profile = profileOpt.get();
        assertThat(profile.connectionType()).isEqualTo(OracleConnectionType.SID);
        assertThat(profile.sid()).isEqualTo("ORCL");
    }

    @Test
    @DisplayName("Updates and persists setup state and LLM profile in memory")
    void updatesStateAndLlmProfile() {
        InMemorySetupStateRepository repository = new InMemorySetupStateRepository(null);

        repository.updateSetupState(SetupState.LLM_CONFIGURED);
        assertThat(repository.getSetupState()).isEqualTo(SetupState.LLM_CONFIGURED);

        LlmProviderProfile llmProfile = new LlmProviderProfile(
                "llm-1",
                "OpenAI",
                LlmProviderType.OPENAI,
                "gpt-4o",
                "https://api.openai.com/v1",
                0.7,
                4096
        );
        repository.saveLlmProfile(llmProfile);

        assertThat(repository.getActiveLlmProfile()).contains(llmProfile);
    }
}
