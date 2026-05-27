package com.tokenplatform.promptrefinement.repository;

import com.tokenplatform.promptrefinement.entity.OptimizationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface OptimizationHistoryRepository extends JpaRepository<OptimizationHistory, Long> {

    List<OptimizationHistory> findByUserIdOrderByOccurredAtDesc(Long userId);

    List<OptimizationHistory> findByUserIdAndPromptIdOrderByOccurredAtDesc(Long userId, Long promptId);

    List<OptimizationHistory> findByUserIdAndActionTypeOrderByOccurredAtDesc(
            Long userId, OptimizationHistory.ActionType actionType);

    @Query("SELECT SUM(o.beforeTokens - o.afterTokens) FROM OptimizationHistory o " +
           "WHERE o.userId = :userId AND o.occurredAt >= :since")
    Long sumTokensSavedByUserSince(Long userId, LocalDateTime since);
}
