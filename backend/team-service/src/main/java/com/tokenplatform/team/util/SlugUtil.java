package com.tokenplatform.team.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Generates URL-safe slugs from team names.
 * E.g. "My Awesome Team!" → "my-awesome-team"
 */
public final class SlugUtil {

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");
    private static final Pattern LEADING_TRAILING = Pattern.compile("^-|-$");
    private static final int MAX_SLUG_LENGTH = 150;

    private SlugUtil() {}

    /**
     * Convert an arbitrary display name into a lowercase, hyphenated slug.
     *
     * @param name raw team name
     * @return URL-safe slug, truncated to {@value #MAX_SLUG_LENGTH} characters
     */
    public static String toSlug(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name must not be blank");
        }

        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");           // strip accent marks
        String lower      = normalized.toLowerCase(Locale.ROOT);
        String hyphenated = NON_ALPHANUMERIC.matcher(lower).replaceAll("-");
        String trimmed    = LEADING_TRAILING.matcher(hyphenated).replaceAll("");

        return trimmed.length() > MAX_SLUG_LENGTH
                ? trimmed.substring(0, MAX_SLUG_LENGTH)
                : trimmed;
    }

    /**
     * Append a numeric suffix to make a slug unique when a collision is detected.
     * E.g. "my-team" → "my-team-2"
     */
    public static String withSuffix(String base, int suffix) {
        String candidate = base + "-" + suffix;
        return candidate.length() > MAX_SLUG_LENGTH
                ? base.substring(0, MAX_SLUG_LENGTH - String.valueOf(suffix).length() - 1)
                        + "-" + suffix
                : candidate;
    }
}
