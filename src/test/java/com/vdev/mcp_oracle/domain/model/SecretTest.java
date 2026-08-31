package com.vdev.mcp_oracle.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecretTest {

    @Test
    void toStringIsRedacted() {
        Secret secret = Secret.of("super-secret-password-123");
        assertEquals("Secret[REDACTED]", secret.toString());
        assertFalse(secret.toString().contains("super-secret"));
    }

    @Test
    void revealReturnsOriginalValue() {
        String original = "mypassword";
        Secret secret = Secret.of(original);
        assertArrayEquals(original.toCharArray(), secret.reveal());
    }

    @Test
    void revealReturnsDefensiveCopy() {
        Secret secret = Secret.of("immutable");
        char[] revealed = secret.reveal();
        revealed[0] = 'X';
        assertArrayEquals("immutable".toCharArray(), secret.reveal());
    }

    @Test
    void nullAndEmptyHandling() {
        Secret nullSecret = Secret.of((String) null);
        assertNotNull(nullSecret);
        assertTrue(nullSecret.isEmpty());
        assertEquals(0, nullSecret.reveal().length);
        assertEquals("Secret[REDACTED]", nullSecret.toString());

        Secret emptySecret = Secret.of("");
        assertNotNull(emptySecret);
        assertTrue(emptySecret.isEmpty());
        assertEquals(0, emptySecret.reveal().length);

        Secret nullCharSecret = Secret.of((char[]) null);
        assertNotNull(nullCharSecret);
        assertTrue(nullCharSecret.isEmpty());
    }

    @Test
    void equalsAndHashCode() {
        Secret secret1 = Secret.of("password");
        Secret secret2 = Secret.of("password");
        Secret secret3 = Secret.of("other");
        Secret secret4 = Secret.of("pass");

        assertEquals(secret1, secret2);
        assertNotEquals(secret1, secret3);
        assertNotEquals(secret1, secret4);
        assertNotEquals(secret1, null);
        assertNotEquals(secret1, "password");

        assertEquals(0, secret1.hashCode());
        assertEquals(0, secret2.hashCode());
        assertEquals(0, secret3.hashCode());
    }
}
