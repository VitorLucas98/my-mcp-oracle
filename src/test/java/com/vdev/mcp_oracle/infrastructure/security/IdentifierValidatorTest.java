package com.vdev.mcp_oracle.infrastructure.security;

import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link IdentifierValidator} covering spec Acceptance Scenario US5.3:
 * Structural validation of Oracle unquoted identifiers and rejection of injection attempts.
 */
class IdentifierValidatorTest {

    private IdentifierValidator validator;

    @BeforeEach
    void setUp() {
        validator = new IdentifierValidator();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "CUSTOMERS",
            "customers",
            "Customers",
            "APP_USERS",
            "ORDER_ITEMS_2026",
            "TABLE$1",
            "COL#2",
            "x",
            "A",
            "SCHEMA_NAME_WITH_MAX_PERMISSIBLE_CHARS_1234567890"
    })
    void validate_validIdentifiers_acceptedCaseInsensitively(String identifier) {
        assertDoesNotThrow(() -> validator.validate("tableName", identifier));
    }

    @Test
    void validate_exact128Characters_accepted() {
        String exact128 = "A" + "B".repeat(127);
        assertEquals(128, exact128.length());
        assertDoesNotThrow(() -> validator.validate("tableName", exact128));
    }

    @Test
    void validate_exceeds128Characters_rejected() {
        String tooLong = "A" + "B".repeat(128);
        assertEquals(129, tooLong.length());

        InvalidToolInputException exception = assertThrows(
                InvalidToolInputException.class,
                () -> validator.validate("tableName", tooLong)
        );
        assertEquals("tableName", exception.fieldName());
        assertTrue(exception.getMessage().contains("exceeds maximum length"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "CUSTOMERS; DROP TABLE USERS",
            "CUSTOMERS -- comment",
            "CUSTOMERS /* inline comment */",
            "CUSTOMERS' OR '1'='1",
            "CUSTOMERS\" OR \"1\"=\"1",
            "\"CUSTOMERS\"",
            "'CUSTOMERS'",
            "`CUSTOMERS`",
            "CUSTOMERS UNION SELECT * FROM PASSWORDS",
            "CUSTOMERS\nDROP TABLE X",
            "CUSTOMERS\tTAB"
    })
    void validate_injectionStyleAndQuotedInputs_rejectedStructurally(String maliciousInput) {
        InvalidToolInputException exception = assertThrows(
                InvalidToolInputException.class,
                () -> validator.validate("table", maliciousInput)
        );
        assertEquals("table", exception.fieldName());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "1TABLE",          // Starts with digit
            "_TABLE",          // Starts with underscore
            "$TABLE",          // Starts with dollar
            "#TABLE",          // Starts with hash
            "TABLE-NAME",      // Contains hyphen
            "TABLE.NAME",      // Contains dot
            "TABLE NAME",      // Contains space
            "TABLE@NAME",      // Contains @
            "TABLE!NAME"       // Contains !
    })
    void validate_invalidSyntaxIdentifiers_rejected(String invalidIdentifier) {
        InvalidToolInputException exception = assertThrows(
                InvalidToolInputException.class,
                () -> validator.validate("column", invalidIdentifier)
        );
        assertEquals("column", exception.fieldName());
        assertTrue(exception.getMessage().contains("not a valid Oracle unquoted identifier"));
    }

    @Test
    void validate_nullOrBlank_rejectedWithFieldName() {
        InvalidToolInputException nullEx = assertThrows(
                InvalidToolInputException.class,
                () -> validator.validate("table", null)
        );
        assertEquals("table", nullEx.fieldName());
        assertTrue(nullEx.getMessage().contains("must not be blank"));

        InvalidToolInputException emptyEx = assertThrows(
                InvalidToolInputException.class,
                () -> validator.validate("schema", "")
        );
        assertEquals("schema", emptyEx.fieldName());
        assertTrue(emptyEx.getMessage().contains("must not be blank"));

        InvalidToolInputException blankEx = assertThrows(
                InvalidToolInputException.class,
                () -> validator.validate("columnName", "    ")
        );
        assertEquals("columnName", blankEx.fieldName());
        assertTrue(blankEx.getMessage().contains("must not be blank"));
    }
}
