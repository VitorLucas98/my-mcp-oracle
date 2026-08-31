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

    @Test
    void testConnectionNotFoundException() {
        var ex = new ConnectionNotFoundException("prod-db");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.CONNECTION_NOT_FOUND, response.errorCode());
        assertEquals("Connection profile not found: prod-db", response.message());
    }

    @Test
    void testConnectionAlreadyExistsException() {
        var ex = new ConnectionAlreadyExistsException("prod-db");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.CONNECTION_ALREADY_EXISTS, response.errorCode());
        assertEquals("Connection profile already exists: prod-db", response.message());
    }

    @Test
    void testConnectionTestFailedException() {
        var ex = new ConnectionTestFailedException("Connection test failed for host", "NETWORK_ERROR");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.CONNECTION_TEST_FAILED, response.errorCode());
        assertEquals("Connection test failed for host", response.message());
    }

    @Test
    void testConnectionNotAvailableException_NoActiveConnection() {
        var ex = new ConnectionNotAvailableException("No active connection configured.");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.NO_ACTIVE_CONNECTION, response.errorCode());
        assertEquals("No active connection configured.", response.message());
    }

    @Test
    void testConnectionNotAvailableException_SpecificConnection() {
        var ex = new ConnectionNotAvailableException("dev-db", "Connection 'dev-db' is currently unavailable.");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.CONNECTION_NOT_AVAILABLE, response.errorCode());
        assertEquals("Connection 'dev-db' is currently unavailable.", response.message());
    }

    @Test
    void testInvalidConnectionConfigurationException() {
        var ex = new InvalidConnectionConfigurationException("port", "must be between 1 and 65535");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.INVALID_CONNECTION_CONFIGURATION, response.errorCode());
        assertEquals("Invalid connection configuration for 'port': must be between 1 and 65535", response.message());
    }

    @Test
    void testLlmConfigurationException() {
        var ex = new LlmConfigurationException("baseUrl", "baseUrl is required for OLLAMA");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.LLM_CONFIGURATION_ERROR, response.errorCode());
        assertEquals("Invalid LLM configuration for 'baseUrl': baseUrl is required for OLLAMA", response.message());
    }

    @Test
    void testLlmProviderNotFoundException() {
        var ex = new LlmProviderNotFoundException("openai-custom", "LLM provider 'openai-custom' not found");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.LLM_PROVIDER_NOT_FOUND, response.errorCode());
        assertEquals("LLM provider 'openai-custom' not found", response.message());
    }

    @Test
    void testLlmConnectionFailedException() {
        var ex = new LlmConnectionFailedException("Could not connect to Ollama endpoint at http://localhost:11434");
        var response = mapper.map(ex);

        assertEquals(ErrorCode.LLM_CONNECTION_FAILED, response.errorCode());
        assertEquals("Could not connect to Ollama endpoint at http://localhost:11434", response.message());
    }
}
