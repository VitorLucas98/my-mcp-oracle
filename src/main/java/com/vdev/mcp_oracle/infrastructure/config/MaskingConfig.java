package com.vdev.mcp_oracle.infrastructure.config;

import com.vdev.mcp_oracle.domain.policy.FixedPlaceholderMaskingStrategy;
import com.vdev.mcp_oracle.domain.policy.MaskingStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Supplies the default {@link MaskingStrategy} bean (FR-020) — swapping in a
 * different masking rule means providing a different {@link MaskingStrategy}
 * bean here, not touching {@code QueryResultMapper} or the execute_query
 * pipeline that consumes it.
 */
@Configuration
public class MaskingConfig {

    @Bean
    public MaskingStrategy maskingStrategy() {
        return new FixedPlaceholderMaskingStrategy();
    }
}
