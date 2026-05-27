package com.tokenplatform.tokenanalyzer.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs exclusive to the {@code TokenAnalyzerService} flow.
 *
 * This class covers the combined "analyze + estimate cost" pipeline.
 * The older {@link TokenAnalysisDtos} remains for the raw analysis endpoints.
 */
public class TokenAnalyzerDtos {

    // ── Request ───────────────────────────────────────────────────────────────

    /**
     * Request body for {@code POST /api/tokens/analyzer/analyze}.
     *
     * <pre>
     * {
     *   "promptText": "Summarise the following article in three bullet points...",
     *   "models": ["gpt-4o", "claude-3-5-sonnet"],          // optional
     *   "expectedOutputTokens": 256,                         // optional — estimated by default
     *   "promptId": 42                                        // optional — links to saved prompt
     * }
     * </pre>
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyzeRequest {

        /**
         * The prompt text to analyze.
         * Maximum 500 000 characters (~125 000 tokens for GPT models).
         */
        @NotBlank(message = "promptText must not be blank")
        @Size(max = 500_000, message = "promptText must not exceed 500 000 characters")
        private String promptText;

        /**
         * AI model keys to include in the analysis, e.g. {@code ["gpt-4o", "claude-3-haiku"]}.
         * When omitted, all active models are analyzed.
         */
        private List<String> models;

        /**
         * Caller-provided expected output token count.
         * Used to calculate the output-side cost.
         * When omitted the service applies a heuristic (50 % of input tokens).
         */
        @PositiveOrZero(message = "expectedOutputTokens must be ≥ 0")
        private Integer expectedOutputTokens;

        /** Optional reference to a saved prompt. Not used in calculation logic. */
        private Long promptId;
    }

    // ── Top-level response ────────────────────────────────────────────────────

    /**
     * Full analysis result returned by the analyzer endpoint.
     *
     * <pre>
     * {
     *   "analysisId": 1001,
     *   "promptHash": "abc123...",
     *   "charCount": 412,
     *   "wordCount": 78,
     *   "duplicate": { ... },
     *   "models": [ { ... }, { ... } ],
     *   "cheapestModel": "gemini-1-5-flash",
     *   "analyzedAt": "2026-05-27T10:15:30"
     * }
     * </pre>
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyzeResponse {
        private Long analysisId;
        private String promptHash;
        private int charCount;
        private int wordCount;
        private DuplicateInfo duplicate;
        private List<ModelAnalysis> models;
        /** Model key with the lowest total cost among analyzed models. */
        private String cheapestModel;
        /** Model key with the highest total cost among analyzed models. */
        private String mostExpensiveModel;
        private LocalDateTime analyzedAt;
    }

    // ── Per-model breakdown ───────────────────────────────────────────────────

    /**
     * Per-model token counts, context utilisation, and cost estimates.
     *
     * <pre>
     * {
     *   "modelKey":             "gpt-4o",
     *   "displayName":          "GPT-4o",
     *   "provider":             "OpenAI",
     *   "inputTokens":          312,
     *   "estimatedOutputTokens":156,
     *   "totalTokens":          468,
     *   "contextWindow":        128000,
     *   "contextUsedPercent":   0.24,
     *   "inputCostUsd":         "0.001560",
     *   "outputCostUsd":        "0.002340",
     *   "totalCostUsd":         "0.003900",
     *   "inputPricePer1M":      "5.000000",
     *   "outputPricePer1M":     "15.000000"
     * }
     * </pre>
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModelAnalysis {
        private String modelKey;
        private String displayName;
        private String provider;

        /** Number of tokens in the input prompt for this model's tokenizer. */
        private int inputTokens;

        /**
         * Estimated completion tokens.
         * Either the caller-supplied value or the 50 %-heuristic estimate.
         */
        private int estimatedOutputTokens;

        /** {@link #inputTokens} + {@link #estimatedOutputTokens}. */
        private int totalTokens;

        /** Maximum context window for this model (tokens). */
        private int contextWindow;

        /** Percentage of the context window consumed by the input prompt alone. */
        private double contextUsedPercent;

        /** Cost for the input tokens in USD, 6 d.p. */
        private BigDecimal inputCostUsd;

        /** Cost for the estimated output tokens in USD, 6 d.p. */
        private BigDecimal outputCostUsd;

        /** {@link #inputCostUsd} + {@link #outputCostUsd}. */
        private BigDecimal totalCostUsd;

        /** Current input price per 1 million tokens in USD. */
        private BigDecimal inputPricePer1M;

        /** Current output price per 1 million tokens in USD. */
        private BigDecimal outputPricePer1M;
    }

    // ── Duplicate-detection summary ───────────────────────────────────────────

    /**
     * Summary of duplicate / redundant content detected in the prompt.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DuplicateInfo {
        /** Number of distinct sentences/blocks that appear more than once. */
        private int duplicateBlockCount;
        /** Approximate tokens wasted on duplicate content (GPT-4o basis). */
        private int duplicateTokens;
        /** Human-readable optimisation hints. */
        private List<String> suggestions;
    }

    // ── Simple token-count response (internal / lightweight endpoint) ─────────

    /**
     * Minimal response for the {@code POST /api/tokens/analyzer/count} endpoint.
     * Useful for front-end "live token counter" widgets.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TokenCountResult {
        private int inputTokens;
        private int estimatedOutputTokens;
        private int totalTokens;
        private String modelKey;
    }
}
