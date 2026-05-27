package com.tokenplatform.analytics.controller;

import com.tokenplatform.analytics.dto.AnalyticsDtos.*;
import com.tokenplatform.analytics.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(analyticsService.getDashboard(userId, days));
    }

    @GetMapping("/top-prompts")
    public ResponseEntity<List<TopPrompt>> getTopExpensivePrompts(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(analyticsService.getTopExpensivePrompts(userId, limit));
    }

    /**
     * GET /api/analytics/usage-report?startDate=&endDate=&groupBy=DAY|WEEK|MONTH
     * Aggregated token-usage and cost report for a given date range.
     *
     * Parameters:
     *   startDate — ISO date (yyyy-MM-dd), inclusive, defaults to 30 days ago
     *   endDate   — ISO date (yyyy-MM-dd), inclusive, defaults to today
     *   groupBy   — DAY | WEEK | MONTH (default: DAY)
     *
     * Response: 200 OK — UsageReportResponse
     * Errors:   400 Bad Request (invalid date / range exceeds 365 days)
     */
    @GetMapping("/usage-report")
    public ResponseEntity<UsageReportResponse> getUsageReport(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "DAY") GroupBy groupBy) {
        return ResponseEntity.ok(
                analyticsService.getUsageReport(userId, startDate, endDate, groupBy));
    }

    /** Internal endpoint for other services to record events */
    @PostMapping("/internal/events")
    public ResponseEntity<Void> recordEvent(@RequestBody AnalyticsEventRequest request) {
        analyticsService.recordEvent(request);
        return ResponseEntity.accepted().build();
    }

    /**
     * GET /api/analytics/summary?days=30
     *
     * All-in-one analytics payload for the front-end dashboard:
     * KPIs, daily token trend, monthly cost, savings timeline,
     * model distribution, and top-expensive prompts in one round-trip.
     */
    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryResponse> getSummary(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(analyticsService.getAnalyticsSummary(userId, days));
    }
}
