package com.tokenplatform.analytics.repository;

import com.tokenplatform.analytics.entity.AnalyticsEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, Long> {

    long countByUserIdAndEventTypeAndOccurredAtAfter(Long userId, String eventType, LocalDateTime after);

    @Query("SELECT SUM(e.tokensSaved) FROM AnalyticsEvent e WHERE e.userId = :userId AND e.occurredAt >= :since")
    Long sumTokensSavedByUserSince(Long userId, LocalDateTime since);

    @Query("SELECT SUM(e.costUsd) FROM AnalyticsEvent e WHERE e.userId = :userId AND e.occurredAt >= :since")
    BigDecimal sumCostByUserSince(Long userId, LocalDateTime since);

    @Query("SELECT DATE_FORMAT(e.occurredAt, '%Y-%m-%d') as day, SUM(e.tokenCount) " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId AND e.occurredAt >= :since " +
           "GROUP BY day ORDER BY day")
    List<Object[]> findDailyTokenUsage(Long userId, LocalDateTime since);

    @Query("SELECT DATE_FORMAT(e.occurredAt, '%Y-%m-%d') as day, SUM(e.costUsd) " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId AND e.occurredAt >= :since " +
           "GROUP BY day ORDER BY day")
    List<Object[]> findDailyCostUsage(Long userId, LocalDateTime since);

    @Query("SELECT e.modelKey, COUNT(e) FROM AnalyticsEvent e " +
           "WHERE e.userId = :userId AND e.occurredAt >= :since AND e.modelKey IS NOT NULL " +
           "GROUP BY e.modelKey")
    List<Object[]> findModelDistribution(Long userId, LocalDateTime since);

    @Query("SELECT e FROM AnalyticsEvent e WHERE e.userId = :userId AND e.costUsd IS NOT NULL " +
           "ORDER BY e.costUsd DESC")
    List<AnalyticsEvent> findTopCostlyEvents(Long userId, int limit);

    // ── Range-bounded queries for usage-report ────────────────

    @Query("SELECT DATE_FORMAT(e.occurredAt, '%Y-%m-%d') as day, SUM(e.tokenCount) " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId " +
           "AND e.occurredAt >= :from AND e.occurredAt < :to " +
           "GROUP BY day ORDER BY day")
    List<Object[]> findDailyTokenUsageBetween(Long userId, LocalDateTime from, LocalDateTime to);

    @Query("SELECT DATE_FORMAT(e.occurredAt, '%Y-%m-%d') as day, SUM(e.costUsd) " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId " +
           "AND e.occurredAt >= :from AND e.occurredAt < :to " +
           "GROUP BY day ORDER BY day")
    List<Object[]> findDailyCostUsageBetween(Long userId, LocalDateTime from, LocalDateTime to);

    @Query("SELECT DATE_FORMAT(e.occurredAt, '%Y-%m-%d') as day, COUNT(e) " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId AND e.eventType = :eventType " +
           "AND e.occurredAt >= :from AND e.occurredAt < :to " +
           "GROUP BY day ORDER BY day")
    List<Object[]> findDailyEventCountBetween(Long userId, String eventType,
                                              LocalDateTime from, LocalDateTime to);

    // ── New comprehensive analytics queries ───────────────────

    @Query("SELECT DATE_FORMAT(e.occurredAt, '%Y-%m') as month, " +
           "SUM(e.costUsd) as totalCost, " +
           "SUM(e.tokenCount) as totalTokens, " +
           "SUM(CASE WHEN e.tokensSaved IS NOT NULL AND e.tokensSaved > 0 THEN 1 ELSE 0 END) as optCount " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId AND e.occurredAt >= :since " +
           "GROUP BY month ORDER BY month")
    List<Object[]> findMonthlyCostUsage(Long userId, LocalDateTime since);

    @Query("SELECT DATE_FORMAT(e.occurredAt, '%Y-%m-%d') as day, " +
           "COALESCE(SUM(CASE WHEN e.tokensSaved IS NOT NULL AND e.tokensSaved > 0 " +
           "               THEN e.tokensSaved ELSE 0 END), 0) as saved " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId AND e.occurredAt >= :since " +
           "GROUP BY day ORDER BY day")
    List<Object[]> findDailyTokenSavings(Long userId, LocalDateTime since);

    @Query("SELECT " +
           "COUNT(e) as total, " +
           "SUM(CASE WHEN e.tokensSaved IS NOT NULL AND e.tokensSaved > 0 THEN 1 ELSE 0 END) as optimized, " +
           "COALESCE(SUM(CASE WHEN e.tokensSaved IS NOT NULL AND e.tokensSaved > 0 " +
           "               THEN e.tokensSaved ELSE 0 END), 0) as totalSaved " +
           "FROM AnalyticsEvent e WHERE e.userId = :userId AND e.occurredAt >= :since")
    Object[] findOptimizationStats(Long userId, LocalDateTime since);

    @Query("SELECT e FROM AnalyticsEvent e WHERE e.userId = :userId AND e.costUsd IS NOT NULL " +
           "ORDER BY e.costUsd DESC")
    List<AnalyticsEvent> findTopCostlyEventsPaged(Long userId, org.springframework.data.domain.Pageable pageable);
}
