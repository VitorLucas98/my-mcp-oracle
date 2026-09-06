package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.application.port.in.setup.SaveOracleConnectionUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.TestOracleConnectionUseCase;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.SetupState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DatabaseSetupControllerTest {

    private MockMvc mockMvc;

    @Mock
    private SaveOracleConnectionUseCase saveOracleConnectionUseCase;

    @Mock
    private TestOracleConnectionUseCase testOracleConnectionUseCase;

    @Mock
    private SetupStateRepositoryPort setupStateRepository;

    @BeforeEach
    void setUp() {
        DatabaseSetupController controller = new DatabaseSetupController(
                saveOracleConnectionUseCase,
                testOracleConnectionUseCase,
                setupStateRepository
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        lenient().when(setupStateRepository.getSetupState()).thenReturn(SetupState.NOT_CONFIGURED);
    }

    @Test
    @DisplayName("GET /setup/database renders database setup form view")
    void shouldRenderDatabaseSetupForm() throws Exception {
        mockMvc.perform(get("/setup/database"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/database"))
                .andExpect(model().attributeExists("oracleForm"))
                .andExpect(model().attribute("setupState", SetupState.NOT_CONFIGURED))
                .andExpect(model().attribute("currentStep", 1));
    }

    @Test
    @DisplayName("GET /setup/database populates form with existing profile when available")
    void shouldPopulateFormWithExistingProfile() throws Exception {
        OracleConnectionProfile existing = new OracleConnectionProfile(
                "oracle-default",
                "Existing DB",
                "remotehost",
                1522,
                OracleConnectionType.SID,
                null,
                "ORCL",
                null,
                "admin",
                Secret.of("pass"),
                "APP"
        );
        when(setupStateRepository.getActiveOracleProfile()).thenReturn(Optional.of(existing));

        mockMvc.perform(get("/setup/database"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/database"))
                .andExpect(model().attributeExists("oracleForm"));
    }

    @Test
    @DisplayName("POST /setup/database/test invokes testConnection and displays outcome")
    void shouldExecuteTestConnection() throws Exception {
        ConnectionTestOutcome outcome = ConnectionTestOutcome.of(true, "Connected to Oracle Database 23ai", 15L);
        when(testOracleConnectionUseCase.testConnection(any())).thenReturn(outcome);

        mockMvc.perform(post("/setup/database/test")
                        .param("connectionName", "Test DB")
                        .param("host", "localhost")
                        .param("port", "1521")
                        .param("connectionType", "SERVICE_NAME")
                        .param("serviceName", "FREEPDB1")
                        .param("username", "system")
                        .param("password", "oracle"))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/database"))
                .andExpect(model().attributeExists("testOutcome"))
                .andExpect(model().attribute("currentStep", 1));

        verify(testOracleConnectionUseCase, times(1)).testConnection(any());
    }

    @Test
    @DisplayName("POST /setup/database/save persists valid configuration and redirects to /setup/llm")
    void shouldSaveValidDatabaseConfiguration() throws Exception {
        mockMvc.perform(post("/setup/database/save")
                        .param("connectionName", "Main DB")
                        .param("host", "localhost")
                        .param("port", "1521")
                        .param("connectionType", "SERVICE_NAME")
                        .param("serviceName", "FREEPDB1")
                        .param("username", "hr_user")
                        .param("password", "hr_password")
                        .param("defaultSchema", "HR"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/setup/llm"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(saveOracleConnectionUseCase, times(1)).saveOracleConnection(any());
    }

    @Test
    @DisplayName("POST /setup/database/save with missing required fields returns form with validation errors")
    void shouldFailValidationOnMissingRequiredFields() throws Exception {
        mockMvc.perform(post("/setup/database/save")
                        .param("connectionName", "")
                        .param("host", "")
                        .param("username", "")
                        .param("password", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("setup/database"))
                .andExpect(model().hasErrors());

        verify(saveOracleConnectionUseCase, never()).saveOracleConnection(any());
    }
}
