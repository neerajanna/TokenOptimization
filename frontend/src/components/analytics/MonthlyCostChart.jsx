// src/components/analytics/MonthlyCostChart.jsx
import React from 'react';
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid,
  Tooltip, ResponsiveContainer, Cell,
} from 'recharts';
import './MonthlyCostChart.css';

const fmtUsd = v => `$${Number(v).toFixed(2)}`;
const fmtK   = v => v >= 1000 ? `${(v / 1000).toFixed(0)}k` : String(v);

function CostTip({ active, payload, label }) {
  if (!active || !payload?.length) return null;
  return (
    <div className="chart-tooltip">
      <p className="tooltip-date">{label}</p>
      <p className="tooltip-row" style={{ color: '#f0b429' }}>
        <span>Cost:</span>
        <span className="tooltip-value">{fmtUsd(payload[0]?.value ?? 0)}</span>
      </p>
      {payload[1] && (
        <p className="tooltip-row" style={{ color: '#7c6af7' }}>
          <span>Optimisations:</span>
          <span className="tooltip-value">{payload[1].value}</span>
        </p>
      )}
    </div>
  );
}

export default function MonthlyCostChart({ data = [] }) {
  const maxCost    = Math.max(...data.map(d => d.totalCostUsd ?? 0), 0.01);
  const totalCost  = data.reduce((s, d) => s + (d.totalCostUsd ?? 0), 0);
  const avgCost    = data.length ? totalCost / data.length : 0;

  const chartData = data.map(d => ({
    ...d,
    label: d.month?.slice(0, 7) ?? '',   // "2026-05"
    totalCostUsd: +(d.totalCostUsd ?? 0).toFixed(4),
  }));

  return (
    <div className="monthly-cost-chart">
      <div className="mcc-legend">
        <span className="mcc-legend-item">
          <span className="mcc-legend-dot" style={{ background: '#f0b429' }} />
          Monthly Cost (USD)
        </span>
        <span className="mcc-legend-item">
          <span className="mcc-legend-dot" style={{ background: '#7c6af7' }} />
          Optimisations
        </span>
      </div>

      <ResponsiveContainer width="100%" height={200}>
        <BarChart data={chartData} margin={{ top: 6, right: 6, left: -10, bottom: 0 }} barGap={4}>
          <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" vertical={false} />
          <XAxis dataKey="label" tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false} />
          <YAxis yAxisId="cost" tick={{ fill: '#8b949e', fontSize: 11 }} axisLine={false} tickLine={false}
            tickFormatter={v => `$${v.toFixed(1)}`} />
          <YAxis yAxisId="opt"  orientation="right" tick={{ fill: '#8b949e', fontSize: 11 }}
            axisLine={false} tickLine={false} tickFormatter={fmtK} />
          <Tooltip content={<CostTip />} />
          <Bar yAxisId="cost" dataKey="totalCostUsd" name="Cost (USD)" radius={[4, 4, 0, 0]}>
            {chartData.map((d, i) => (
              <Cell key={i}
                fill={d.totalCostUsd >= maxCost * 0.9 ? '#f85149' : '#f0b429'}
                fillOpacity={0.85} />
            ))}
          </Bar>
          <Bar yAxisId="opt" dataKey="optimizationCount" name="Optimisations"
            fill="#7c6af7" fillOpacity={0.6} radius={[4, 4, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>

      <div className="mcc-summary">
        <div className="mcc-stat">
          <span className="mcc-stat-label">6-Month Total</span>
          <span className="mcc-stat-value warning">{fmtUsd(totalCost)}</span>
        </div>
        <div className="mcc-stat">
          <span className="mcc-stat-label">Monthly Avg</span>
          <span className="mcc-stat-value success">{fmtUsd(avgCost)}</span>
        </div>
      </div>
    </div>
  );
}
