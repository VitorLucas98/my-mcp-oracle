package com.vdev.mcp_oracle.domain.exception;

import com.vdev.mcp_oracle.domain.model.SetupState;

/**
 * Thrown when an invalid wizard transition is attempted or an action is executed
 * in an incompatible {@link SetupState}.
 */
public class SetupStateException extends RuntimeException {

    private final SetupState currentState;
    private final SetupState targetState;

    public SetupStateException(SetupState currentState, SetupState targetState, String message) {
        super(message);
        this.currentState = currentState;
        this.targetState = targetState;
    }

    public SetupStateException(SetupState currentState, String message) {
        this(currentState, null, message);
    }

    public SetupState currentState() {
        return currentState;
    }

    public SetupState targetState() {
        return targetState;
    }
}
