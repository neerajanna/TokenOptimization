package com.tokenplatform.costestimator.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "model_pricing")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ModelPricing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "model_key", nullable = false, unique = true, length = 100)
    private String modelKey;

    @Column(name = "input_price_per_1m", nullable = false, precision = 10, scale = 6)
    private BigDecimal inputPricePer1M;

    @Column(name = "output_price_per_1m", nullable = false, precision = 10, scale = 6)
    private BigDecimal outputPricePer1M;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "USD";

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "is_current", nullable = false)
    private Boolean isCurrent = true;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
