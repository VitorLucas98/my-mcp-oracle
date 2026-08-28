package com.vdev.mcp_oracle.domain.policy;

import org.junit.jupiter.api.Test;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessPolicyTest {

    @Test
    void isSchemaAllowed_caseInsensitiveAndWhitespaceTrimmed() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR", "FINANCE"), Set.of(), Set.of());
        
        assertTrue(policy.isSchemaAllowed("HR"));
        assertTrue(policy.isSchemaAllowed("hr"));
        assertTrue(policy.isSchemaAllowed(" Hr "));
        assertFalse(policy.isSchemaAllowed("SALES"));
    }

    @Test
    void isSchemaAllowed_emptyAllowedSchemas_failsClosed() {
        AccessPolicy policy = new AccessPolicy(Set.of(), Set.of(), Set.of());
        
        assertFalse(policy.isSchemaAllowed("HR"));
    }

    @Test
    void isTableDenied_caseInsensitiveAndWhitespaceTrimmed() {
        AccessPolicy policy = new AccessPolicy(Set.of(), Set.of("HR.EMPLOYEES"), Set.of());
        
        assertTrue(policy.isTableDenied("HR", "EMPLOYEES"));
        assertTrue(policy.isTableDenied("hr", "employees"));
        assertTrue(policy.isTableDenied(" Hr ", " EMPLOYEES "));
        assertFalse(policy.isTableDenied("HR", "DEPARTMENTS"));
    }

    @Test
    void isTableDenied_denyOverAllowPrecedence() {
        AccessPolicy policy = new AccessPolicy(Set.of("HR"), Set.of("HR.EMPLOYEES"), Set.of());
        
        assertTrue(policy.isSchemaAllowed("HR"));
        assertTrue(policy.isTableDenied("HR", "EMPLOYEES"));
    }

    @Test
    void isColumnMasked_caseInsensitiveAndWhitespaceTrimmed() {
        AccessPolicy policy = new AccessPolicy(Set.of(), Set.of(), Set.of("SALARY", "SSN"));
        
        assertTrue(policy.isColumnMasked("SALARY"));
        assertTrue(policy.isColumnMasked("salary"));
        assertTrue(policy.isColumnMasked(" Salary "));
        assertFalse(policy.isColumnMasked("NAME"));
    }
}
