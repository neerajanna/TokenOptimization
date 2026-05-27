// src/pages/AnalyticsPage.jsx
import React, { useState } from 'react';
import { useAnalytics } from '../hooks/useAnalytics.js';
import DailyTokenChart from '../components/analytics/DailyTokenChart.jsx';
import MonthlyCostChart from '../components/analytics/MonthlyCostChart.jsx';
import OptimizationMetrics from '../components/analytics/OptimizationMetrics.jsx';
import TopExpensivePromptsTable from '../components/analytics/TopExpensivePromptsTable.jsx';
import TokenSavingsChart from '../components/analytics/TokenSavingsChart.jsx';
import Icon from '../components/common/Icon.jsx';
import './AnalyticsPage.css';

const PERIOD_OPTIONS = [
  { label: '7d',  days: 7  },
  { label: '14d', days: 14 },
  { label: '30d', days: 30 },
  { label: '90d', days: 90 },
];

const fmtK   = n => n >= 1e6 ? `${(n / 1e6).toFixed(2)}M` : n >= 1e3 ? `${(n / 1e3).toFixed(1)}k` : String(n ?? 0);
const fmtUsd = v => `$${Number(v ?? 0).toFixed(2)}`;

function KPICard({ label, value, valueColor, sub, icon }) {
  return (
    <div className="card analytics-kpi">
      <div className="analytics-kpi-top">
        <span className="analytics-kpi-label">{label}</span>
        {icon && <span className="analytics-kpi-icon">{icon}</span>}
      </div>
      <p className="analytics-kpi-value" style={{ color: valueColor }}>{value}</p>
      {sub && <p className="analytics-kpi-sub">{sub}</p>}
    </div>
  );
}

function Section({ title, subtitle, action, children }) {
  return (
    <div className="card analytics-section">
      <div className="analytics-section-header">
        <div>
          <h3 className="section-title" style={{ marginBottom: subtitle ? 2 : 0 }}>{title}</h3>
          {subtitle && <p className="section-subtitle">{subtitle}</p>}
        </div>
        {action && <div className="analytics-section-action">{action}</div>}
      </div>
      {children}
    </div>
  );
}

function Skeleton({ height = 200 }) {
  return <div className="analytics-skeleton" style={{ height }} />;
}

export default function AnalyticsPage() {
  const [periodIdx, setPeriodIdx] = useState(2); // default 30d
  const { days } = PERIOD_OPTIONS[periodIdx];
  const { data, loading, refresh } = useAnalytics(days);

  const kpis = data ? [
    {
      label: 'Total Tokens',
      value: fmtK(data.totalTokens),
      valueColor: 'var(--accent)',
      sub: `${fmtK(data.avgTokensPerPrompt)} avg / prompt`,
      icon: <Icon name="zap" size={15} color="var(--accent)" />,
    },
    {
      label: 'Total Cost',
      value: fmtUsd(data.totalCostUsd),
      valueColor: 'var(--warning)',
      sub: `${fmtUsd(data.avgCostPerAnalysis)} avg / analysis`,
      icon: <Icon name="coin" size={15} color="var(--warning)" />,
    },
    {
      label: 'Cost Saved',
      value: fmtUsd(data.costSavedUsd),
      valueColor: 'var(--success)',
      sub: `${data.savingsPercent}% of total spend`,
      icon: <Icon name="trendDown" size={15} color="var(--success)" />,
    },
    {
      label: 'Optimisation Rate',
      value: `${data.optimizationRate}%`,
      valueColor: data.optimizationRate >= 60 ? 'var(--success)' : 'var(--accent-light)',
      sub: `${data.totalOptimizations.toLocaleString()} of ${(data.totalAnalyses + data.totalOptimizations).toLocaleString()} prompts`,
      icon: <Icon name="sparkles" size={15} color="var(--accent-light)" />,
    },
  ] : [];

  return (
    <div className="analytics-page">
      {/* ── Page header ─────────────────────────────── */}
      <div className="analytics-page-header">
        <div className="page-header" style={{ marginBottom: 0 }}>
          <h1>Analytics</h1>
          <p>Token usage trends, cost breakdown, and optimisation insights</p>
        </div>
        <div className="analytics-header-actions">
          <div className="dtc-tabs">
            {PERIOD_OPTIONS.map((opt, i) => (
              <button key={opt.label}
                className={`dtc-tab${i === periodIdx ? ' active' : ''}`}
                onClick={() => setPeriodIdx(i)}>
                {opt.label}
              </button>
            ))}
          </div>
          <button
            className="btn-primary"
            style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 13, padding: '7px 14px' }}
            onClick={refresh}>
            <Icon name="refresh" size={14} />
            Refresh
          </button>
        </div>
      </div>

      {/* ── KPI strip ───────────────────────────────── */}
      <div className="analytics-kpi-grid">
        {loading
          ? Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="card analytics-kpi"><Skeleton height={72} /></div>
            ))
          : kpis.map(k => <KPICard key={k.label} {...k} />)
        }
      </div>

      {/* ── Row 2: Daily tokens + Savings ───────────── */}
      <div className="analytics-row-2">
        <Section title="Daily Token Usage"
          subtitle={`Token volume and savings over the last ${days} days`}>
          {loading ? <Skeleton /> : <DailyTokenChart data={data?.dailyTokens ?? []} />}
        </Section>

        <Section title="Token Savings Timeline"
          subtitle="Cumulative tokens saved through optimisation">
          {loading
            ? <Skeleton />
            : <TokenSavingsChart
                data={data?.tokenSavings ?? []}
                totalTokensSaved={data?.totalTokensSaved ?? 0}
                savingsPercent={data?.savingsPercent ?? 0} />
          }
        </Section>
      </div>

      {/* ── Row 3: Monthly cost + Optimisation ──────── */}
      <div className="analytics-row-3">
        <Section title="Monthly Cost" subtitle="Spend and optimisation activity by month">
          {loading ? <Skeleton /> : <MonthlyCostChart data={data?.monthlyCost ?? []} />}
        </Section>

        <Section title="Optimisation Metrics"
          subtitle="Prompt optimisation rate and model distribution">
          {loading
            ? <Skeleton height={260} />
            : <OptimizationMetrics data={data} modelDistribution={data?.modelDistribution ?? {}} />
          }
        </Section>
      </div>

      {/* ── Row 4: Top expensive prompts ────────────── */}
      <Section title="Top Expensive Prompts"
        subtitle="Highest-cost events in the selected period"
        action={
          <span style={{ fontSize: 11, color: 'var(--text-muted)', padding: '3px 10px',
            background: 'rgba(255,255,255,0.04)', borderRadius: 'var(--r-sm)',
            border: '1px solid var(--border)' }}>
            Top 10
          </span>
        }>
        {loading
          ? <Skeleton height={280} />
          : <TopExpensivePromptsTable prompts={data?.topExpensivePrompts ?? []} />
        }
      </Section>
    </div>
  );
}
