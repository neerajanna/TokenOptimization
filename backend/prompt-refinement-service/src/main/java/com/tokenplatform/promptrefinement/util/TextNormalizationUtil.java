package com.tokenplatform.promptrefinement.util;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Text normalisation utilities for prompt analysis and refinement.
 */
public final class TextNormalizationUtil {

    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s{2,}");
    private static final Pattern MULTI_NEWLINE    = Pattern.compile("\\n{3,}");
    private static final Pattern SENTENCE_SPLIT   = Pattern.compile("[.!?;\\n]+");

    private TextNormalizationUtil() {}

    /**
     * Collapse multiple consecutive whitespace characters into a single space.
     */
    public static String collapseWhitespace(String text) {
        if (text == null) return "";
        return MULTI_WHITESPACE.matcher(text.trim()).replaceAll(" ");
    }

    /**
     * Reduce three-or-more consecutive blank lines down to two.
     */
    public static String collapseBlankLines(String text) {
        if (text == null) return "";
        return MULTI_NEWLINE.matcher(text).replaceAll("\n\n");
    }

    /**
     * Apply both whitespace and blank-line collapsing.
     */
    public static String normalize(String text) {
        return collapseBlankLines(collapseWhitespace(text));
    }

    /**
     * Split text into non-empty sentence/clause tokens for deduplication analysis.
     */
    public static List<String> splitIntoSentences(String text) {
        if (text == null || text.isBlank()) return List.of();
        return Arrays.stream(SENTENCE_SPLIT.split(text))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
    }

    /**
     * Lowercase + strip punctuation + collapse spaces — produces a normalised key
     * suitable for Jaccard similarity comparison.
     */
    public static String normalizeForComparison(String sentence) {
        if (sentence == null) return "";
        return sentence.toLowerCase()
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
