package com.tokenplatform.costestimator.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

public class CostEstimatorDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CostEstimationRequest {
        @NotBlank
        private String promptText;
        private Integer estimatedOutputTokens;  // null = auto-estimate (50% of input)
        private List<String> models;            // null = all models
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CostEstimationResponse {
        private int promptTokens;
        private int estimatedOutputTokens;
        private List<ModelCostResult> modelResults;
        private String cheapestModel;
        private String mostExpensiveModel;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModelCostResult {
        private String modelKey;
        private String displayName;
        private int promptTokens;
        private int estimatedOutputTokens;
        private BigDecimal inputCostUsd;
        private BigDecimal outputCostUsd;
        private BigDecimal totalCostUsd;
        private BigDecimal inputPricePer1M;
        private BigDecimal outputPricePer1M;
    }
}
