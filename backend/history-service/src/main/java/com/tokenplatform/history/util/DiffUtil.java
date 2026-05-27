package com.tokenplatform.history.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Myers-algorithm-inspired token-level diff utility.
 * Computes the edit operations (ADD / REMOVE / EQUAL) between two texts
 * split by whitespace tokens (words).
 */
public final class DiffUtil {

    public enum Operation { ADD, REMOVE, EQUAL }

    public record DiffSegment(Operation operation, String text) {}

    private DiffUtil() {}

    /**
     * Produce a list of diff segments between {@code original} and {@code revised}.
     * Uses a simple LCS-based approach sufficient for token-level diff display.
     */
    public static List<DiffSegment> diff(String original, String revised) {
        String[] a = tokenize(original);
        String[] b = tokenize(revised);

        // Build LCS table
        int[][] lcs = lcsTable(a, b);

        List<DiffSegment> result = new ArrayList<>();
        backtrack(lcs, a, b, a.length, b.length, result);
        return result;
    }

    /**
     * Count the net token delta: negative means tokens were removed (savings).
     */
    public static int tokenDelta(String original, String revised) {
        return tokenize(revised).length - tokenize(original).length;
    }

    // ── Private helpers ───────────────────────────────────────

    private static String[] tokenize(String text) {
        if (text == null || text.isBlank()) return new String[0];
        return text.trim().split("\\s+");
    }

    private static int[][] lcsTable(String[] a, String[] b) {
        int[][] table = new int[a.length + 1][b.length + 1];
        for (int i = 1; i <= a.length; i++) {
            for (int j = 1; j <= b.length; j++) {
                table[i][j] = a[i - 1].equals(b[j - 1])
                        ? table[i - 1][j - 1] + 1
                        : Math.max(table[i - 1][j], table[i][j - 1]);
            }
        }
        return table;
    }

    private static void backtrack(int[][] lcs, String[] a, String[] b,
                                  int i, int j, List<DiffSegment> result) {
        if (i == 0 && j == 0) return;
        if (i > 0 && j > 0 && a[i - 1].equals(b[j - 1])) {
            backtrack(lcs, a, b, i - 1, j - 1, result);
            result.add(new DiffSegment(Operation.EQUAL, a[i - 1]));
        } else if (j > 0 && (i == 0 || lcs[i][j - 1] >= lcs[i - 1][j])) {
            backtrack(lcs, a, b, i, j - 1, result);
            result.add(new DiffSegment(Operation.ADD, b[j - 1]));
        } else {
            backtrack(lcs, a, b, i - 1, j, result);
            result.add(new DiffSegment(Operation.REMOVE, a[i - 1]));
        }
    }
}
