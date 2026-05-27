import React, { useState } from 'react';
import {
  AreaChart, Area, XAxis, YAxis, CartesianGrid,
  Tooltip, Legend, ResponsiveContainer, LineChart, Line,
} from 'recharts';
import { tokenUsageData, savingsData } from '../../data/mockData.js';
import './TokenUsageGraph.css';

const VIEWS = [
  { key: 'tokens', label: 'Token Volume' },
  { key: 'cost',   label: 'Cost & Savings' },
];

function TokenTooltip({ active, payload, label }) {
  if (!active || !payload?.length) return null;
  return (
    <div className="chart-tooltip">
      <p className="tooltip-date">{label}</p>
      {payload.map((p, i) => (
        <p key={i} className="tooltip-row" style={{ color: p.color }}>
          <span>{p.name}:</span>
          <span className="tooltip-value">
            {p.name.includes('$')
              ? `$${Number(p.value).toFixed(2)}`
              : Number(p.value).toLocaleString()}
          </span>
        </p>
      ))}
    </div>
  );
}

export default function TokenUsageGraph() {
  const [view, setView] = useState('tokens');

  const totalInput  = tokenUsageData.reduce((s, d) => s + d.input, 0);
  const totalOutput = tokenUsageData.reduce((s, d) => s + d.output, 0);
  const totalCost   = tokenUsageData.reduce((s, d) => s + d.cost, 0);

  return (
    <div className="token-graph card">
      {/* Header */}
      <div className="tg-header">
        <div>
          <h3 className="section-title">Token Usage</h3>
          <p className="section-subtitle">Last 14 days</p>
        </div>
        <div className="tg-meta">
          {view === 'tokens' ? (
            <>
              <span className="tg-stat">
                <span className="tg-stat-dot" style={{ background: '#7c6af7' }} />
                {(totalInput / 1000).toFixed(0)}k input
              </span>
              <span className="tg-stat">
                <span className="tg-stat-dot" style={{ background: '#06b6d4' }} />
                {(totalOutput / 1000).toFixed(0)}k output
              </span>
            </>
          ) : (
            <>
              <span className="tg-stat">
                <span className="tg-stat-dot" style={{ background: '#ef4444' }} />
                ${totalCost.toFixed(2)} spent
              </span>
              <span className="tg-stat">
                <span className="tg-stat-dot" style={{ background: '#10b981' }} />
                ${savingsData.reduce((s,d)=>s+d.saved,0).toFixed(2)} saved
              </span>
            </>
          )}
          <div className="tg-tabs">
            {VIEWS.map(v => (
              <button
                key={v.key}
                className={`tg-tab ${view === v.key ? 'active' : ''}`}
                onClick={() => setView(v.key)}
              >
                {v.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      {/* Chart */}
      <div className="tg-chart-wrap">
        {view === 'tokens' ? (
          <ResponsiveContainer width="100%" height={230}>
            <AreaChart data={tokenUsageData} margin={{ top: 8, right: 8, left: -10, bottom: 0 }}>
              <defs>
                <linearGradient id="gInput" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%"  stopColor="#7c6af7" stopOpacity={0.35} />
                  <stop offset="95%" stopColor="#7c6af7" stopOpacity={0} />
                </linearGradient>
                <linearGradient id="gOutput" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%"  stopColor="#06b6d4" stopOpacity={0.3} />
                  <stop offset="95%" stopColor="#06b6d4" stopOpacity={0} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" vertical={false} />
              <XAxis dataKey="date" tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} />
              <YAxis tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={v => `${(v/1000).toFixed(0)}k`} />
              <Tooltip content={<TokenTooltip />} />
              <Legend wrapperStyle={{ paddingTop: 12, fontSize: 12 }} />
              <Area type="monotone" dataKey="input"  name="Input Tokens"  stroke="#7c6af7" strokeWidth={2.5} fill="url(#gInput)"  dot={false} activeDot={{ r: 5, strokeWidth: 0, fill: '#7c6af7' }} />
              <Area type="monotone" dataKey="output" name="Output Tokens" stroke="#06b6d4" strokeWidth={2.5} fill="url(#gOutput)" dot={false} activeDot={{ r: 5, strokeWidth: 0, fill: '#06b6d4' }} />
            </AreaChart>
          </ResponsiveContainer>
        ) : (
          <ResponsiveContainer width="100%" height={230}>
            <AreaChart data={savingsData} margin={{ top: 8, right: 8, left: -10, bottom: 0 }}>
              <defs>
                <linearGradient id="gSpent" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%"  stopColor="#ef4444" stopOpacity={0.25} />
                  <stop offset="95%" stopColor="#ef4444" stopOpacity={0} />
                </linearGradient>
                <linearGradient id="gSaved" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%"  stopColor="#10b981" stopOpacity={0.3} />
                  <stop offset="95%" stopColor="#10b981" stopOpacity={0} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" vertical={false} />
              <XAxis dataKey="date" tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} />
              <YAxis tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={v => `$${v.toFixed(2)}`} />
              <Tooltip content={<TokenTooltip />} />
              <Legend wrapperStyle={{ paddingTop: 12, fontSize: 12 }} />
              <Area type="monotone" dataKey="spent" name="Cost Spent ($)" stroke="#ef4444" strokeWidth={2.5} fill="url(#gSpent)" dot={false} activeDot={{ r: 5, strokeWidth: 0, fill: '#ef4444' }} />
              <Area type="monotone" dataKey="saved" name="Cost Saved ($)" stroke="#10b981" strokeWidth={2.5} fill="url(#gSaved)" dot={false} activeDot={{ r: 5, strokeWidth: 0, fill: '#10b981' }} />
            </AreaChart>
          </ResponsiveContainer>
        )}
      </div>
    </div>
  );
}
