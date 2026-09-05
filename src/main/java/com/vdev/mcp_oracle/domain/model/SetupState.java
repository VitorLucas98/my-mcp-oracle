package com.vdev.mcp_oracle.domain.model;

/**
 * Represents the lifecycle state of the configuration wizard and runtime environment.
 */
public enum SetupState {
    /**
     * Initial unconfigured state; database connectivity has not been established or verified.
     */
    NOT_CONFIGURED,

    /**
     * Oracle database connection has been validated and persisted.
     */
    DATABASE_CONFIGURED,

    /**
     * LLM provider settings have been validated and persisted.
     */
    LLM_CONFIGURED,

    /**
     * Setup is complete and verified; runtime MCP server is fully initialized and ready.
     */
    READY
}
