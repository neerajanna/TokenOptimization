import React from 'react';
import RecentHistory from '../components/history/RecentHistory.jsx';
import Icon from '../components/common/Icon.jsx';

export default function HistoryPage() {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 24 }}>
      <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', flexWrap: 'wrap', gap: 12 }}>
        <div className="page-header" style={{ marginBottom: 0 }}>
          <h1>History</h1>
          <p>All past prompt analyses and optimizations</p>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <button className="btn btn-secondary">
            <Icon name="filter" size={14} /> Filter
          </button>
          <button className="btn btn-secondary">
            <Icon name="download" size={14} /> Export CSV
          </button>
        </div>
      </div>

      {/* Summary stats strip */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 12 }}>
        {[
          { label: 'Total Entries',    value: '342',     icon: 'history',   color: 'var(--accent)' },
          { label: 'Tokens Saved',     value: '124.8k',  icon: 'zap',       color: 'var(--success)' },
          { label: 'Cost Saved',       value: '$23.48',  icon: 'coin',      color: 'var(--warning)' },
          { label: 'Avg Savings',      value: '38.5%',   icon: 'trendUp',   color: 'var(--cyan)' },
        ].map(s => (
          <div key={s.label} className="card" style={{ padding: '14px 18px', display: 'flex', alignItems: 'center', gap: 12 }}>
            <span style={{ color: s.color, background: 'rgba(255,255,255,0.05)', borderRadius: 'var(--r-md)', width: 36, height: 36, display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
              <Icon name={s.icon} size={17} />
            </span>
            <div>
              <p style={{ fontSize: 18, fontWeight: 800, color: 'var(--text-primary)', letterSpacing: '-0.02em' }}>{s.value}</p>
              <p style={{ fontSize: 11, color: 'var(--text-muted)' }}>{s.label}</p>
            </div>
          </div>
        ))}
      </div>

      <RecentHistory limit={0} showHeader={false} />
    </div>
  );
}
