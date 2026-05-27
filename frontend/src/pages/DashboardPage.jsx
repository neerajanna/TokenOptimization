import React from 'react';
import StatsCards      from '../components/dashboard/StatsCards.jsx';
import TokenUsageGraph from '../components/dashboard/TokenUsageGraph.jsx';
import PromptAnalyzer  from '../components/analyzer/PromptAnalyzer.jsx';
import RecentHistory   from '../components/history/RecentHistory.jsx';
import './DashboardPage.css';

export default function DashboardPage() {
  return (
    <div className="dashboard">
      <div className="page-header">
        <h1>Good morning, Anna 👋</h1>
        <p>Here's your token utilization summary for today — May 27, 2026</p>
      </div>

      {/* ── Row 1: Stats ──────────────────────────────── */}
      <section className="dash-section">
        <StatsCards />
      </section>

      {/* ── Row 2: Graph ──────────────────────────────── */}
      <section className="dash-section">
        <TokenUsageGraph />
      </section>

      {/* ── Row 3: Analyzer + History ─────────────────── */}
      <section className="dash-bottom">
        <PromptAnalyzer compact />
        <RecentHistory limit={5} />
      </section>
    </div>
  );
}
