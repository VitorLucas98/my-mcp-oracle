package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.application.port.in.setup.CompleteSetupUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.GetSetupStatusUseCase;
import com.vdev.mcp_oracle.domain.model.SetupState;
import com.vdev.mcp_oracle.domain.model.SetupSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SetupCompletionController - Web MVC Tests")
class SetupCompletionControllerTest {

    private MockMvc mockMvc;

    @Mock
    private GetSetupStatusUseCase getSetupStatusUseCase;

    @Mock
    private CompleteSetupUseCase completeSetupUseCase;

    @BeforeEach
    void setUp() {
        SetupCompletionController controller = new SetupCompletionController(
                getSetupStatusUseCase,
                completeSetupUseCase
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET / redirects to /setup")
    void shouldRedirectRootToSetup() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup"));
    }

    @Test
    @DisplayName("GET /setup redirects to /setup/database when NOT_CONFIGURED")
    void shouldRedirectSetupToDatabaseWhenNotConfigured() throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.NOT_CONFIGURED);

        mockMvc.perform(get("/setup"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/database"));
    }

    @Test
    @DisplayName("GET /setup redirects to /setup/llm when DATABASE_CONFIGURED")
    void shouldRedirectSetupToLlmWhenDatabaseConfigured() throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.DATABASE_CONFIGURED);

        mockMvc.perform(get("/setup"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/llm"));
    }

    @Test
    @DisplayName("GET /setup redirects to /setup/complete when LLM_CONFIGURED")
    void shouldRedirectSetupToCompleteWhenLlmConfigured() throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.LLM_CONFIGURED);

        mockMvc.perform(get("/setup"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/complete"));
    }

    @Test
    @DisplayName("GET /setup redirects to /setup/complete when READY")
    void shouldRedirectSetupToCompleteWhenReady() throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.READY);

        mockMvc.perform(get("/setup"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/complete"));
    }

    @Test
    @DisplayName("GET /setup/complete renders complete view with summary and state")
    void shouldRenderCompleteView() throws Exception {
        SetupSummary summary = new SetupSummary(
                SetupState.LLM_CONFIGURED,
                true,
                "Prod DB",
                "localhost",
                1521,
                "FREEPDB1",
                "mcp_user",
                "HR",
                true,
                "OpenAI",
                "gpt-4o",
                null,
                Instant.now()
        );
        when(getSetupStatusUseCase.getSetupSummary()).thenReturn(summary);
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.LLM_CONFIGURED);

        mockMvc.perform(get("/setup/complete"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/complete"))
                .andExpect(model().attribute("summary", summary))
                .andExpect(model().attribute("setupState", SetupState.LLM_CONFIGURED))
                .andExpect(model().attribute("finished", false));
    }

    @Test
    @DisplayName("POST /setup/finish invokes completeSetup and redirects to /setup/complete?finished=true")
    void shouldCompleteSetupAndRedirect() throws Exception {
        mockMvc.perform(post("/setup/finish"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/complete?finished=true"));

        verify(completeSetupUseCase, times(1)).completeSetup();
    }
}
