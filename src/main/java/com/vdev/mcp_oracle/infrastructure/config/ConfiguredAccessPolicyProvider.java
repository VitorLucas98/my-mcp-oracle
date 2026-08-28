package com.vdev.mcp_oracle.infrastructure.config;

import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ConfiguredAccessPolicyProvider implements AccessPolicyProvider {

    private final AccessPolicy accessPolicy;

    public ConfiguredAccessPolicyProvider(OracleSecurityProperties properties) {
        this.accessPolicy = new AccessPolicy(
                normalizeSet(properties.getAllowedSchemas()),
                normalizeSet(properties.getDeniedTables()),
                normalizeSet(properties.getMaskedColumns())
        );
    }

    @Override
    public AccessPolicy getAccessPolicy() {
        return accessPolicy;
    }

    private Set<String> normalizeSet(List<String> input) {
        if (input == null) {
            return Set.of();
        }
        return input.stream()
                .map(s -> s.trim().toUpperCase())
                .collect(Collectors.toUnmodifiableSet());
    }
}
