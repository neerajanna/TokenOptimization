package com.tokenplatform.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class AnalyticsDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyticsEventRequest {
        private Long userId;
        private Long teamId;
        private String eventType;  // TOKEN_ANALYZED, COST_ESTIMATED, PROMPT_REFINED
        private String modelKey;
        private Integer tokenCount;
        private BigDecimal costUsd;
        private Integer tokensSaved;
        private String metadata;   // JSON string
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardResponse {
        private int periodDays;
        private long totalAnalyses;
        private long totalRefinements;
        private long totalTokensSaved;
        private BigDecimal totalCostUsd;
        private List<DailyUsage> tokenUsageTrend;
        private List<DailyCost> costTrend;
        private Map<String, Long> modelDistribution;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DailyUsage {
        private String date;
        private long tokenCount;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DailyCost {
        private String date;
        private BigDecimal costUsd;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TopPrompt {
        private Long eventId;
        private String modelKey;
        private Integer tokenCount;
        private BigDecimal costUsd;
        private LocalDateTime occurredAt;
    }

    // ── Usage-report DTOs ─────────────────────────────────────

    /**
     * Returned by GET /api/analytics/usage-report.
     * Summarises token usage and cost grouped by DAY, WEEK, or MONTH.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UsageReportResponse {
        private String startDate;
        private String endDate;
        private GroupBy groupBy;
        private long totalTokens;
        private BigDecimal totalCostUsd;
        private long totalAnalyses;
        private long totalRefinements;
        private List<UsageReportRow> rows;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UsageReportRow {
        /** Label for the bucket, e.g. "2024-07-01" (DAY), "2024-W27" (WEEK), "2024-07" (MONTH). */
        private String period;
        private long tokenCount;
        private BigDecimal costUsd;
        private long analysisCount;
        private long refinementCount;
    }

    public enum GroupBy { DAY, WEEK, MONTH }

    // ── Comprehensive analytics DTOs ──────────────────────────

    /** One day's token breakdown. */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyTokenBreakdown {
        private String date;          // "2026-05-01"
        private long totalTokens;
        private long tokensSaved;
    }

    /** One calendar month's cost + volume summary. */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyCostPoint {
        private String month;             // "2026-05"
        private BigDecimal totalCostUsd;
        private long tokenCount;
        private long optimizationCount;
    }

    /** Aggregate optimization statistics for a period. */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizationStats {
        private long totalPrompts;
        private long optimizedCount;
        private double optimizationPercent;  // 0-100
        private long totalTokensSaved;
        private double avgTokensSaved;
        private double avgSavingsPct;
    }

    /** One day's token savings, plus running cumulative total. */
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TokenSavingsPoint {
        private String date;
        private long saved;
        private long cumulative;
    }

    /**
     * Single all-in-one response for the analytics dashboard.
     * Aggregates KPIs + time-series + distribution data so the
     * front-end only needs one network round-trip.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyticsSummaryResponse {
        private int periodDays;

        // ── KPI metrics ──────────────────────────────────────
        private long   totalTokens;
        private BigDecimal totalCostUsd;
        private long   totalTokensSaved;
        private double savingsPercent;        // tokens saved / total tokens * 100
        private long   totalAnalyses;
        private long   totalOptimizations;
        private double optimizationRate;      // optimised / total * 100
        private BigDecimal costSavedUsd;
        private BigDecimal avgCostPerAnalysis;
        private long   avgTokensPerPrompt;

        // ── Chart data ───────────────────────────────────────
        private List<DailyTokenBreakdown> dailyTokens;
        private List<MonthlyCostPoint>    monthlyCost;
        private List<TokenSavingsPoint>   tokenSavings;
        private Map<String, Long>         modelDistribution;
        private List<TopPrompt>           topExpensivePrompts;
    }
}
