package com.vdev.mcp_oracle.infrastructure.security;

import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Validates Oracle unquoted identifiers for tool parameters (schema, table, column names)
 * per Oracle naming rules (FR-011):
 * <ul>
 *   <li>Must begin with an ASCII letter ([A-Za-z])</li>
 *   <li>May contain letters, digits, underscores, dollar signs, and pound signs ([A-Za-z0-9_$#])</li>
 *   <li>Maximum length of 128 characters</li>
 * </ul>
 * Rejects injection-style inputs, quotes, special characters, and malformed strings structurally
 * before any database access or authorization logic.
 */
@Component
public class IdentifierValidator {

    private static final int MAX_IDENTIFIER_LENGTH = 128;
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_$#]{0,127}$");

    /**
     * Validates that the supplied value is a syntactically valid Oracle unquoted identifier.
     *
     * @param fieldName the name of the tool parameter (for error reporting)
     * @param identifier the identifier value to validate
     * @throws InvalidToolInputException if the identifier is null, blank, exceeds 128 chars,
     *                                   or contains invalid characters
     */
    public void validate(String fieldName, String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new InvalidToolInputException(fieldName, fieldName + " must not be blank");
        }

        if (identifier.length() > MAX_IDENTIFIER_LENGTH) {
            throw new InvalidToolInputException(
                    fieldName,
                    "Identifier exceeds maximum length of " + MAX_IDENTIFIER_LENGTH + " characters: length was " + identifier.length()
            );
        }

        if (!IDENTIFIER_PATTERN.matcher(identifier).matches()) {
            throw new InvalidToolInputException(
                    fieldName,
                    "Identifier '" + identifier + "' is not a valid Oracle unquoted identifier. Must start with a letter and contain only alphanumeric characters, '_', '$', or '#'."
            );
        }
    }
}
