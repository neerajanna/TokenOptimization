package com.tokenplatform.costestimator.service;

import com.tokenplatform.costestimator.client.TokenAnalyzerClient;
import com.tokenplatform.costestimator.dto.CostEstimatorDtos.*;
import com.tokenplatform.costestimator.entity.CostEstimation;
import com.tokenplatform.costestimator.entity.ModelPricing;
import com.tokenplatform.costestimator.repository.CostEstimationRepository;
import com.tokenplatform.costestimator.repository.ModelPricingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CostEstimatorService {

    private final ModelPricingRepository pricingRepository;
    private final CostEstimationRepository estimationRepository;
    private final TokenAnalyzerClient tokenAnalyzerClient;

    /**
     * Estimate cost for a given prompt across multiple models.
     */
    @Transactional
    public CostEstimationResponse estimateCost(CostEstimationRequest request, Long userId) {
        // Get token count from Token Analyzer service
        int promptTokens = tokenAnalyzerClient.countTokens(request.getPromptText(), "gpt-4o");
        int estimatedOutputTokens = request.getEstimatedOutputTokens() != null
                ? request.getEstimatedOutputTokens()
                : (int) (promptTokens * 0.5); // Default: estimate 50% output

        List<String> modelsToCheck = request.getModels() != null && !request.getModels().isEmpty()
                ? request.getModels()
                : pricingRepository.findByIsCurrentTrue().stream()
                    .map(ModelPricing::getModelKey).toList();

        List<ModelCostResult> results = new ArrayList<>();
        for (String modelKey : modelsToCheck) {
            ModelPricing pricing = getPricing(modelKey);
            if (pricing == null) {
                log.warn("No pricing found for model: {}", modelKey);
                continue;
            }

            BigDecimal inputCost = calculateCost(promptTokens, pricing.getInputPricePer1M());
            BigDecimal outputCost = calculateCost(estimatedOutputTokens, pricing.getOutputPricePer1M());
            BigDecimal totalCost = inputCost.add(outputCost);

            results.add(ModelCostResult.builder()
                    .modelKey(modelKey)
                    .displayName(modelKey)
                    .promptTokens(promptTokens)
                    .estimatedOutputTokens(estimatedOutputTokens)
                    .inputCostUsd(inputCost)
                    .outputCostUsd(outputCost)
                    .totalCostUsd(totalCost)
                    .inputPricePer1M(pricing.getInputPricePer1M())
                    .outputPricePer1M(pricing.getOutputPricePer1M())
                    .build());

            // Persist each estimation
            estimationRepository.save(CostEstimation.builder()
                    .userId(userId)
                    .promptTokens(promptTokens)
                    .estimatedOutput(estimatedOutputTokens)
                    .modelKey(modelKey)
                    .inputCost(inputCost)
                    .outputCost(outputCost)
                    .totalCost(totalCost)
                    .currency("USD")
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        results.sort(Comparator.comparing(ModelCostResult::getTotalCostUsd));
        String cheapestModel = results.isEmpty() ? null : results.get(0).getModelKey();
        String mostExpensive = results.isEmpty() ? null : results.get(results.size() - 1).getModelKey();

        return CostEstimationResponse.builder()
                .promptTokens(promptTokens)
                .estimatedOutputTokens(estimatedOutputTokens)
                .modelResults(results)
                .cheapestModel(cheapestModel)
                .mostExpensiveModel(mostExpensive)
                .build();
    }

    @Cacheable(value = "modelPricing", key = "#modelKey")
    public ModelPricing getPricing(String modelKey) {
        return pricingRepository.findByModelKeyAndIsCurrentTrue(modelKey).orElse(null);
    }

    public List<ModelPricing> getAllCurrentPricing() {
        return pricingRepository.findByIsCurrentTrue();
    }

    private BigDecimal calculateCost(int tokens, BigDecimal pricePer1M) {
        return BigDecimal.valueOf(tokens)
                .divide(BigDecimal.valueOf(1_000_000), 10, RoundingMode.HALF_UP)
                .multiply(pricePer1M)
                .setScale(6, RoundingMode.HALF_UP);
    }
}
