package com.vdev.mcp_oracle.adapter.in.web.setup.interceptor;

import com.vdev.mcp_oracle.application.port.in.setup.GetSetupStatusUseCase;
import com.vdev.mcp_oracle.domain.model.SetupState;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@DisplayName("SetupNavigationInterceptor - Unit Tests")
class SetupNavigationInterceptorTest {

    private GetSetupStatusUseCase getSetupStatusUseCase;
    private SetupNavigationInterceptor interceptor;
    private HttpServletRequest request;
    private HttpServletResponse response;

    @BeforeEach
    void setUp() {
        getSetupStatusUseCase = mock(GetSetupStatusUseCase.class);
        interceptor = new SetupNavigationInterceptor(getSetupStatusUseCase);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        when(request.getContextPath()).thenReturn("");
    }

    @ParameterizedTest
    @ValueSource(strings = {"NOT_CONFIGURED", "DATABASE_CONFIGURED", "LLM_CONFIGURED", "READY"})
    @DisplayName("Allows access to /setup/database in any lifecycle state")
    void allowsDatabaseSetupInAnyState(String stateName) throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.valueOf(stateName));
        when(request.getRequestURI()).thenReturn("/setup/database");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("Redirects /setup/llm to /setup/database when NOT_CONFIGURED")
    void redirectsLlmWhenNotConfigured() throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.NOT_CONFIGURED);
        when(request.getRequestURI()).thenReturn("/setup/llm");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isFalse();
        verify(response).sendRedirect("/setup/database");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DATABASE_CONFIGURED", "LLM_CONFIGURED", "READY"})
    @DisplayName("Allows access to /setup/llm when database is configured")
    void allowsLlmWhenDatabaseConfigured(String stateName) throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.valueOf(stateName));
        when(request.getRequestURI()).thenReturn("/setup/llm");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("Redirects /setup/complete to /setup/database when NOT_CONFIGURED")
    void redirectsCompleteWhenNotConfigured() throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.NOT_CONFIGURED);
        when(request.getRequestURI()).thenReturn("/setup/complete");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isFalse();
        verify(response).sendRedirect("/setup/database");
    }

    @Test
    @DisplayName("Redirects /setup/complete to /setup/llm when DATABASE_CONFIGURED")
    void redirectsCompleteWhenDatabaseConfigured() throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.DATABASE_CONFIGURED);
        when(request.getRequestURI()).thenReturn("/setup/complete");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isFalse();
        verify(response).sendRedirect("/setup/llm");
    }

    @ParameterizedTest
    @ValueSource(strings = {"LLM_CONFIGURED", "READY"})
    @DisplayName("Allows access to /setup/complete when LLM is configured or READY")
    void allowsCompleteWhenLlmConfigured(String stateName) throws Exception {
        when(getSetupStatusUseCase.getSetupState()).thenReturn(SetupState.valueOf(stateName));
        when(request.getRequestURI()).thenReturn("/setup/complete");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
        verify(response, never()).sendRedirect(anyString());
    }
}
