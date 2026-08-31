package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.CandidateConnectionRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.TestConnectionRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.TestConnectionResponse;
import com.vdev.mcp_oracle.application.port.in.TestConnectionUseCase;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class TestConnectionTool {

    private final TestConnectionUseCase testConnectionUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public TestConnectionTool(TestConnectionUseCase testConnectionUseCase,
                              ExceptionToErrorMapper errorMapper) {
        this.testConnectionUseCase = testConnectionUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Test connectivity against a registered Oracle profile or candidate parameters")
    public TestConnectionResponse testConnection(TestConnectionRequest request) {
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

            ConnectionTestOutcome outcome;
            if (hasId) {
                outcome = testConnectionUseCase.testRegisteredConnection(request.id());
            } else {
                CandidateConnectionRequest cand = request.candidate();
                ConnectionProfile profile = new ConnectionProfile(
                        "candidate",
                        "Candidate",
                        cand.host(),
                        cand.port(),
                        cand.serviceName(),
                        cand.sid(),
                        cand.connectionUrl(),
                        cand.username(),
                        cand.schema(),
                        cand.connectionProperties()
                );
                Secret secret = cand.password() != null ? Secret.of(cand.password()) : null;
                outcome = testConnectionUseCase.testCandidateConnection(profile, secret);
            }

            return TestConnectionResponse.outcome(outcome);
        } catch (Exception e) {
            return TestConnectionResponse.failure(errorMapper.map(e));
        }
    }
}
