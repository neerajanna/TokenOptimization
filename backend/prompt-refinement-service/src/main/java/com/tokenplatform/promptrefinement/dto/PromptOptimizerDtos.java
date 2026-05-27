package com.tokenplatform.promptrefinement.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs for the {@code PromptOptimizerService} pipeline.
 *
 * <p>This pipeline goes beyond the basic {@code RefinementDtos} by adding:</p>
 * <ul>
 *   <li>Intra-sentence redundant modifier detection and collapse</li>
 *   <li>Paragraph-to-structured-points restructuring</li>
 *   <li>Per-phase before/after snapshots for diff rendering</li>
 *   <li>Intent preservation scoring</li>
 * </ul>
 */
public class PromptOptimizerDtos {

    // ── Request ───────────────────────────────────────────────────────────────

    /**
     * Request body for {@code POST /api/prompts/optimize}.
     *
     * <pre>
     * {
     *   "promptText": "Explain in detail with complete detailed explanation...",
     *   "removeRedundancy":         true,
     *   "removeFiller":             true,
     *   "deduplicateInstructions":  true,
     *   "compressVerbosity":        true,
     *   "restructureAsList":        true,
     *   "targetModel":             "gpt-4o"
     * }
     * </pre>
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizeRequest {

        @NotBlank(message = "promptText must not be blank")
        @Size(max = 500_000, message = "promptText must not exceed 500 000 characters")
        private String promptText;

        /**
         * Detect and collapse intra-sentence redundant modifiers.
         * Example: "Explain in detail with complete detailed explanation" → "Explain thoroughly"
         */
        private boolean removeRedundancy = true;

        /**
         * Strip filler phrases that add no semantic value.
         * Example: "Please note that the system will restart" → "The system will restart"
         */
        private boolean removeFiller = true;

        /**
         * Remove instruction sentences that are repeated verbatim or near-verbatim.
         */
        private boolean deduplicateInstructions = true;

        /**
         * Apply lexical verbosity-compression rules.
         * Example: "due to the fact that" → "because"
         */
        private boolean compressVerbosity = true;

        /**
         * Convert multi-sentence instruction paragraphs into structured bullet points.
         * Example: "First do X. Then do Y. Finally do Z." → "• Do X\n• Do Y\n• Do Z"
         */
        private boolean restructureAsList = true;

        /**
         * AI model used to calibrate token counts.
         * Defaults to {@code gpt-4o} (cl100k_base, 4 chars/token).
         */
        @Pattern(regexp = "^[a-z0-9\\-_.]+$", message = "Invalid model key format")
        private String targetModel = "gpt-4o";

        /** Optional reference to a saved prompt — stored on the persisted record. */
        private Long promptId;
    }

    // ── Top-level response ────────────────────────────────────────────────────

    /**
     * Full optimization result.
     *
     * <pre>
     * {
     *   "optimizationId":        2001,
     *   "originalText":          "Explain in detail...",
     *   "optimizedText":         "Explain thoroughly...",
     *   "originalTokens":        45,
     *   "optimizedTokens":       12,
     *   "tokensSaved":           33,
     *   "savingsPercent":        "73.33",
     *   "intentPreservationScore": 96,
     *   "steps": [ ... ],
     *   "redundanciesFound": [ ... ],
     *   "analyzedAt":            "2026-05-27T10:15:30"
     * }
     * </pre>
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizationResponse {
        private Long optimizationId;
        private String originalText;
        private String optimizedText;
        private int originalTokens;
        private int optimizedTokens;
        private int tokensSaved;
        /** Percentage saved, rounded to 2 decimal places. e.g. {@code "73.33"} */
        private BigDecimal savingsPercent;
        /**
         * 0–100 score indicating how much of the original intent is preserved.
         * 100 = all core actions and subjects present; 0 = none.
         */
        private int intentPreservationScore;
        /** Ordered list of optimization phases applied. */
        private List<OptimizationStep> steps;
        /** Detail of every redundant phrase detected and what it was collapsed to. */
        private List<RedundancyDetail> redundanciesFound;
        private LocalDateTime analyzedAt;
    }

    // ── Per-phase step ────────────────────────────────────────────────────────

    /**
     * One phase of the optimization pipeline with before/after text for diff rendering.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizationStep {
        /**
         * Phase identifier.
         * One of: {@code REDUNDANCY, FILLER, DEDUPLICATION, COMPRESSION, RESTRUCTURE}
         */
        private String phase;
        private String description;
        /** Text entering this phase. */
        private String before;
        /** Text leaving this phase. */
        private String after;
        private int tokensSaved;
        /** Number of individual changes made in this phase. */
        private int changeCount;
        /** Whether any change was actually applied (false = phase was a no-op). */
        private boolean applied;
    }

    // ── Redundancy detail ─────────────────────────────────────────────────────

    /**
     * One detected redundant phrase and its replacement.
     *
     * <pre>
     * {
     *   "originalPhrase":  "in detail with complete detailed explanation",
     *   "replacedWith":    "thoroughly",
     *   "reason":          "Stacked synonymous modifiers: [in detail, complete, detailed, explanation]",
     *   "tokensSaved":     6
     * }
     * </pre>
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RedundancyDetail {
        private String originalPhrase;
        private String replacedWith;
        private String reason;
        private int tokensSaved;
    }
}
