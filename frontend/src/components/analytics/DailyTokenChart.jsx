// src/components/analytics/DailyTokenChart.jsx
import React, { useState } from 'react';
import {
  AreaChart, Area, XAxis, YAxis, CartesianGrid,
  Tooltip, ResponsiveContainer, Legend,
} from 'recharts';
import './DailyTokenChart.css';

const fmt = n => n >= 1e6 ? `${(n / 1e6).toFixed(1)}M`
                           : n >= 1e3 ? `${(n / 1e3).toFixed(0)}k` : String(n);

function ChartTip({ active, payload, label }) {
  if (!active || !payload?.length) return null;
  return (
    <div className="chart-tooltip">
      <p className="tooltip-date">{label}</p>
      {payload.map((p, i) => (
        <p key={i} className="tooltip-row" style={{ color: p.color }}>
          <span>{p.name}:</span>
          <span className="tooltip-value">{Number(p.value).toLocaleString()}</span>
        </p>
      ))}
    </div>
  );
}

export default function DailyTokenChart({ data = [] }) {
  const [view, setView] = useState('both'); // 'tokens' | 'saved' | 'both'

  const totalTokens = data.reduce((s, d) => s + (d.totalTokens || 0), 0);
  const totalSaved  = data.reduce((s, d) => s + (d.tokensSaved || 0), 0);
  const savingsPct  = totalTokens > 0 ? ((totalSaved / totalTokens) * 100).toFixed(1) : '0';

  // Shorten x-axis labels
  const chartData = data.map(d => ({
    ...d,
    label: d.date?.slice(5), // "MM-DD"
  }));

  return (
    <div className="daily-token-chart">
      <div className="dtc-tabs">
        {[['both', 'Tokens + Savings'], ['tokens', 'Tokens Only'], ['saved', 'Savings Only']].map(([k, lbl]) => (
          <button key={k} className={`dtc-tab${view === k ? ' active' : ''}`} onClick={() => setView(k)}>{lbl}</button>
        ))}
      </div>

      <ResponsiveContainer width="100%" height={230}>
        <AreaChart data={chartData} margin={{ top: 8, right: 6, left: -8, bottom: 0 }}>
          <defs>
            <linearGradient id="gradToken" x1="0" y1="0" x2="0" y2="1">
              <stop offset="5%"  stopColor="#7c6af7" stopOpacity={0.35} />
              <stop offset="95%" stopColor="#7c6af7" stopOpacity={0} />
            </linearGradient>
            <linearGradient id="gradSaved" x1="0" y1="0" x2="0" y2="1">
              <stop offset="5%"  stopColor="#3fb950" stopOpacity={0.35} />
              <stop offset="95%" stopColor="#3fb950" stopOpacity={0} />
            </linearGradient>
          </defs>
          <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" vertical={false} />
          <XAxis dataKey="label" tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} interval="preserveStartEnd" />
          <YAxis tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={fmt} />
          <Tooltip content={<ChartTip />} />
          {(view === 'both' || view === 'tokens') && (
            <Area type="monotone" dataKey="totalTokens" name="Total Tokens"
              stroke="#7c6af7" fill="url(#gradToken)" strokeWidth={2} dot={false} />
          )}
          {(view === 'both' || view === 'saved') && (
            <Area type="monotone" dataKey="tokensSaved" name="Tokens Saved"
              stroke="#3fb950" fill="url(#gradSaved)" strokeWidth={2} dot={false} />
          )}
        </AreaChart>
      </ResponsiveContainer>

      <div className="dtc-summary">
        <div className="dtc-stat">
          <span className="dtc-stat-label">Total Tokens</span>
          <span className="dtc-stat-value accent">{fmt(totalTokens)}</span>
        </div>
        <div className="dtc-stat">
          <span className="dtc-stat-label">Tokens Saved</span>
          <span className="dtc-stat-value success">{fmt(totalSaved)}</span>
        </div>
        <div className="dtc-stat">
          <span className="dtc-stat-label">Savings Rate</span>
          <span className="dtc-stat-value warning">{savingsPct}%</span>
        </div>
      </div>
    </div>
  );
}
