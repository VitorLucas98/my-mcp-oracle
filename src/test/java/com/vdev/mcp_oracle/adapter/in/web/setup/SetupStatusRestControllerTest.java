package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.application.port.in.setup.GetSetupStatusUseCase;
import com.vdev.mcp_oracle.domain.model.SetupState;
import com.vdev.mcp_oracle.domain.model.SetupSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SetupStatusRestController - Web Tests")
class SetupStatusRestControllerTest {

    private MockMvc mockMvc;

    @Mock
    private GetSetupStatusUseCase getSetupStatusUseCase;

    @BeforeEach
    void setUp() {
        SetupStatusRestController controller = new SetupStatusRestController(getSetupStatusUseCase);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/setup/status returns 200 OK with sanitized setup summary JSON")
    void shouldReturnSetupStatusJson() throws Exception {
        SetupSummary summary = new SetupSummary(
                SetupState.READY,
                true,
                "Development",
                "localhost",
                1521,
                "FREEPDB1",
                "mcp_user",
                "HR",
                true,
                "Ollama",
                "llama3.2",
                "http://localhost:11434",
                Instant.parse("2026-09-01T12:00:00Z")
        );
        when(getSetupStatusUseCase.getSetupSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/setup/status")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.setupState").value("READY"))
                .andExpect(jsonPath("$.databaseConnected").value(true))
                .andExpect(jsonPath("$.databaseConnectionName").value("Development"))
                .andExpect(jsonPath("$.databaseHost").value("localhost"))
                .andExpect(jsonPath("$.databasePort").value(1521))
                .andExpect(jsonPath("$.databaseServiceOrSid").value("FREEPDB1"))
                .andExpect(jsonPath("$.databaseUsername").value("mcp_user"))
                .andExpect(jsonPath("$.databaseDefaultSchema").value("HR"))
                .andExpect(jsonPath("$.llmConfigured").value(true))
                .andExpect(jsonPath("$.llmProviderName").value("Ollama"))
                .andExpect(jsonPath("$.llmModelName").value("llama3.2"))
                .andExpect(jsonPath("$.llmBaseUrl").value("http://localhost:11434"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.apiKey").doesNotExist());
    }
}
