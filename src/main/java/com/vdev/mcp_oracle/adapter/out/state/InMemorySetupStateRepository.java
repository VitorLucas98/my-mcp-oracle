package com.vdev.mcp_oracle.adapter.out.state;

import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.SetupState;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.stereotype.Repository;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thread-safe in-memory implementation of {@link SetupStateRepositoryPort} with
 * automatic detection of pre-configured environment variables at application startup.
 */
@Repository
public class InMemorySetupStateRepository implements SetupStateRepositoryPort {

    private static final Logger log = LoggerFactory.getLogger(InMemorySetupStateRepository.class);

    private static final Pattern THIN_SERVICE_PATTERN =
            Pattern.compile("^jdbc:oracle:thin:@//([^:/]+):(\\d+)/(.+)$");
    private static final Pattern THIN_SID_PATTERN =
            Pattern.compile("^jdbc:oracle:thin:@([^:/]+):(\\d+):([^:]+)$");

    private final AtomicReference<SetupState> setupState = new AtomicReference<>(SetupState.NOT_CONFIGURED);
    private final AtomicReference<OracleConnectionProfile> activeOracleProfile = new AtomicReference<>();
    private final AtomicReference<LlmProviderProfile> activeLlmProfile = new AtomicReference<>();

    private final DataSourceProperties dataSourceProperties;

    public InMemorySetupStateRepository(@Autowired(required = false) DataSourceProperties dataSourceProperties) {
        this.dataSourceProperties = dataSourceProperties;
    }

    @PostConstruct
    void initFromEnvironment() {
        if (dataSourceProperties != null && dataSourceProperties.getUrl() != null && !dataSourceProperties.getUrl().isBlank()) {
            String url = dataSourceProperties.getUrl().trim();
            String username = dataSourceProperties.getUsername();
            String password = dataSourceProperties.getPassword();

            OracleConnectionProfile detectedProfile = parseProfileFromUrl(url, username, password);
            activeOracleProfile.set(detectedProfile);
            setupState.set(SetupState.DATABASE_CONFIGURED);
            log.info("SetupState initialized to DATABASE_CONFIGURED from environment datasource properties.");
        }
    }

    private OracleConnectionProfile parseProfileFromUrl(String url, String username, String password) {
        Matcher serviceMatcher = THIN_SERVICE_PATTERN.matcher(url);
        if (serviceMatcher.matches()) {
            String host = serviceMatcher.group(1);
            int port = Integer.parseInt(serviceMatcher.group(2));
            String serviceName = serviceMatcher.group(3);
            return new OracleConnectionProfile(
                    "default",
                    "Default",
                    host,
                    port,
                    OracleConnectionType.SERVICE_NAME,
                    serviceName,
                    null,
                    null,
                    username,
                    Secret.of(password),
                    null
            );
        }

        Matcher sidMatcher = THIN_SID_PATTERN.matcher(url);
        if (sidMatcher.matches()) {
            String host = sidMatcher.group(1);
            int port = Integer.parseInt(sidMatcher.group(2));
            String sid = sidMatcher.group(3);
            return new OracleConnectionProfile(
                    "default",
                    "Default",
                    host,
                    port,
                    OracleConnectionType.SID,
                    null,
                    sid,
                    null,
                    username,
                    Secret.of(password),
                    null
            );
        }

        // Direct URL fallback
        return new OracleConnectionProfile(
                "default",
                "Default",
                "localhost",
                1521,
                OracleConnectionType.DIRECT_URL,
                null,
                null,
                url,
                username,
                Secret.of(password),
                null
        );
    }

    @Override
    public SetupState getSetupState() {
        return setupState.get();
    }

    @Override
    public void updateSetupState(SetupState state) {
        Objects.requireNonNull(state, "SetupState must not be null");
        setupState.set(state);
    }

    @Override
    public Optional<OracleConnectionProfile> getActiveOracleProfile() {
        return Optional.ofNullable(activeOracleProfile.get());
    }

    @Override
    public void saveOracleProfile(OracleConnectionProfile profile) {
        Objects.requireNonNull(profile, "OracleConnectionProfile must not be null");
        activeOracleProfile.set(profile);
    }

    private final AtomicReference<Secret> activeLlmApiKey = new AtomicReference<>();

    @Override
    public Optional<LlmProviderProfile> getActiveLlmProfile() {
        return Optional.ofNullable(activeLlmProfile.get());
    }

    @Override
    public Optional<Secret> getActiveLlmApiKey() {
        return Optional.ofNullable(activeLlmApiKey.get());
    }

    @Override
    public void saveLlmProfile(LlmProviderProfile profile) {
        Objects.requireNonNull(profile, "LlmProviderProfile must not be null");
        activeLlmProfile.set(profile);
    }

    @Override
    public void saveLlmProfile(LlmProviderProfile profile, Secret apiKey) {
        Objects.requireNonNull(profile, "LlmProviderProfile must not be null");
        activeLlmProfile.set(profile);
        if (apiKey != null && !apiKey.isEmpty()) {
            activeLlmApiKey.set(apiKey);
        }
    }
}
