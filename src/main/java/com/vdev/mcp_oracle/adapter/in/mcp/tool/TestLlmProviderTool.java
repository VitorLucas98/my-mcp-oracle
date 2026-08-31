package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.CandidateLlmProviderRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.TestLlmProviderRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.TestLlmProviderResponse;
import com.vdev.mcp_oracle.application.port.in.TestLlmProviderUseCase;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class TestLlmProviderTool {

    private final TestLlmProviderUseCase testLlmProviderUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public TestLlmProviderTool(TestLlmProviderUseCase testLlmProviderUseCase,
                               ExceptionToErrorMapper errorMapper) {
        this.testLlmProviderUseCase = testLlmProviderUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Test connectivity against a registered LLM provider profile or candidate parameters (live check for OpenAI, OpenAI-compatible, and Ollama)")
    public TestLlmProviderResponse testLlmProvider(TestLlmProviderRequest request) {
        try {
            if (request == null) {
                throw new InvalidToolInputException("request", "must not be null");
            }

            boolean hasId = request.id() != null && !request.id().isBlank();
            boolean hasCandidate = request.candidate() != null;

            if (!hasId && !hasCandidate) {
                throw new InvalidToolInputException("id/candidate", "either id or candidate must be provided");
            }
            if (hasId && hasCandidate) {
                throw new InvalidToolInputException("id/candidate", "cannot specify both id and candidate");
            }

            LlmTestOutcome outcome;
            if (hasId) {
                outcome = testLlmProviderUseCase.testRegisteredLlmProvider(request.id());
            } else {
                CandidateLlmProviderRequest cand = request.candidate();
                LlmProviderProfile profile = new LlmProviderProfile(
                        "candidate",
                        "Candidate",
                        LlmProviderToolSupport.parseProviderType(cand.providerType()),
                        cand.model(),
                        cand.baseUrl(),
                        cand.temperature(),
                        cand.maxTokens()
                );
                Secret apiKey = Secret.of(cand.apiKey());
                outcome = testLlmProviderUseCase.testCandidateLlmProvider(profile, apiKey);
            }

            return TestLlmProviderResponse.outcome(outcome);
        } catch (Exception e) {
            return TestLlmProviderResponse.failure(errorMapper.map(e));
        }
    }
}
