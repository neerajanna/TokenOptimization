package com.tokenplatform.costestimator.controller;

import com.tokenplatform.costestimator.dto.CostEstimatorDtos.*;
import com.tokenplatform.costestimator.entity.ModelPricing;
import com.tokenplatform.costestimator.service.CostEstimatorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/costs")
@RequiredArgsConstructor
public class CostEstimatorController {

    private final CostEstimatorService costEstimatorService;

    @PostMapping("/estimate")
    public ResponseEntity<CostEstimationResponse> estimate(
            @Valid @RequestBody CostEstimationRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(costEstimatorService.estimateCost(request, userId));
    }

    @GetMapping("/models/pricing")
    public ResponseEntity<List<ModelPricing>> getAllPricing() {
        return ResponseEntity.ok(costEstimatorService.getAllCurrentPricing());
    }
}
