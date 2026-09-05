package com.vdev.mcp_oracle.infrastructure.exception;

import com.vdev.mcp_oracle.domain.exception.SetupStateException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Translates uncaught controller exceptions into safe, user-friendly HTML error views
 * ensuring no database stack traces or credentials leak to the browser.
 */
@ControllerAdvice(basePackages = "com.vdev.mcp_oracle.adapter.in.web")
public class GlobalWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalWebExceptionHandler.class);

    @ExceptionHandler(SetupStateException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleSetupStateException(SetupStateException ex, Model model) {
        log.warn("Setup state conflict: {}", ex.getMessage());
        model.addAttribute("errorTitle", "Setup Flow Error");
        model.addAttribute("errorMessage", ex.getMessage());
        model.addAttribute("errorDetails", "You attempted to perform an action not permitted in the current setup state.");
        return "error";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleIllegalArgumentException(IllegalArgumentException ex, Model model) {
        log.warn("Illegal argument in web controller: {}", ex.getMessage());
        model.addAttribute("errorTitle", "Invalid Request");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String handleGeneralException(Exception ex, Model model) {
        log.error("Unhandled web error occurred", ex);
        model.addAttribute("errorTitle", "Internal Server Error");
        model.addAttribute("errorMessage", "An unexpected error occurred while processing your request. Please try again.");
        return "error";
    }
}
