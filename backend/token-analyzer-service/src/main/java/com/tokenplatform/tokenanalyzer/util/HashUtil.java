package com.tokenplatform.tokenanalyzer.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * SHA-256 hashing utility for prompt deduplication and cache key generation.
 */
public final class HashUtil {

    private HashUtil() {}

    /**
     * Returns the lowercase hex SHA-256 digest of the given text.
     *
     * @param text input string (normalised to UTF-8)
     * @return 64-character hex string
     */
    public static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    /**
     * Normalise whitespace then hash — ensures equivalent prompts map to the same key.
     */
    public static String normalizedHash(String text) {
        String normalized = text == null ? "" : text.trim().replaceAll("\\s+", " ");
        return sha256(normalized);
    }
}
