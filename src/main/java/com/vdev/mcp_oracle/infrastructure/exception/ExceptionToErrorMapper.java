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
        }
        
        return new ErrorResponse(ErrorCode.DATABASE_ERROR, "An unexpected error occurred.");
    }
    
    public ErrorResponse mapNotFound() {
        return new ErrorResponse(ErrorCode.NOT_FOUND, "The requested resource was not found.");
    }
}
