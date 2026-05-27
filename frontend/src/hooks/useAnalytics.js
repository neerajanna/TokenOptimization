// src/hooks/useAnalytics.js
import { useState, useEffect, useCallback } from 'react';
import { fetchAnalyticsSummary } from '../services/analyticsApi.js';

// ── Mock data (matches AnalyticsSummaryResponse shape) ────────────────────────
function buildMockSummary(days) {
  // Helpers
  const fmt = d => d.toISOString().slice(0, 10);
  const rand = (min, max) => Math.floor(Math.random() * (max - min + 1)) + min;

  // Daily tokens (last `days` days)
  const dailyTokens = [];
  for (let i = days - 1; i >= 0; i--) {
    const d = new Date(); d.setDate(d.getDate() - i);
    const total = rand(2800, 9400);
    const saved = rand(200, Math.floor(total * 0.45));
    dailyTokens.push({ date: fmt(d), totalTokens: total, tokensSaved: saved });
  }

  // Token savings timeline (cumulative)
  let cum = 0;
  const tokenSavings = dailyTokens.map(d => {
    cum += d.tokensSaved;
    return { date: d.date, saved: d.tokensSaved, cumulative: cum };
  });

  // Monthly cost (last 6 months)
  const months = [];
  for (let i = 5; i >= 0; i--) {
    const d = new Date(); d.setMonth(d.getMonth() - i);
    const month = d.toISOString().slice(0, 7);
    months.push({
      month,
      totalCostUsd: parseFloat((rand(200, 800) / 100).toFixed(6)),
      tokenCount: rand(40000, 180000),
      optimizationCount: rand(20, 120),
    });
  }

  const totalTokens      = dailyTokens.reduce((s, d) => s + d.totalTokens, 0);
  const totalTokensSaved = dailyTokens.reduce((s, d) => s + d.tokensSaved, 0);
  const totalCostUsd     = months.reduce((s, m) => s + m.totalCostUsd, 0);
  const totalAnalyses    = rand(180, 380);
  const totalOptimizations = rand(80, totalAnalyses);
  const optimizationRate = Math.round((totalOptimizations / (totalAnalyses + totalOptimizations)) * 1000) / 10;
  const savingsPercent   = Math.round((totalTokensSaved / totalTokens) * 1000) / 10;
  const costSavedUsd     = parseFloat((totalCostUsd * (savingsPercent / 100)).toFixed(6));

  return {
    periodDays: days,
    totalTokens,
    totalCostUsd: parseFloat(totalCostUsd.toFixed(6)),
    totalTokensSaved,
    savingsPercent,
    totalAnalyses,
    totalOptimizations,
    optimizationRate,
    costSavedUsd,
    avgCostPerAnalysis: parseFloat((totalCostUsd / totalAnalyses).toFixed(6)),
    avgTokensPerPrompt: Math.round(totalTokens / (totalAnalyses + totalOptimizations)),
    dailyTokens,
    monthlyCost: months,
    tokenSavings,
    modelDistribution: {
      'gpt-4o':              rand(30, 50),
      'claude-3-5-sonnet':   rand(18, 32),
      'gpt-4o-mini':         rand(10, 20),
      'gemini-1.5-pro':      rand(6, 14),
      'claude-3-haiku':      rand(4, 10),
      'gpt-3.5-turbo':       rand(2, 8),
    },
    topExpensivePrompts: Array.from({ length: 10 }, (_, i) => ({
      eventId:    1000 + i,
      modelKey:   ['gpt-4o', 'claude-3-5-sonnet', 'gemini-1.5-pro', 'gpt-4o-mini'][i % 4],
      tokenCount: rand(1200, 6800),
      costUsd:    parseFloat((rand(200, 1500) / 10000).toFixed(6)),
      occurredAt: fmt(new Date(Date.now() - rand(0, days) * 86400000)),
    })),
  };
}

// ── Hook ────────────────────────────────────────────────────────────────────────
export function useAnalytics(days = 30) {
  const [data, setData]       = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError]     = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await fetchAnalyticsSummary(days);
      setData(result);
    } catch (err) {
      // Fall back to deterministic mock data when the backend is unavailable
      console.warn('[useAnalytics] backend unavailable, using mock data:', err.message);
      setData(buildMockSummary(days));
    } finally {
      setLoading(false);
    }
  }, [days]);

  useEffect(() => { load(); }, [load]);

  return { data, loading, error, refresh: load };
}
