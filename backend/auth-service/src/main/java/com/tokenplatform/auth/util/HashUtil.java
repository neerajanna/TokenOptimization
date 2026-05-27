package com.tokenplatform.auth.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Cryptographic utilities used by the auth service.
 */
public final class HashUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private HashUtil() {}

    /** SHA-256 hex digest of the given string. */
    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * Generate a cryptographically secure random token suitable for use as a
     * refresh-token or invite-token value.
     *
     * @return 64-character hex string (256 bits of entropy)
     */
    public static String generateSecureToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /** Convenience: UUID v4 as a plain string without dashes. */
    public static String randomUuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
