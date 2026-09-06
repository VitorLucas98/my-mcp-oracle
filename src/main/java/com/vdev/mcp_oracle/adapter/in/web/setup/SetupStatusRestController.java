package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.application.port.in.setup.GetSetupStatusUseCase;
import com.vdev.mcp_oracle.domain.model.SetupSummary;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * REST endpoint exposing sanitized setup status and active configuration summaries.
 * Guarantees zero credential or secret exposure.
 */
@RestController
@RequestMapping("/api/v1/setup")
public class SetupStatusRestController {

    private final GetSetupStatusUseCase getSetupStatusUseCase;

    public SetupStatusRestController(GetSetupStatusUseCase getSetupStatusUseCase) {
        this.getSetupStatusUseCase = Objects.requireNonNull(getSetupStatusUseCase, "getSetupStatusUseCase must not be null");
    }

    @GetMapping("/status")
    public ResponseEntity<SetupSummary> getStatus() {
        return ResponseEntity.ok(getSetupStatusUseCase.getSetupSummary());
    }
}
