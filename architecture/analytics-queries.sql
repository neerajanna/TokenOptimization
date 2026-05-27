-- ============================================================
-- Token Platform – Analytics SQL Queries
-- Database: token_platform  |  MySQL 8.0
-- ============================================================

-- ──────────────────────────────────────────────────────────────
-- 1. DAILY TOKEN USAGE (last N days)
-- Returns one row per day with total tokens processed and
-- total tokens saved through prompt optimisation.
-- ──────────────────────────────────────────────────────────────
SELECT
    DATE_FORMAT(occurred_at, '%Y-%m-%d')                           AS day,
    COALESCE(SUM(token_count), 0)                                  AS total_tokens,
    COALESCE(SUM(CASE WHEN tokens_saved > 0 THEN tokens_saved
                      ELSE 0 END), 0)                              AS tokens_saved
FROM analytics_events
WHERE user_id = :userId
  AND occurred_at >= DATE_SUB(NOW(), INTERVAL :days DAY)
GROUP BY day
ORDER BY day;


-- ──────────────────────────────────────────────────────────────
-- 2. MONTHLY COST AGGREGATION (last 6 months)
-- Returns one row per calendar month with total spend, volume,
-- and number of prompt optimisations.
-- ──────────────────────────────────────────────────────────────
SELECT
    DATE_FORMAT(occurred_at, '%Y-%m')                              AS month,
    COALESCE(SUM(cost_usd), 0)                                     AS total_cost_usd,
    COALESCE(SUM(token_count), 0)                                  AS total_tokens,
    SUM(CASE WHEN tokens_saved IS NOT NULL AND tokens_saved > 0
              THEN 1 ELSE 0 END)                                   AS optimization_count
FROM analytics_events
WHERE user_id = :userId
  AND occurred_at >= DATE_SUB(NOW(), INTERVAL 6 MONTH)
GROUP BY month
ORDER BY month;


-- ──────────────────────────────────────────────────────────────
-- 3. PROMPT OPTIMISATION RATE
-- Returns the percentage of events where tokens were saved
-- (i.e. prompts that were actually optimised vs. only analysed).
-- ──────────────────────────────────────────────────────────────
SELECT
    COUNT(*)                                                       AS total_prompts,
    SUM(CASE WHEN tokens_saved IS NOT NULL AND tokens_saved > 0
              THEN 1 ELSE 0 END)                                   AS optimized_count,
    ROUND(
      SUM(CASE WHEN tokens_saved IS NOT NULL AND tokens_saved > 0
               THEN 1 ELSE 0 END) / COUNT(*) * 100, 1
    )                                                              AS optimization_pct,
    COALESCE(
      AVG(CASE WHEN tokens_saved IS NOT NULL AND tokens_saved > 0
               THEN tokens_saved END), 0
    )                                                              AS avg_tokens_saved
FROM analytics_events
WHERE user_id = :userId
  AND occurred_at >= DATE_SUB(NOW(), INTERVAL :days DAY);


-- ──────────────────────────────────────────────────────────────
-- 4. TOP EXPENSIVE PROMPTS
-- Returns the N most costly prompt events for a user.
-- Useful for identifying runaway token usage.
-- ──────────────────────────────────────────────────────────────
SELECT
    id,
    model_key,
    token_count,
    cost_usd,
    tokens_saved,
    occurred_at,
    JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.promptSnippet')) AS prompt_snippet
FROM analytics_events
WHERE user_id  = :userId
  AND cost_usd IS NOT NULL
ORDER BY cost_usd DESC
LIMIT :limit;


-- ──────────────────────────────────────────────────────────────
-- 5. TOKEN SAVINGS TIMELINE
-- Daily savings with a running cumulative total, useful for
-- an area / waterfall chart.
-- ──────────────────────────────────────────────────────────────
SELECT
    DATE_FORMAT(occurred_at, '%Y-%m-%d')                           AS day,
    COALESCE(SUM(CASE WHEN tokens_saved > 0 THEN tokens_saved
                      ELSE 0 END), 0)                              AS daily_saved,
    SUM(
        COALESCE(SUM(CASE WHEN tokens_saved > 0 THEN tokens_saved
                          ELSE 0 END), 0)
    ) OVER (ORDER BY DATE_FORMAT(occurred_at, '%Y-%m-%d'))         AS cumulative_saved
FROM analytics_events
WHERE user_id = :userId
  AND occurred_at >= DATE_SUB(NOW(), INTERVAL :days DAY)
GROUP BY day
ORDER BY day;


-- ──────────────────────────────────────────────────────────────
-- 6. MODEL DISTRIBUTION
-- Number of events per AI model – for a donut/pie chart.
-- ──────────────────────────────────────────────────────────────
SELECT
    COALESCE(model_key, 'unknown')                                 AS model_key,
    COUNT(*)                                                       AS event_count,
    ROUND(COUNT(*) / SUM(COUNT(*)) OVER () * 100, 1)               AS pct
FROM analytics_events
WHERE user_id  = :userId
  AND occurred_at >= DATE_SUB(NOW(), INTERVAL :days DAY)
  AND model_key IS NOT NULL
GROUP BY model_key
ORDER BY event_count DESC;


-- ──────────────────────────────────────────────────────────────
-- 7. COMPREHENSIVE DASHBOARD KPIs (single query)
-- Aggregate totals for the headline KPI strip.
-- ──────────────────────────────────────────────────────────────
SELECT
    COUNT(*)                                                       AS total_events,
    SUM(CASE WHEN event_type = 'TOKEN_ANALYZED'  THEN 1 ELSE 0 END) AS total_analyses,
    SUM(CASE WHEN event_type = 'PROMPT_REFINED'  THEN 1 ELSE 0 END) AS total_refinements,
    COALESCE(SUM(token_count), 0)                                  AS total_tokens,
    COALESCE(SUM(cost_usd), 0)                                     AS total_cost_usd,
    COALESCE(SUM(CASE WHEN tokens_saved > 0 THEN tokens_saved
                      ELSE 0 END), 0)                              AS total_tokens_saved,
    COALESCE(AVG(token_count), 0)                                  AS avg_tokens_per_prompt,
    COALESCE(SUM(cost_usd) / NULLIF(COUNT(*), 0), 0)               AS avg_cost_per_event
FROM analytics_events
WHERE user_id = :userId
  AND occurred_at >= DATE_SUB(NOW(), INTERVAL :days DAY);


-- ──────────────────────────────────────────────────────────────
-- 8. USAGE SUMMARY VIEW (for quick dashboard reads)
-- Create once; the analytics-service also writes to
-- usage_summaries via its background aggregation job.
-- ──────────────────────────────────────────────────────────────
CREATE OR REPLACE VIEW v_daily_usage_summary AS
SELECT
    user_id,
    DATE_FORMAT(occurred_at, '%Y-%m-%d')                           AS day,
    COUNT(*)                                                       AS total_events,
    COALESCE(SUM(token_count), 0)                                  AS total_tokens,
    COALESCE(SUM(cost_usd), 0)                                     AS total_cost_usd,
    COALESCE(SUM(CASE WHEN tokens_saved > 0 THEN tokens_saved
                      ELSE 0 END), 0)                              AS tokens_saved,
    SUM(CASE WHEN event_type = 'PROMPT_REFINED' THEN 1 ELSE 0 END) AS optimizations
FROM analytics_events
GROUP BY user_id, day;
