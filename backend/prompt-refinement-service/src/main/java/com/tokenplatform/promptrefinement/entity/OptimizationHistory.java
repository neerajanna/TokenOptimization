package com.tokenplatform.promptrefinement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Immutable audit-trail entry for every optimisation action applied to a prompt.
 *
 * Maps to the {@code optimization_history} table.  A new row is inserted for
 * every discrete action (ANALYZE, REFINE, COMPRESS, DEDUPLICATE, FILLER_REMOVE,
 * RESTORE); the table is never updated after insert.
 *
 * Note: {@code tokensÎ"} ({@code before_tokens - after_tokens}) is a MySQL
 * generated column — it is NOT annotated with {@code @Column(insertable)} because
 * the database computes it automatically.  Read it via {@link #tokensDelta}.
 *
 * Relationships (within prompt-refinement-service):
 *   - ManyToOne → Prompt          (optional; NULL for ad-hoc prompts)
 *   - ManyToOne → PromptRefinement (optional; set when actionType = REFINE)
 *
 * Cross-service IDs:
 *   - userId  → users.id   (auth-service)
 *   - teamId  → teams.id   (team-service)
 */
@Entity
@Table(
    name = "optimization_history",
    indexes = {
        @Index(name = "idx_opt_history_user",     columnList = "user_id"),
        @Index(name = "idx_opt_history_team",     columnList = "team_id"),
        @Index(name = "idx_opt_history_prompt",   columnList = "prompt_id"),
        @Index(name = "idx_opt_history_action",   columnList = "action_type"),
        @Index(name = "idx_opt_history_occurred", columnList = "occurred_at")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OptimizationHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Author of the action (from auth-service). */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** Team context, if any (from team-service). */
    @Column(name = "team_id")
    private Long teamId;

    // ── Optional FK: the saved Prompt being optimised ──────────────────────────

    /**
     * The {@link Prompt} this action was performed on.
     * NULL when the user ran an optimisation on unsaved (ad-hoc) text.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prompt_id", insertable = false, updatable = false)
    private Prompt prompt;

    @Column(name = "prompt_id")
    private Long promptId;

    // ── Optional FK: the Refinement that produced this entry ───────────────────

    /**
     * The {@link PromptRefinement} that corresponds to this history entry.
     * Only populated when {@link #actionType} is {@link ActionType#REFINE}.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "refinement_id", insertable = false, updatable = false)
    private PromptRefinement refinement;

    @Column(name = "refinement_id")
    private Long refinementId;

    // ── Action details ─────────────────────────────────────────────────────────

    /**
     * The type of optimisation action that was performed.
     */
    @Column(name = "action_type", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private ActionType actionType;

    /** Token count of the prompt BEFORE the action. */
    @Column(name = "before_tokens", nullable = false)
    private Integer beforeTokens;

    /** Token count of the prompt AFTER the action. */
    @Column(name = "after_tokens", nullable = false)
    private Integer afterTokens;

    /**
     * Tokens saved (positive) or added (negative).
     * Computed by MySQL as {@code before_tokens - after_tokens} (STORED generated column).
     * The field is read-only from JPA's perspective.
     */
    @Column(name = "tokens_delta", insertable = false, updatable = false)
    private Integer tokensDelta;

    /**
     * Percentage of tokens saved, in the range [0.00, 100.00].
     * Negative values indicate the prompt grew (rare).
     */
    @Column(name = "savings_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal savingsPercent = BigDecimal.ZERO;

    /**
     * AI model the optimisation was targeted at (e.g. {@code "gpt-4o"}).
     * NULL when the action is model-agnostic (e.g. FILLER_REMOVE).
     */
    @Column(name = "model_key", length = 100)
    private String modelKey;

    /** Optional free-text notes attached by the user or the system. */
    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    // ── Lifecycle ──────────────────────────────────────────────────────────────

    @PrePersist
    protected void onCreate() {
        occurredAt = LocalDateTime.now();
    }

    // ── Enum ───────────────────────────────────────────────────────────────────

    public enum ActionType {
        /** Token count analysis run — no text change. */
        ANALYZE,
        /** Full refinement pass (filler + dedup + compression). */
        REFINE,
        /** Context compression only. */
        COMPRESS,
        /** Duplicate-instruction removal only. */
        DEDUPLICATE,
        /** Filler-phrase removal only. */
        FILLER_REMOVE,
        /** Version rolled back to a previous snapshot. */
        RESTORE
    }
}
