// src/components/analytics/TopExpensivePromptsTable.jsx
import React from 'react';
import './TopExpensivePromptsTable.css';

const MODEL_COLORS = {
  'gpt-4o':            '#3fb950',
  'claude-3-5-sonnet': '#f0b429',
  'gpt-4o-mini':       '#58a6ff',
  'gemini-1.5-pro':    '#e3b341',
  'claude-3-haiku':    '#d2a8ff',
  'gpt-3.5-turbo':     '#79c0ff',
};

function fmtDate(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
}

export default function TopExpensivePromptsTable({ prompts = [] }) {
  if (!prompts.length) {
    return (
      <p style={{ color: 'var(--text-muted)', fontSize: 13, textAlign: 'center', padding: '24px 0' }}>
        No prompt data yet.
      </p>
    );
  }

  const maxCost = Math.max(...prompts.map(p => p.costUsd ?? 0), 0.0001);

  return (
    <div className="tep-table-wrap">
      <table className="tep-table">
        <thead>
          <tr>
            <th>#</th>
            <th>Model</th>
            <th>Tokens</th>
            <th>Cost</th>
            <th>Cost Bar</th>
            <th>Date</th>
          </tr>
        </thead>
        <tbody>
          {prompts.map((p, i) => {
            const color = MODEL_COLORS[p.modelKey] ?? '#8b949e';
            const barPct = maxCost > 0 ? ((p.costUsd ?? 0) / maxCost) * 100 : 0;
            return (
              <tr key={p.eventId ?? i}>
                <td className={`tep-rank${i < 3 ? ' top3' : ''}`}>{i + 1}</td>
                <td>
                  <span className="tep-model" style={{ color, borderColor: `${color}40`, background: `${color}15` }}>
                    {p.modelKey ?? 'unknown'}
                  </span>
                </td>
                <td className="tep-tokens">{(p.tokenCount ?? 0).toLocaleString()}</td>
                <td className="tep-cost">${(p.costUsd ?? 0).toFixed(4)}</td>
                <td className="tep-cost-bar-wrap">
                  <div className="tep-cost-bar">
                    <div className="tep-cost-fill"
                      style={{ width: `${barPct}%`, background: i < 3 ? '#f85149' : '#f0b429' }} />
                  </div>
                </td>
                <td className="tep-date">{fmtDate(p.occurredAt)}</td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
