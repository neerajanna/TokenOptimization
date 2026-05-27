// src/components/analytics/OptimizationMetrics.jsx
import React from 'react';
import './OptimizationMetrics.css';

const MODEL_COLORS = [
  '#7c6af7', '#3fb950', '#f0b429', '#58a6ff',
  '#ff7b72', '#e3b341', '#d2a8ff',
];

function Gauge({ pct = 0 }) {
  const r = 44;
  const circ = 2 * Math.PI * r;
  const dash = (pct / 100) * circ;
  const color = pct >= 70 ? '#3fb950' : pct >= 40 ? '#f0b429' : '#7c6af7';

  return (
    <div className="opt-gauge">
      <svg width="120" height="120" viewBox="0 0 120 120">
        <circle className="opt-gauge-bg"   cx="60" cy="60" r={r} strokeWidth="10" />
        <circle className="opt-gauge-fill" cx="60" cy="60" r={r} strokeWidth="10"
          stroke={color}
          strokeDasharray={`${dash} ${circ}`}
          strokeDashoffset={0} />
      </svg>
      <div className="opt-gauge-label">
        <span className="opt-gauge-pct">{pct.toFixed(1)}%</span>
        <span className="opt-gauge-sub">optimised</span>
      </div>
    </div>
  );
}

export default function OptimizationMetrics({ data, modelDistribution = {} }) {
  const {
    optimizationRate   = 0,
    totalOptimizations = 0,
    totalAnalyses      = 0,
    totalTokensSaved   = 0,
    avgTokensPerPrompt = 0,
  } = data ?? {};

  const fmtK = n => n >= 1000 ? `${(n / 1000).toFixed(1)}k` : String(n);

  // Sort model distribution
  const models = Object.entries(modelDistribution)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 7);
  const maxCount = models[0]?.[1] ?? 1;

  return (
    <div className="opt-metrics">
      <div className="opt-gauge-wrap">
        <Gauge pct={optimizationRate} />
        <div className="opt-gauge-stats">
          {[
            ['Optimised', totalOptimizations.toLocaleString()],
            ['Analysed',  totalAnalyses.toLocaleString()],
            ['Tokens Saved', fmtK(totalTokensSaved)],
            ['Avg Len', `${fmtK(avgTokensPerPrompt)} tok`],
          ].map(([lbl, val]) => (
            <div className="opt-gs-row" key={lbl}>
              <span className="opt-gs-label">{lbl}</span>
              <span className="opt-gs-value">{val}</span>
            </div>
          ))}
        </div>
      </div>

      {models.length > 0 && (
        <div className="opt-model-dist">
          {models.map(([key, count], i) => (
            <div className="opt-model-row" key={key}>
              <div className="opt-model-meta">
                <span className="opt-model-name">{key}</span>
                <span className="opt-model-count">{count.toLocaleString()}</span>
              </div>
              <div className="opt-model-bar">
                <div className="opt-model-fill"
                  style={{ width: `${(count / maxCount) * 100}%`, background: MODEL_COLORS[i % MODEL_COLORS.length] }} />
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
