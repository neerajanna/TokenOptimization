package com.tokenplatform.costestimator.repository;

import com.tokenplatform.costestimator.entity.ModelPricing;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ModelPricingRepository extends JpaRepository<ModelPricing, Long> {
    Optional<ModelPricing> findByModelKeyAndIsCurrentTrue(String modelKey);
    List<ModelPricing> findByIsCurrentTrue();
}
