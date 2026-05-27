// src/components/analytics/TokenSavingsChart.jsx
import React from 'react';
import {
  AreaChart, Area, XAxis, YAxis, CartesianGrid,
  Tooltip, ResponsiveContainer, ReferenceLine,
} from 'recharts';
import './TokenSavingsChart.css';

const fmt = n => n >= 1e6 ? `${(n / 1e6).toFixed(1)}M`
                           : n >= 1e3 ? `${(n / 1e3).toFixed(0)}k` : String(n);

function SavingsTip({ active, payload, label }) {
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

export default function TokenSavingsChart({ data = [], totalTokensSaved = 0, savingsPercent = 0 }) {
  const chartData = data.map(d => ({ ...d, label: d.date?.slice(5) }));
  const peak = Math.max(...data.map(d => d.saved ?? 0), 0);
  const avgDaily = data.length ? Math.round(totalTokensSaved / data.length) : 0;

  return (
    <div className="token-savings-chart">
      <div className="tsc-kpis">
        <div className="tsc-kpi">
          <span className="tsc-kpi-label">Total Saved</span>
          <span className="tsc-kpi-value success">{fmt(totalTokensSaved)}</span>
        </div>
        <div className="tsc-kpi">
          <span className="tsc-kpi-label">Savings %</span>
          <span className="tsc-kpi-value accent">{savingsPercent}%</span>
        </div>
        <div className="tsc-kpi">
          <span className="tsc-kpi-label">Daily Avg</span>
          <span className="tsc-kpi-value cyan">{fmt(avgDaily)}</span>
        </div>
      </div>

      <ResponsiveContainer width="100%" height={200}>
        <AreaChart data={chartData} margin={{ top: 8, right: 6, left: -8, bottom: 0 }}>
          <defs>
            <linearGradient id="gradCumulative" x1="0" y1="0" x2="0" y2="1">
              <stop offset="5%"  stopColor="#3fb950" stopOpacity={0.4} />
              <stop offset="95%" stopColor="#3fb950" stopOpacity={0} />
            </linearGradient>
            <linearGradient id="gradDaily" x1="0" y1="0" x2="0" y2="1">
              <stop offset="5%"  stopColor="#58a6ff" stopOpacity={0.35} />
              <stop offset="95%" stopColor="#58a6ff" stopOpacity={0} />
            </linearGradient>
          </defs>
          <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" vertical={false} />
          <XAxis dataKey="label" tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} interval="preserveStartEnd" />
          <YAxis tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={fmt} />
          <Tooltip content={<SavingsTip />} />
          <Area type="monotone" dataKey="cumulative" name="Cumulative Saved"
            stroke="#3fb950" fill="url(#gradCumulative)" strokeWidth={2} dot={false} />
          <Area type="monotone" dataKey="saved" name="Daily Saved"
            stroke="#58a6ff" fill="url(#gradDaily)" strokeWidth={1.5} dot={false} />
          {peak > 0 && (
            <ReferenceLine y={peak} stroke="#f0b429" strokeDasharray="4 3"
              label={{ value: `Peak: ${fmt(peak)}`, fill: '#f0b429', fontSize: 10, position: 'right' }} />
          )}
        </AreaChart>
      </ResponsiveContainer>
    </div>
  );
}
