import React, { useEffect, useRef, useState } from 'react';
import Icon from '../common/Icon.jsx';
import { dashboardStats } from '../../data/mockData.js';
import './StatsCards.css';

function useCountUp(target, duration = 1200) {
  const [value, setValue] = useState(0);
  useEffect(() => {
    let start = null;
    const step = (ts) => {
      if (!start) start = ts;
      const progress = Math.min((ts - start) / duration, 1);
      // ease out cubic
      const eased = 1 - Math.pow(1 - progress, 3);
      setValue(Math.round(eased * target));
      if (progress < 1) requestAnimationFrame(step);
    };
    requestAnimationFrame(step);
  }, [target, duration]);
  return value;
}

function StatCard({ icon, iconColor, iconBg, label, value, displayValue, change, prefix = '', suffix = '' }) {
  const isPositive = change >= 0;
  return (
    <div className="stat-card card">
      <div className="stat-card-header">
        <span className="stat-icon-wrap" style={{ background: iconBg, color: iconColor }}>
          <Icon name={icon} size={18} />
        </span>
        <span className={`stat-change ${isPositive ? 'pos' : 'neg'}`}>
          <Icon name={isPositive ? 'trendUp' : 'trendDown'} size={12} />
          {Math.abs(change).toFixed(1)}%
        </span>
      </div>
      <div className="stat-value">
        {prefix}<span>{displayValue}</span>{suffix}
      </div>
      <p className="stat-label">{label}</p>
    </div>
  );
}

export default function StatsCards() {
  const tokens  = useCountUp(dashboardStats.totalTokensThisMonth);
  const saved   = useCountUp(Math.round(dashboardStats.costSavedThisMonth * 100));
  const prompts = useCountUp(dashboardStats.promptsOptimized);
  const avg     = useCountUp(Math.round(dashboardStats.avgSavingsPercent * 10));

  const fmtTokens = tokens >= 1_000_000
    ? `${(tokens / 1_000_000).toFixed(2)}M`
    : tokens >= 1000
      ? `${(tokens / 1000).toFixed(0)}k`
      : tokens;

  return (
    <div className="stats-grid">
      <StatCard
        icon="zap"
        iconColor="var(--accent-light)"
        iconBg="var(--accent-dim)"
        label="Total Tokens This Month"
        displayValue={fmtTokens}
        change={dashboardStats.totalTokensChange}
      />
      <StatCard
        icon="coin"
        iconColor="var(--success)"
        iconBg="var(--success-dim)"
        label="Cost Saved This Month"
        prefix="$"
        displayValue={(saved / 100).toFixed(2)}
        change={dashboardStats.costSavedChange}
      />
      <StatCard
        icon="sparkles"
        iconColor="var(--cyan)"
        iconBg="var(--cyan-dim)"
        label="Prompts Optimized"
        displayValue={prompts.toLocaleString()}
        change={dashboardStats.promptsOptimizedChange}
      />
      <StatCard
        icon="trendUp"
        iconColor="var(--warning)"
        iconBg="var(--warning-dim)"
        label="Avg Token Savings"
        displayValue={`${(avg / 10).toFixed(1)}`}
        suffix="%"
        change={dashboardStats.avgSavingsChange}
      />
    </div>
  );
}
