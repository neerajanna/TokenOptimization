package com.tokenplatform.analytics.service;

import com.tokenplatform.analytics.dto.AnalyticsDtos.*;
import com.tokenplatform.analytics.entity.AnalyticsEvent;
import com.tokenplatform.analytics.repository.AnalyticsEventRepository;
import com.tokenplatform.analytics.repository.UsageSummaryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final AnalyticsEventRepository eventRepository;
    private final UsageSummaryRepository summaryRepository;

    /**
     * Record an analytics event (called internally by other services).
     */
    @Transactional
    public void recordEvent(AnalyticsEventRequest request) {
        AnalyticsEvent event = AnalyticsEvent.builder()
                .userId(request.getUserId())
                .teamId(request.getTeamId())
                .eventType(request.getEventType())
                .modelKey(request.getModelKey())
                .tokenCount(request.getTokenCount())
                .costUsd(request.getCostUsd())
                .tokensSaved(request.getTokensSaved())
                .metadata(request.getMetadata())
                .occurredAt(LocalDateTime.now())
                .build();
        eventRepository.save(event);
    }

    /**
     * Dashboard overview: usage trends, cost trends, model distribution, savings.
     * Cached per user for 5 minutes.
     */
    @Cacheable(value = "analyticsDashboard", key = "#userId + ':' + #periodDays")
    public DashboardResponse getDashboard(Long userId, int periodDays) {
        LocalDateTime from = LocalDateTime.now().minusDays(periodDays);

        List<DailyUsage> tokenTrend = eventRepository
                .findDailyTokenUsage(userId, from)
                .stream()
                .map(r -> new DailyUsage(
                        (String) r[0],
                        ((Number) r[1]).longValue()))
                .collect(Collectors.toList());

        List<DailyCost> costTrend = eventRepository
                .findDailyCostUsage(userId, from)
                .stream()
                .map(r -> new DailyCost(
                        (String) r[0],
                        (BigDecimal) r[1]))
                .collect(Collectors.toList());

        Map<String, Long> modelDistribution = eventRepository
                .findModelDistribution(userId, from)
                .stream()
                .collect(Collectors.toMap(
                        r -> (String) r[0],
                        r -> ((Number) r[1]).longValue()
                ));

        long totalAnalyses = eventRepository.countByUserIdAndEventTypeAndOccurredAtAfter(
                userId, "TOKEN_ANALYZED", from);
        long totalRefinements = eventRepository.countByUserIdAndEventTypeAndOccurredAtAfter(
                userId, "PROMPT_REFINED", from);
        Long totalTokensSaved = eventRepository.sumTokensSavedByUserSince(userId, from);
        BigDecimal totalCost = eventRepository.sumCostByUserSince(userId, from);

        return DashboardResponse.builder()
                .periodDays(periodDays)
                .totalAnalyses(totalAnalyses)
                .totalRefinements(totalRefinements)
                .totalTokensSaved(totalTokensSaved != null ? totalTokensSaved : 0L)
                .totalCostUsd(totalCost != null ? totalCost : BigDecimal.ZERO)
                .tokenUsageTrend(tokenTrend)
                .costTrend(costTrend)
                .modelDistribution(modelDistribution)
                .build();
    }

    public List<TopPrompt> getTopExpensivePrompts(Long userId, int limit) {
        return eventRepository.findTopCostlyEvents(userId, limit)
                .stream()
                .map(e -> new TopPrompt(e.getId(), e.getModelKey(),
                        e.getTokenCount(), e.getCostUsd(), e.getOccurredAt()))
                .collect(Collectors.toList());
    }

    /**
     * Aggregated usage report over an arbitrary date range, bucketed by DAY, WEEK, or MONTH.
     * Maximum range: 365 days.
     *
     * Dates default to [today - 30 days, today] when omitted.
     */
    public UsageReportResponse getUsageReport(Long userId, String startDateStr,
                                              String endDateStr, GroupBy groupBy) {
        LocalDate end   = endDateStr   != null ? LocalDate.parse(endDateStr)   : LocalDate.now();
        LocalDate start = startDateStr != null ? LocalDate.parse(startDateStr) : end.minusDays(30);

        if (start.isAfter(end)) {
            throw new IllegalArgumentException("startDate must be before or equal to endDate");
        }
        if (start.plusDays(365).isBefore(end)) {
            throw new IllegalArgumentException("Date range must not exceed 365 days");
        }

        LocalDateTime fromDt = start.atStartOfDay();
        LocalDateTime toDt   = end.plusDays(1).atStartOfDay();

        // Fetch all raw events in the range
        List<Object[]> rawDailyTokens = eventRepository.findDailyTokenUsageBetween(userId, fromDt, toDt);
        List<Object[]> rawDailyCost   = eventRepository.findDailyCostUsageBetween(userId, fromDt, toDt);
        List<Object[]> rawAnalyses    = eventRepository.findDailyEventCountBetween(
                userId, "TOKEN_ANALYZED", fromDt, toDt);
        List<Object[]> rawRefinements = eventRepository.findDailyEventCountBetween(
                userId, "PROMPT_REFINED", fromDt, toDt);

        // Index by day string (yyyy-MM-dd)
        Map<String, Long>       tokenByDay      = toMap(rawDailyTokens);
        Map<String, BigDecimal> costByDay       = toCostMap(rawDailyCost);
        Map<String, Long>       analysesByDay   = toMap(rawAnalyses);
        Map<String, Long>       refinementByDay = toMap(rawRefinements);

        // Bucket by requested groupBy
        List<UsageReportRow> rows = new ArrayList<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            LocalDate bucketEnd = bucketEndDate(cursor, groupBy, end);
            String label = bucketLabel(cursor, groupBy);

            long tokens = 0; BigDecimal cost = BigDecimal.ZERO;
            long analyses = 0; long refinements = 0;

            for (LocalDate d = cursor; !d.isAfter(bucketEnd); d = d.plusDays(1)) {
                String key = d.toString();
                tokens      += tokenByDay.getOrDefault(key, 0L);
                cost         = cost.add(costByDay.getOrDefault(key, BigDecimal.ZERO));
                analyses    += analysesByDay.getOrDefault(key, 0L);
                refinements += refinementByDay.getOrDefault(key, 0L);
            }

            rows.add(UsageReportRow.builder()
                    .period(label).tokenCount(tokens).costUsd(cost)
                    .analysisCount(analyses).refinementCount(refinements)
                    .build());

            cursor = bucketEnd.plusDays(1);
        }

        long totalTokens      = rows.stream().mapToLong(UsageReportRow::getTokenCount).sum();
        BigDecimal totalCost  = rows.stream().map(UsageReportRow::getCostUsd)
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        long totalAnalyses    = rows.stream().mapToLong(UsageReportRow::getAnalysisCount).sum();
        long totalRefinements = rows.stream().mapToLong(UsageReportRow::getRefinementCount).sum();

        return UsageReportResponse.builder()
                .startDate(start.toString())
                .endDate(end.toString())
                .groupBy(groupBy)
                .totalTokens(totalTokens)
                .totalCostUsd(totalCost)
                .totalAnalyses(totalAnalyses)
                .totalRefinements(totalRefinements)
                .rows(rows)
                .build();
    }

    // ── Private helpers ───────────────────────────────────────

    /**
     * Comprehensive analytics summary for the front-end dashboard.
     * Includes KPIs, daily token trend, monthly cost, savings timeline,
     * model distribution, and top expensive prompts.
     * Cached per user+period for 5 minutes.
     */
    @Cacheable(value = "analyticsSummary", key = "#userId + ':' + #periodDays")
    public AnalyticsSummaryResponse getAnalyticsSummary(Long userId, int periodDays) {
        LocalDateTime since = LocalDateTime.now().minusDays(periodDays);
        LocalDateTime monthsSince = LocalDateTime.now().minusMonths(6);

        // ── KPI aggregates ───────────────────────────────────────────────────
        long totalAnalyses = eventRepository.countByUserIdAndEventTypeAndOccurredAtAfter(
                userId, "TOKEN_ANALYZED", since);
        long totalOptimizations = eventRepository.countByUserIdAndEventTypeAndOccurredAtAfter(
                userId, "PROMPT_REFINED", since);
        Long totalTokensSaved = eventRepository.sumTokensSavedByUserSince(userId, since);
        BigDecimal totalCost  = eventRepository.sumCostByUserSince(userId, since);

        // ── Daily token trend ─────────────────────────────────────────────────
        Map<String, Long> tokenByDay = eventRepository.findDailyTokenUsage(userId, since)
                .stream().collect(Collectors.toMap(r -> (String) r[0],
                        r -> ((Number) r[1]).longValue()));
        Map<String, Long> savedByDay = eventRepository.findDailyTokenSavings(userId, since)
                .stream().collect(Collectors.toMap(r -> (String) r[0],
                        r -> ((Number) r[1]).longValue()));

        List<DailyTokenBreakdown> dailyTokens = new ArrayList<>();
        LocalDate cursor = LocalDate.now().minusDays(periodDays);
        while (!cursor.isAfter(LocalDate.now())) {
            String key = cursor.toString();
            dailyTokens.add(DailyTokenBreakdown.builder()
                    .date(key)
                    .totalTokens(tokenByDay.getOrDefault(key, 0L))
                    .tokensSaved(savedByDay.getOrDefault(key, 0L))
                    .build());
            cursor = cursor.plusDays(1);
        }
        long totalTokens = dailyTokens.stream().mapToLong(DailyTokenBreakdown::getTotalTokens).sum();

        // ── Token savings timeline (cumulative) ───────────────────────────────
        long running = 0;
        List<TokenSavingsPoint> savingsTimeline = new ArrayList<>();
        for (DailyTokenBreakdown day : dailyTokens) {
            running += day.getTokensSaved();
            savingsTimeline.add(new TokenSavingsPoint(day.getDate(), day.getTokensSaved(), running));
        }

        // ── Monthly cost (last 6 months) ──────────────────────────────────────
        List<MonthlyCostPoint> monthlyCost = eventRepository
                .findMonthlyCostUsage(userId, monthsSince)
                .stream()
                .map(r -> MonthlyCostPoint.builder()
                        .month((String) r[0])
                        .totalCostUsd(r[1] != null ? (BigDecimal) r[1] : BigDecimal.ZERO)
                        .tokenCount(((Number) r[2]).longValue())
                        .optimizationCount(((Number) r[3]).longValue())
                        .build())
                .collect(Collectors.toList());

        // ── Model distribution ────────────────────────────────────────────────
        Map<String, Long> modelDist = eventRepository.findModelDistribution(userId, since)
                .stream().collect(Collectors.toMap(
                        r -> (String) r[0], r -> ((Number) r[1]).longValue()));

        // ── Top expensive prompts ─────────────────────────────────────────────
        List<TopPrompt> topExpensive = eventRepository
                .findTopCostlyEventsPaged(userId, PageRequest.of(0, 10))
                .stream()
                .map(e -> new TopPrompt(e.getId(), e.getModelKey(),
                        e.getTokenCount(), e.getCostUsd(), e.getOccurredAt()))
                .collect(Collectors.toList());

        // ── Optimization stats ────────────────────────────────────────────────
        Object[] optStats = eventRepository.findOptimizationStats(userId, since);
        long savedLong  = totalTokensSaved != null ? totalTokensSaved : 0L;
        BigDecimal cost = totalCost != null ? totalCost : BigDecimal.ZERO;

        double savingsPct      = totalTokens > 0
                ? Math.min(100.0, (double) savedLong / totalTokens * 100) : 0.0;
        double optimizationRate = (totalAnalyses + totalOptimizations) > 0
                ? Math.min(100.0, (double) totalOptimizations / (totalAnalyses + totalOptimizations) * 100)
                : 0.0;
        long avgTokensPerPrompt = (totalAnalyses + totalOptimizations) > 0
                ? totalTokens / (totalAnalyses + totalOptimizations) : 0L;
        BigDecimal avgCostPerAnalysis = totalAnalyses > 0
                ? cost.divide(BigDecimal.valueOf(totalAnalyses), 6, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // Cost saved = tokensSaved × avg cost per token in the period
        BigDecimal costSaved = totalTokens > 0 && savedLong > 0
                ? cost.multiply(BigDecimal.valueOf((double) savedLong / totalTokens))
                       .setScale(6, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return AnalyticsSummaryResponse.builder()
                .periodDays(periodDays)
                .totalTokens(totalTokens)
                .totalCostUsd(cost)
                .totalTokensSaved(savedLong)
                .savingsPercent(Math.round(savingsPct * 10.0) / 10.0)
                .totalAnalyses(totalAnalyses)
                .totalOptimizations(totalOptimizations)
                .optimizationRate(Math.round(optimizationRate * 10.0) / 10.0)
                .costSavedUsd(costSaved)
                .avgCostPerAnalysis(avgCostPerAnalysis)
                .avgTokensPerPrompt(avgTokensPerPrompt)
                .dailyTokens(dailyTokens)
                .monthlyCost(monthlyCost)
                .tokenSavings(savingsTimeline)
                .modelDistribution(modelDist)
                .topExpensivePrompts(topExpensive)
                .build();
    }

    // ── Private helpers ───────────────────────────────────────

    private static Map<String, Long> toMap(List<Object[]> rows) {
        return rows.stream().collect(
                Collectors.toMap(r -> (String) r[0], r -> ((Number) r[1]).longValue()));
    }

    private static Map<String, BigDecimal> toCostMap(List<Object[]> rows) {
        return rows.stream().collect(
                Collectors.toMap(r -> (String) r[0], r -> (BigDecimal) r[1]));
    }

    /** Inclusive end date of the bucket starting at 'start'. */
    private static LocalDate bucketEndDate(LocalDate start, GroupBy groupBy, LocalDate cap) {
        return switch (groupBy) {
            case DAY   -> start;
            case WEEK  -> start.plusDays(6).isBefore(cap) ? start.plusDays(6) : cap;
            case MONTH -> start.withDayOfMonth(start.lengthOfMonth()).isBefore(cap)
                          ? start.withDayOfMonth(start.lengthOfMonth()) : cap;
        };
    }

    private static String bucketLabel(LocalDate start, GroupBy groupBy) {
        return switch (groupBy) {
            case DAY   -> start.toString();                               // 2024-07-01
            case WEEK  -> start + "/W" + start.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR); // 2024-07-01/W27
            case MONTH -> start.format(DateTimeFormatter.ofPattern("yyyy-MM")); // 2024-07
        };
    }
}
