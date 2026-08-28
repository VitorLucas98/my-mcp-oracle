package com.vdev.mcp_oracle.infrastructure.exception;

public record ErrorResponse(ErrorCode errorCode, String message) {}
