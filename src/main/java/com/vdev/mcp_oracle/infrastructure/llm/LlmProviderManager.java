package com.vdev.mcp_oracle.infrastructure.llm;

import com.vdev.mcp_oracle.application.port.out.LlmProviderManagementPort;
import com.vdev.mcp_oracle.domain.exception.LlmProviderNotFoundException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe in-memory registry for LLM provider profiles.
 * <p>
 * Unlike {@code ConnectionManager}, no pool/client resource is held between
 * calls — LLM clients are constructed programmatically per connectivity
 * check (research.md §8), so removal has no pool-leak concern.
 */
@Component
public class LlmProviderManager implements LlmProviderManagementPort {

    private static final Logger log = LoggerFactory.getLogger(LlmProviderManager.class);

    private final ConcurrentMap<String, ManagedLlmProvider> registry = new ConcurrentHashMap<>();

    @Override
    public LlmProviderProfile register(LlmProviderProfile profile, Secret apiKey) {
        if (profile == null || profile.id() == null || profile.id().isBlank()) {
            throw new IllegalArgumentException("Profile and profile ID must not be null or blank");
        }

        registry.put(profile.id(), new ManagedLlmProvider(profile, apiKey));
        log.info("Registered LLM provider profile '{}' ({})", profile.id(), profile.providerType());
        return profile;
    }

    @Override
    public void remove(String providerId) {
        if (providerId == null || providerId.isBlank()) {
            throw new LlmProviderNotFoundException(providerId, "LLM provider not found: " + providerId);
        }

        ManagedLlmProvider removed = registry.remove(providerId);
        if (removed == null) {
            throw new LlmProviderNotFoundException(providerId, "LLM provider not found: " + providerId);
        }

        log.info("Removed LLM provider profile '{}'", providerId);
    }

    @Override
    public List<LlmProviderProfile> list() {
        return registry.values().stream()
                .sorted(Comparator.comparing(m -> m.profile().id()))
                .map(ManagedLlmProvider::profile)
                .toList();
    }

    @Override
    public Optional<LlmProviderProfile> getProfile(String providerId) {
        if (providerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(registry.get(providerId)).map(ManagedLlmProvider::profile);
    }

    @Override
    public Optional<Secret> getApiKey(String providerId) {
        if (providerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(registry.get(providerId)).map(ManagedLlmProvider::apiKey);
    }

    @Override
    public boolean exists(String providerId) {
        return providerId != null && registry.containsKey(providerId);
    }

    private record ManagedLlmProvider(LlmProviderProfile profile, Secret apiKey) {}
}
