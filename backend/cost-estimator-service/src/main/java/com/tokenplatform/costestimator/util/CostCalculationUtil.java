package com.tokenplatform.costestimator.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Stateless helper for token-cost arithmetic.
 * All calculations use BigDecimal to avoid floating-point drift on financial values.
 */
public final class CostCalculationUtil {

    private static final BigDecimal TOKENS_PER_MILLION = BigDecimal.valueOf(1_000_000);
    private static final int COST_SCALE = 6;

    private CostCalculationUtil() {}

    /**
     * Cost = (tokenCount / 1_000_000) * pricePerMillion
     *
     * @param tokenCount    number of tokens
     * @param pricePer1M    price in USD per 1 million tokens
     * @return cost rounded to 6 decimal places (sub-cent precision)
     */
    public static BigDecimal computeCost(int tokenCount, BigDecimal pricePer1M) {
        if (tokenCount <= 0 || pricePer1M == null) return BigDecimal.ZERO;
        return BigDecimal.valueOf(tokenCount)
                .divide(TOKENS_PER_MILLION, 10, RoundingMode.HALF_UP)
                .multiply(pricePer1M)
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Estimate completion tokens when the caller has not specified an expected output.
     * Default heuristic: 50 % of input tokens (conservative midpoint).
     */
    public static int estimateOutputTokens(int promptTokens) {
        return Math.max(1, promptTokens / 2);
    }

    /**
     * Percentage savings between original and optimised cost, rounded to 2 dp.
     */
    public static double savingsPercent(BigDecimal original, BigDecimal optimised) {
        if (original == null || original.compareTo(BigDecimal.ZERO) == 0) return 0.0;
        return original.subtract(optimised)
                .divide(original, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
