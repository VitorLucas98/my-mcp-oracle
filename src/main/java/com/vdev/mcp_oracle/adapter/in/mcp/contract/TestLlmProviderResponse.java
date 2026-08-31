package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for test LLM provider tool.
 */
public record TestLlmProviderResponse(
    Boolean success,
    String modelId,
    String errorType,
    ErrorResponse error
) {
    public static TestLlmProviderResponse outcome(LlmTestOutcome outcome) {
        return new TestLlmProviderResponse(outcome.success(), outcome.modelId(), outcome.errorType(), null);
    }

    public static TestLlmProviderResponse failure(ErrorResponse error) {
        return new TestLlmProviderResponse(null, null, null, error);
    }
}
