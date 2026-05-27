import React, { useState, useMemo } from 'react';
import Icon from '../common/Icon.jsx';
import './PromptAnalyzer.css';

const MODELS = [
  { key: 'gpt-4o',            label: 'GPT-4o',            charsPerToken: 4.0, inputPrice: 5.00,  outputPrice: 15.00 },
  { key: 'gpt-4o-mini',       label: 'GPT-4o mini',       charsPerToken: 4.0, inputPrice: 0.15,  outputPrice: 0.60  },
  { key: 'gpt-4-turbo',       label: 'GPT-4 Turbo',       charsPerToken: 4.0, inputPrice: 10.00, outputPrice: 30.00 },
  { key: 'claude-3-5-sonnet', label: 'Claude 3.5 Sonnet', charsPerToken: 3.5, inputPrice: 3.00,  outputPrice: 15.00 },
  { key: 'claude-3-haiku',    label: 'Claude 3 Haiku',    charsPerToken: 3.5, inputPrice: 0.25,  outputPrice: 1.25  },
  { key: 'gemini-1-5-pro',    label: 'Gemini 1.5 Pro',    charsPerToken: 4.0, inputPrice: 3.50,  outputPrice: 10.50 },
];

function estimateTokens(text, model) {
  if (!text) return 0;
  const words     = text.trim().split(/\s+/).length;
  const charBased = Math.ceil(text.length / model.charsPerToken);
  return Math.ceil(charBased * 0.7 + words * 0.3 + 10);
}

function estimateCost(inputTokens, model) {
  const outputTokens = Math.max(1, Math.floor(inputTokens / 2));
  const input  = (inputTokens  / 1_000_000) * model.inputPrice;
  const output = (outputTokens / 1_000_000) * model.outputPrice;
  return { inputTokens, outputTokens, input, output, total: input + output };
}

function detectDuplicates(text) {
  if (!text) return [];
  const sentences = text.split(/(?<=[.!?])\s+/);
  const seen = new Map();
  sentences.forEach(s => {
    const key = s.toLowerCase().replace(/[^a-z0-9 ]/g, ' ').replace(/\s+/g, ' ').trim();
    if (key.length > 10) seen.set(key, (seen.get(key) || 0) + 1);
  });
  return [...seen.entries()].filter(([, c]) => c > 1).map(([k, c]) => ({ text: k, count: c }));
}

export default function PromptAnalyzer({ compact = false }) {
  const [text,  setText]  = useState('');
  const [model, setModel] = useState(MODELS[0]);
  const [analyzed, setAnalyzed] = useState(false);

  const stats = useMemo(() => {
    const chars  = text.length;
    const words  = text.trim() ? text.trim().split(/\s+/).length : 0;
    const tokens = estimateTokens(text, model);
    const cost   = estimateCost(tokens, model);
    const dupes  = detectDuplicates(text);
    return { chars, words, tokens, cost, dupes };
  }, [text, model]);

  const contextPct = Math.min(100, (stats.tokens / 128000) * 100);
  const contextColor = contextPct > 80 ? 'var(--danger)' : contextPct > 50 ? 'var(--warning)' : 'var(--success)';

  return (
    <div className={`prompt-analyzer card ${compact ? 'compact' : ''}`}>
      <div className="pa-header">
        <div>
          <h3 className="section-title">Prompt Analyzer</h3>
          <p className="section-subtitle">Real-time token estimation</p>
        </div>
        <select
          className="input pa-model-select"
          value={model.key}
          onChange={e => setModel(MODELS.find(m => m.key === e.target.value))}
        >
          {MODELS.map(m => <option key={m.key} value={m.key}>{m.label}</option>)}
        </select>
      </div>

      {/* Text area */}
      <div className="pa-textarea-wrap">
        <textarea
          className="input pa-textarea"
          placeholder="Paste your prompt here to analyse token count and estimated cost…"
          value={text}
          onChange={e => { setText(e.target.value); setAnalyzed(false); }}
        />
        <div className="pa-counter">
          <span>{stats.chars.toLocaleString()} chars</span>
          <span className="pa-sep">·</span>
          <span>{stats.words.toLocaleString()} words</span>
          {stats.dupes.length > 0 && (
            <>
              <span className="pa-sep">·</span>
              <span className="pa-warn">
                <Icon name="warning" size={12} />
                {stats.dupes.length} duplicate{stats.dupes.length > 1 ? 's' : ''} detected
              </span>
            </>
          )}
        </div>
      </div>

      {/* Token meter */}
      <div className="pa-token-meter">
        <div className="pa-token-main">
          <span className="pa-token-num">{stats.tokens.toLocaleString()}</span>
          <span className="pa-token-label">estimated tokens</span>
        </div>
        <div className="pa-context">
          <span style={{ color: contextColor }}>{contextPct.toFixed(1)}% of 128k context</span>
          <div className="progress-bar" style={{ marginTop: 6 }}>
            <div
              className="progress-fill"
              style={{ width: `${contextPct}%`, background: contextColor }}
            />
          </div>
        </div>
      </div>

      {/* Cost breakdown */}
      {stats.tokens > 0 && (
        <div className="pa-cost-grid">
          <div className="pa-cost-item">
            <span className="pa-cost-label">Input cost</span>
            <span className="pa-cost-value">${stats.cost.input.toFixed(6)}</span>
          </div>
          <div className="pa-cost-item">
            <span className="pa-cost-label">Est. output cost</span>
            <span className="pa-cost-value">${stats.cost.output.toFixed(6)}</span>
          </div>
          <div className="pa-cost-item highlight">
            <span className="pa-cost-label">Total estimate</span>
            <span className="pa-cost-value total">${stats.cost.total.toFixed(6)}</span>
          </div>
          <div className="pa-cost-item">
            <span className="pa-cost-label">Output tokens</span>
            <span className="pa-cost-value">{stats.cost.outputTokens.toLocaleString()}</span>
          </div>
        </div>
      )}

      {/* Duplicate warnings */}
      {analyzed && stats.dupes.length > 0 && (
        <div className="pa-dupes">
          <p className="pa-dupes-title">
            <Icon name="warning" size={14} style={{ color: 'var(--warning)' }} />
            Duplicate phrases detected — consider optimizing
          </p>
          {stats.dupes.slice(0, 3).map((d, i) => (
            <div key={i} className="pa-dupe-row">
              <span className="pa-dupe-text">"{d.text.substring(0, 60)}…"</span>
              <span className="badge badge-warning">{d.count}×</span>
            </div>
          ))}
        </div>
      )}

      {/* Actions */}
      <div className="pa-actions">
        <button
          className="btn btn-primary"
          disabled={!text.trim()}
          onClick={() => setAnalyzed(true)}
        >
          <Icon name="analyze" size={15} />
          Analyze
        </button>
        {text && (
          <button className="btn btn-secondary" onClick={() => { setText(''); setAnalyzed(false); }}>
            <Icon name="x" size={14} />
            Clear
          </button>
        )}
        {analyzed && text && (
          <button className="btn btn-ghost" style={{ marginLeft: 'auto' }}>
            <Icon name="download" size={14} />
            Export
          </button>
        )}
      </div>
    </div>
  );
}
