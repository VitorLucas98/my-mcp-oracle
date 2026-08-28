package com.vdev.mcp_oracle.infrastructure.exception;

import com.vdev.mcp_oracle.domain.exception.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ExceptionToErrorMapperTest {

    private final ExceptionToErrorMapper mapper = new ExceptionToErrorMapper();

    @Test
    void testUnsupportedSqlCommandException() {
        var ex = new UnsupportedSqlCommandException("DELETE");
        var response = mapper.map(ex);
        
        assertEquals(ErrorCode.UNSUPPORTED_SQL_COMMAND, response.errorCode());
        assertEquals("The submitted statement is a DELETE command. This server operates exclusively in read-only mode; the statement was received but was not executed.", response.message());
        assertFalse(response.message().contains("Exception"));
    }

    @Test
    void testOracleQueryExceptionHidesDetails() {
        var ex = new OracleQueryException("ORA-00942: table or view does not exist", new RuntimeException("Secret stack trace"));
        var response = mapper.map(ex);
        
        assertEquals(ErrorCode.DATABASE_ERROR, response.errorCode());
        assertEquals("A database error occurred.", response.message());
        assertFalse(response.message().contains("ORA-00942"));
        assertFalse(response.message().contains("Secret"));
    }
    
    @Test
    void testUnauthorizedSchemaException() {
        var ex = new UnauthorizedSchemaException("secret_schema");
        var response = mapper.map(ex);
        
        assertEquals(ErrorCode.UNAUTHORIZED_SCHEMA, response.errorCode());
        assertEquals("The requested schema is not accessible.", response.message());
        assertFalse(response.message().contains("secret_schema"));
    }
}
