package com.tokenplatform.costestimator.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "cost_estimations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CostEstimation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "analysis_id")
    private Long analysisId;

    @Column(name = "prompt_tokens", nullable = false)
    private Integer promptTokens;

    @Column(name = "estimated_output", nullable = false)
    private Integer estimatedOutput;

    @Column(name = "model_key", nullable = false, length = 100)
    private String modelKey;

    @Column(name = "input_cost", nullable = false, precision = 10, scale = 6)
    private BigDecimal inputCost;

    @Column(name = "output_cost", nullable = false, precision = 10, scale = 6)
    private BigDecimal outputCost;

    @Column(name = "total_cost", nullable = false, precision = 10, scale = 6)
    private BigDecimal totalCost;

    @Column(name = "currency", nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
