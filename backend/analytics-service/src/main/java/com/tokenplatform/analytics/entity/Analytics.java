// NOTE: Superseded by UsageSummary.java. Kept as reference only. NOT a JPA entity.
package com.tokenplatform.analytics.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Pre-aggregated daily usage summary for a user or team.
 *
 * Maps to the {@code usage_summaries} table.
 *
 * This entity complements {@link AnalyticsEvent} (which stores individual
 * raw events) by providing fast, pre-computed roll-ups used for dashboards
 * and the usage-report endpoint without requiring expensive full-scan queries.
 *
 * A background job (or a DB trigger) should upsert one row per
 * (userId | teamId, summaryType, periodDate) per day.
 *
 * Cross-service IDs:
 *   - userId  → users.id  (auth-service)
 *   - teamId  → teams.id  (team-service)
 */
// @Entity intentionally removed — UsageSummary.java is the active entity for usage_summaries
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Analytics {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * The user whose activity this summary covers.
     * NULL when {@link #summaryType} is {@link SummaryType#TEAM}.
     */
    @Column(name = "user_id")
    private Long userId;

    /**
     * The team whose activity this summary covers.
     * NULL when {@link #summaryType} is {@link SummaryType#USER}.
     */
    @Column(name = "team_id")
    private Long teamId;

    /**
     * Whether this row aggregates a single user's activity or a whole team's.
     */
    @Column(name = "summary_type", nullable = false, length = 10)
    @Enumerated(EnumType.STRING)
    private SummaryType summaryType;

    /**
     * The calendar day this summary covers.
     * One row per (entity, type, day).
     */
    @Column(name = "period_date", nullable = false)
    private LocalDate periodDate;

    // ── Aggregated metrics ─────────────────────────────────────────────────────

    /** Number of token analysis requests on this day. */
    @Column(name = "total_analyses", nullable = false)
    @Builder.Default
    private Integer totalAnalyses = 0;

    /** Total input tokens processed across all analysis requests. */
    @Column(name = "total_tokens", nullable = false)
    @Builder.Default
    private Long totalTokens = 0L;

    /**
     * Total estimated cost in USD across all analysis and estimation requests.
     * Precision: 6 decimal places (sub-cent accuracy for large token volumes).
     */
    @Column(name = "total_cost_usd", nullable = false, precision = 12, scale = 6)
    @Builder.Default
    private BigDecimal totalCostUsd = BigDecimal.ZERO;

    /** Number of prompt-refinement passes on this day. */
    @Column(name = "total_refinements", nullable = false)
    @Builder.Default
    private Integer totalRefinements = 0;

    /**
     * Total tokens saved through all refinement operations on this day.
     * A positive value means the user reduced their token footprint.
     */
    @Column(name = "total_tokens_saved", nullable = false)
    @Builder.Default
    private Long totalTokensSaved = 0L;

    // ── Lifecycle ──────────────────────────────────────────────────────────────

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    @PrePersist
    protected void onCreate() {
        recordedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        recordedAt = LocalDateTime.now();
    }

    // ── Convenience helpers ────────────────────────────────────────────────────

    /** Merge another summary's counters into this one (for incremental upserts). */
    public void accumulate(Analytics other) {
        this.totalAnalyses    += other.totalAnalyses;
        this.totalTokens      += other.totalTokens;
        this.totalCostUsd      = this.totalCostUsd.add(other.totalCostUsd);
        this.totalRefinements += other.totalRefinements;
        this.totalTokensSaved += other.totalTokensSaved;
    }

    // ── Enum ───────────────────────────────────────────────────────────────────

    public enum SummaryType {
        /** Row aggregates a single user's activity. */
        USER,
        /** Row aggregates all members' activity for a team. */
        TEAM
    }
}
