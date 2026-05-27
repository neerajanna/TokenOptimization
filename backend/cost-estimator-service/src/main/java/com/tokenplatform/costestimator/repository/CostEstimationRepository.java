package com.tokenplatform.costestimator.repository;

import com.tokenplatform.costestimator.entity.CostEstimation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface CostEstimationRepository extends JpaRepository<CostEstimation, Long> {

    List<CostEstimation> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT SUM(e.totalCost) FROM CostEstimation e WHERE e.userId = :userId " +
           "AND e.createdAt >= :from AND e.createdAt < :to")
    BigDecimal sumCostByUserIdAndPeriod(Long userId, LocalDateTime from, LocalDateTime to);
}
