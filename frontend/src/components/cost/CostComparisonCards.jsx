import React, { useState } from 'react';
import Icon from '../common/Icon.jsx';
import { modelPricing } from '../../data/mockData.js';
import './CostComparisonCards.css';

const BADGE_ICONS = {
  Popular:         'sparkles',
  Cheapest:        'coin',
  Fast:            'zap',
  'Largest Context': 'info',
  '1M Context':    'info',
};

export default function CostComparisonCards({ inputTokens = 10000 }) {
  const [tokens, setTokens] = useState(inputTokens);

  const outputTokens = Math.max(1, Math.floor(tokens / 2));

  const sorted = [...modelPricing].map(m => ({
    ...m,
    inputCost:  (tokens      / 1_000_000) * m.inputPricePer1M,
    outputCost: (outputTokens / 1_000_000) * m.outputPricePer1M,
    totalCost:  (tokens / 1_000_000) * m.inputPricePer1M + (outputTokens / 1_000_000) * m.outputPricePer1M,
  }));

  const maxCost = Math.max(...sorted.map(m => m.totalCost));
  const minCost = Math.min(...sorted.map(m => m.totalCost));

  return (
    <div className="cost-comparison">
      <div className="cc-header">
        <div>
          <h3 className="section-title">Cost Comparison</h3>
          <p className="section-subtitle">Across 6 leading models</p>
        </div>
        <div className="cc-token-input">
          <label htmlFor="cc-tokens" className="cc-token-label">Input tokens:</label>
          <input
            id="cc-tokens"
            type="number"
            className="input cc-number"
            value={tokens}
            min={1}
            max={1000000}
            onChange={e => setTokens(Math.max(1, parseInt(e.target.value) || 1))}
          />
        </div>
      </div>

      <div className="cc-grid">
        {sorted.map(m => {
          const isCheapest = m.totalCost === minCost;
          const isMostExp  = m.totalCost === maxCost;
          const barPct     = (m.totalCost / maxCost) * 100;

          return (
            <div key={m.id} className={`cc-card card ${isCheapest ? 'cheapest' : ''}`}>
              {isCheapest && (
                <span className="cc-cheapest-ribbon">
                  <Icon name="check" size={10} /> Best value
                </span>
              )}

              <div className="cc-card-top">
                <div>
                  <p className="cc-model-name">{m.name}</p>
                  <span
                    className="cc-provider"
                    style={{ color: m.providerColor }}
                  >
                    {m.provider}
                  </span>
                </div>
                {m.tag && (
                  <span className={`badge badge-${m.tagType}`}>
                    <Icon name={BADGE_ICONS[m.tag] || 'info'} size={10} />
                    {m.tag}
                  </span>
                )}
              </div>

              {/* Cost bar */}
              <div className="cc-cost-bar-wrap">
                <div className="progress-bar">
                  <div
                    className="progress-fill"
                    style={{
                      width: `${barPct}%`,
                      background: isCheapest
                        ? 'var(--success)'
                        : isMostExp
                          ? 'var(--danger)'
                          : 'var(--accent)',
                    }}
                  />
                </div>
              </div>

              {/* Total cost */}
              <div className="cc-total">
                <span className="cc-total-val">${m.totalCost.toFixed(6)}</span>
                <span className="cc-total-label">total</span>
              </div>

              {/* Breakdown */}
              <div className="cc-breakdown">
                <div className="cc-breakdown-row">
                  <span>Input ({tokens.toLocaleString()} tokens)</span>
                  <span>${m.inputCost.toFixed(6)}</span>
                </div>
                <div className="cc-breakdown-row">
                  <span>Output (est. {outputTokens.toLocaleString()})</span>
                  <span>${m.outputCost.toFixed(6)}</span>
                </div>
              </div>

              {/* Pricing */}
              <div className="cc-pricing">
                <span>${m.inputPricePer1M}/M input</span>
                <span>${m.outputPricePer1M}/M output</span>
              </div>

              <div className="cc-context">
                <Icon name="info" size={11} />
                {(m.contextWindow / 1000).toFixed(0)}k context window
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
