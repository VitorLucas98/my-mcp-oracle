package com.vdev.mcp_oracle.infrastructure.exception;

public enum ErrorCode {
    INVALID_SQL,
    UNSUPPORTED_SQL_COMMAND,
    UNAUTHORIZED_SCHEMA,
    UNAUTHORIZED_TABLE,
    QUERY_LIMIT_EXCEEDED,
    QUERY_TIMEOUT,
    DATABASE_ERROR,
    INVALID_INPUT,
    NOT_FOUND
}
