package com.tokenplatform.analytics.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "usage_summaries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageSummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "team_id")
    private Long teamId;

    @Column(name = "summary_type", nullable = false, length = 10)
    private String summaryType;  // USER, TEAM

    @Column(name = "period_date", nullable = false)
    private LocalDate periodDate;

    @Column(name = "total_analyses", nullable = false)
    @Builder.Default private Integer totalAnalyses = 0;

    @Column(name = "total_tokens", nullable = false)
    @Builder.Default private Long totalTokens = 0L;

    @Column(name = "total_cost_usd", nullable = false, precision = 12, scale = 6)
    @Builder.Default private BigDecimal totalCostUsd = BigDecimal.ZERO;

    @Column(name = "total_refinements", nullable = false)
    @Builder.Default private Integer totalRefinements = 0;

    @Column(name = "total_tokens_saved", nullable = false)
    @Builder.Default private Long totalTokensSaved = 0L;
}
