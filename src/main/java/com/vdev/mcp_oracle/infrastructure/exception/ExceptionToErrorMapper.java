package com.vdev.mcp_oracle.infrastructure.exception;

import com.vdev.mcp_oracle.domain.exception.*;
import org.springframework.stereotype.Component;

@Component
public class ExceptionToErrorMapper {

    public ErrorResponse map(Exception ex) {
        if (ex instanceof InvalidSqlException) {
            return new ErrorResponse(ErrorCode.INVALID_SQL, ex.getMessage());
        } else if (ex instanceof UnsupportedSqlCommandException usce) {
            return new ErrorResponse(ErrorCode.UNSUPPORTED_SQL_COMMAND, 
                "The submitted statement is a " + usce.command() + " command. This server operates exclusively in read-only mode; the statement was received but was not executed.");
        } else if (ex instanceof UnauthorizedSchemaException) {
            return new ErrorResponse(ErrorCode.UNAUTHORIZED_SCHEMA, "The requested schema is not accessible.");
        } else if (ex instanceof UnauthorizedTableException) {
            return new ErrorResponse(ErrorCode.UNAUTHORIZED_TABLE, "The requested table is not accessible.");
        } else if (ex instanceof QueryLimitExceededException) {
            return new ErrorResponse(ErrorCode.QUERY_LIMIT_EXCEEDED, ex.getMessage());
        } else if (ex instanceof QueryTimeoutException) {
            return new ErrorResponse(ErrorCode.QUERY_TIMEOUT, "Query execution exceeded the configured timeout.");
        } else if (ex instanceof OracleQueryException) {
            return new ErrorResponse(ErrorCode.DATABASE_ERROR, "A database error occurred.");
        } else if (ex instanceof InvalidToolInputException) {
            return new ErrorResponse(ErrorCode.INVALID_INPUT, ex.getMessage());
        } else if (ex instanceof ConnectionNotFoundException) {
            return new ErrorResponse(ErrorCode.CONNECTION_NOT_FOUND, ex.getMessage());
        } else if (ex instanceof ConnectionAlreadyExistsException) {
            return new ErrorResponse(ErrorCode.CONNECTION_ALREADY_EXISTS, ex.getMessage());
        } else if (ex instanceof ConnectionTestFailedException) {
            return new ErrorResponse(ErrorCode.CONNECTION_TEST_FAILED, ex.getMessage());
        } else if (ex instanceof ConnectionNotAvailableException cnae) {
            if (cnae.connectionId() == null) {
                return new ErrorResponse(ErrorCode.NO_ACTIVE_CONNECTION, ex.getMessage());
            } else {
                return new ErrorResponse(ErrorCode.CONNECTION_NOT_AVAILABLE, ex.getMessage());
            }
        } else if (ex instanceof InvalidConnectionConfigurationException) {
            return new ErrorResponse(ErrorCode.INVALID_CONNECTION_CONFIGURATION, ex.getMessage());
        } else if (ex instanceof LlmConfigurationException) {
            return new ErrorResponse(ErrorCode.LLM_CONFIGURATION_ERROR, ex.getMessage());
        } else if (ex instanceof LlmProviderNotFoundException) {
            return new ErrorResponse(ErrorCode.LLM_PROVIDER_NOT_FOUND, ex.getMessage());
        } else if (ex instanceof LlmConnectionFailedException) {
            return new ErrorResponse(ErrorCode.LLM_CONNECTION_FAILED, ex.getMessage());
        }
        
        return new ErrorResponse(ErrorCode.DATABASE_ERROR, "An unexpected error occurred.");
    }
    
    public ErrorResponse mapNotFound() {
        return new ErrorResponse(ErrorCode.NOT_FOUND, "The requested resource was not found.");
    }
}
