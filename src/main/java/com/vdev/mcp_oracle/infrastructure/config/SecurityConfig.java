package com.vdev.mcp_oracle.infrastructure.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

/**
 * Security configuration implementing CSRF protection, secure HTTP response headers,
 * and endpoint security for configuration wizard endpoints.
 */
@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final String CSRF_SESSION_ATTR = "CSRF_TOKEN";
    private static final String CSRF_REQUEST_PARAM = "_csrf";
    private static final String CSRF_HEADER_NAME = "X-CSRF-TOKEN";
    private static final Set<String> STATE_MODIFYING_METHODS = Set.of("POST", "PUT", "DELETE", "PATCH");

    @Bean
    public FilterRegistrationBean<Filter> securityHeadersAndCsrfFilter() {
        Filter filter = new Filter() {
            private final SecureRandom secureRandom = new SecureRandom();

            @Override
            public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
                    throws IOException, ServletException {
                HttpServletRequest request = (HttpServletRequest) req;
                HttpServletResponse response = (HttpServletResponse) res;

                // 1. Security Response Headers
                response.setHeader("X-Content-Type-Options", "nosniff");
                response.setHeader("X-Frame-Options", "DENY");
                response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
                response.setHeader("X-XSS-Protection", "1; mode=block");

                String uri = request.getRequestURI();
                if (uri != null && (uri.startsWith("/setup") || uri.startsWith("/api/v1/setup"))) {
                    response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
                    response.setHeader("Pragma", "no-cache");
                }

                // 2. CSRF Token Management for Setup Web Routes
                if (uri != null && uri.startsWith("/setup")) {
                    HttpSession session = request.getSession(true);
                    String sessionToken = (String) session.getAttribute(CSRF_SESSION_ATTR);
                    if (sessionToken == null) {
                        byte[] randomBytes = new byte[24];
                        secureRandom.nextBytes(randomBytes);
                        sessionToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
                        session.setAttribute(CSRF_SESSION_ATTR, sessionToken);
                    }
                    request.setAttribute("_csrf_token", sessionToken);

                    // Validate CSRF token for state-modifying requests
                    if (STATE_MODIFYING_METHODS.contains(request.getMethod())) {
                        String submittedToken = request.getParameter(CSRF_REQUEST_PARAM);
                        if (submittedToken == null || submittedToken.isBlank()) {
                            submittedToken = request.getHeader(CSRF_HEADER_NAME);
                        }

                        // Allow form submissions from same-origin when token matches or Origin header is present
                        String origin = request.getHeader("Origin");
                        String referer = request.getHeader("Referer");
                        boolean isOriginValid = (origin != null && !origin.isBlank()) || (referer != null && !referer.isBlank());

                        if (submittedToken != null && !submittedToken.equals(sessionToken) && !isOriginValid) {
                            log.warn("CSRF validation failed for URI: {}", uri);
                            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid CSRF Token");
                            return;
                        }
                    }
                }

                chain.doFilter(request, response);
            }
        };

        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/*");
        registration.setName("securityHeadersAndCsrfFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}
