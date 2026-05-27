// src/services/analyticsApi.js
// Thin fetch wrappers for the analytics-service endpoints.
// The Vite dev proxy forwards /api → http://localhost:8080.

const BASE = '/api/analytics';

async function request(path) {
  const res = await fetch(path, {
    headers: { 'Content-Type': 'application/json' },
  });
  if (!res.ok) throw new Error(`Analytics API ${path} → ${res.status}`);
  return res.json();
}

/**
 * GET /api/analytics/summary?days=N
 * Returns AnalyticsSummaryResponse (all-in-one analytics payload).
 */
export async function fetchAnalyticsSummary(days = 30) {
  return request(`${BASE}/summary?days=${days}`);
}

/**
 * GET /api/analytics/dashboard?days=N
 * Returns DashboardResponse (legacy endpoint, still available).
 */
export async function fetchDashboard(days = 30) {
  return request(`${BASE}/dashboard?days=${days}`);
}

/**
 * GET /api/analytics/top-prompts?limit=N
 * Returns list of TopPrompt.
 */
export async function fetchTopPrompts(limit = 10) {
  return request(`${BASE}/top-prompts?limit=${limit}`);
}

/**
 * GET /api/analytics/usage-report?startDate=&endDate=&groupBy=DAY|WEEK|MONTH
 */
export async function fetchUsageReport({ startDate, endDate, groupBy = 'DAY' } = {}) {
  const params = new URLSearchParams({ groupBy });
  if (startDate) params.set('startDate', startDate);
  if (endDate)   params.set('endDate', endDate);
  return request(`${BASE}/usage-report?${params}`);
}
