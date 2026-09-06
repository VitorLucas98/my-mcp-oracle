package com.vdev.mcp_oracle.adapter.in.web.setup.interceptor;

import com.vdev.mcp_oracle.application.port.in.setup.GetSetupStatusUseCase;
import com.vdev.mcp_oracle.domain.model.SetupState;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Objects;

/**
 * Interceptor enforcing prerequisite navigation guards for the setup wizard flow.
 * Ensures users cannot skip uncompleted steps.
 */
@Component
public class SetupNavigationInterceptor implements HandlerInterceptor {

    private final GetSetupStatusUseCase getSetupStatusUseCase;

    public SetupNavigationInterceptor(GetSetupStatusUseCase getSetupStatusUseCase) {
        this.getSetupStatusUseCase = Objects.requireNonNull(getSetupStatusUseCase, "getSetupStatusUseCase must not be null");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        String relativePath = (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath))
                ? path.substring(contextPath.length())
                : path;

        SetupState currentState = getSetupStatusUseCase.getSetupState();

        if (relativePath.startsWith("/setup/database")) {
            return true;
        }

        if (relativePath.startsWith("/setup/llm")) {
            if (currentState == SetupState.NOT_CONFIGURED) {
                response.sendRedirect(contextPath + "/setup/database");
                return false;
            }
            return true;
        }

        if (relativePath.startsWith("/setup/complete") || relativePath.startsWith("/setup/finish")) {
            if (currentState == SetupState.NOT_CONFIGURED) {
                response.sendRedirect(contextPath + "/setup/database");
                return false;
            }
            if (currentState == SetupState.DATABASE_CONFIGURED) {
                response.sendRedirect(contextPath + "/setup/llm");
                return false;
            }
            return true;
        }

        return true;
    }
}
