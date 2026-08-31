package com.vdev.mcp_oracle.domain.model;

/**
 * A redacted-by-construction wrapper for credential material (passwords, API keys).
 * <p>
 * Does not expose credentials via {@code toString()}, {@code equals()}, or {@code hashCode()}.
 * Only adapters requiring raw credentials for connection establishment may invoke {@link #reveal()}.
 */
public final class Secret {

    private final char[] value;

    private Secret(char[] value) {
        this.value = value != null ? value.clone() : new char[0];
    }

    /**
     * Creates a {@code Secret} instance from a plaintext string.
     * If plaintext is null, an empty Secret is returned.
     *
     * @param plaintext the plaintext secret, may be null
     * @return the wrapped Secret
     */
    public static Secret of(String plaintext) {
        if (plaintext == null) {
            return new Secret(new char[0]);
        }
        return new Secret(plaintext.toCharArray());
    }

    /**
     * Creates a {@code Secret} instance from a char array.
     * If chars is null, an empty Secret is returned.
     *
     * @param chars the secret character array, may be null
     * @return the wrapped Secret
     */
    public static Secret of(char[] chars) {
        return new Secret(chars);
    }

    /**
     * Returns a copy of the secret character array.
     *
     * @return a copy of the secret value
     */
    public char[] reveal() {
        return value.clone();
    }

    /**
     * Returns true if this secret is empty.
     *
     * @return true if empty
     */
    public boolean isEmpty() {
        return value.length == 0;
    }

    @Override
    public String toString() {
        return "Secret[REDACTED]";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Secret secret = (Secret) o;
        if (this.value.length != secret.value.length) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < this.value.length; i++) {
            result |= this.value[i] ^ secret.value[i];
        }
        return result == 0;
    }

    @Override
    public int hashCode() {
        return 0;
    }
}
