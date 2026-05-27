import React, { useState } from 'react';
import Icon from '../common/Icon.jsx';
import './OptimizationPanel.css';

const PHASES = [
  {
    key:   'removeRedundancy',
    label: 'Remove Redundancy',
    icon:  'sparkles',
    desc:  'Collapse stacked modifiers and pleonasms. "Explain in detail with complete detailed explanation" → "Explain thoroughly".',
  },
  {
    key:   'removeFiller',
    label: 'Remove Filler Phrases',
    icon:  'x',
    desc:  'Strip discourse markers with no semantic payload. "Please note that it is important to…" → removed.',
  },
  {
    key:   'deduplicateInstructions',
    label: 'Deduplicate Instructions',
    icon:  'copy',
    desc:  'Detect and remove sentences that repeat the same instruction.',
  },
  {
    key:   'compressVerbosity',
    label: 'Compress Verbosity',
    icon:  'zap',
    desc:  'Replace verbose constructs with concise equivalents. "due to the fact that" → "because".',
  },
  {
    key:   'restructureAsList',
    label: 'Restructure as List',
    icon:  'filter',
    desc:  'Convert multi-sentence paragraphs into structured bullet points.',
  },
];

const DEMO = {
  original: `Please note that it is important to explain in detail with complete detailed explanation the microservices architecture pattern. First, you should describe what microservices are. Then you should explain how they communicate. Then you should explain how they communicate. Additionally, you should provide detailed information about service discovery. Finally, you should outline the benefits and drawbacks in complete and comprehensive detail.`,
  optimized: `Explain the microservices architecture pattern thoroughly:\n• Describe microservices.\n• Explain how they communicate.\n• Detail service discovery.\n• Outline benefits and drawbacks.`,
  originalTokens: 112,
  optimizedTokens: 38,
  steps: [
    { phase: 'REDUNDANCY',     before: 'explain in detail with complete detailed explanation', after: 'explain thoroughly', tokensSaved: 8,  applied: true },
    { phase: 'FILLER',         before: 'Please note that it is important to',                  after: '',                  tokensSaved: 9,  applied: true },
    { phase: 'DEDUPLICATION',  before: 'Then you should explain how they communicate. (×2)',   after: '(kept once)',        tokensSaved: 10, applied: true },
    { phase: 'COMPRESSION',    before: 'in complete and comprehensive detail',                  after: 'thoroughly',        tokensSaved: 5,  applied: true },
    { phase: 'RESTRUCTURE',    before: 'First…Then…Additionally…Finally…',                     after: '• bullet list',     tokensSaved: 12, applied: true },
  ],
};

export default function OptimizationPanel() {
  const [options, setOptions] = useState({
    removeRedundancy:        true,
    removeFiller:            true,
    deduplicateInstructions: true,
    compressVerbosity:       true,
    restructureAsList:       false,
  });
  const [text,      setText]      = useState('');
  const [result,    setResult]    = useState(null);
  const [running,   setRunning]   = useState(false);
  const [showDiff,  setShowDiff]  = useState(false);
  const [openStep,  setOpenStep]  = useState(null);

  const toggle = key => setOptions(o => ({ ...o, [key]: !o[key] }));

  const runOptimize = () => {
    if (!text.trim()) return;
    setRunning(true);
    setResult(null);
    // Simulate a short delay for UI feedback
    setTimeout(() => {
      setResult({ ...DEMO, originalText: text, steps: DEMO.steps });
      setRunning(false);
      setShowDiff(true);
    }, 900);
  };

  const savings     = result ? Math.round(((result.originalTokens - result.optimizedTokens) / result.originalTokens) * 100) : 0;
  const intentScore = result ? 94 : 0;

  return (
    <div className="opt-panel">
      <div className="opt-layout">
        {/* ── Left: Input + options ─────────────────────── */}
        <div className="opt-left card">
          <div className="opt-section-head">
            <h3 className="section-title">Input Prompt</h3>
          </div>
          <textarea
            className="input opt-textarea"
            placeholder="Paste your prompt to optimize…"
            value={text}
            onChange={e => { setText(e.target.value); setResult(null); }}
          />

          <div className="opt-divider" />

          <p className="opt-phase-title">
            <Icon name="sparkles" size={14} style={{ color: 'var(--accent)' }} />
            Optimization Phases
          </p>
          <div className="opt-phases">
            {PHASES.map(p => (
              <div key={p.key} className="opt-phase-row">
                <label className="toggle">
                  <input
                    type="checkbox"
                    checked={options[p.key]}
                    onChange={() => toggle(p.key)}
                  />
                  <span className="toggle-track" />
                </label>
                <div className="opt-phase-info">
                  <span className="opt-phase-label">{p.label}</span>
                  <span className="opt-phase-desc">{p.desc}</span>
                </div>
              </div>
            ))}
          </div>

          <button
            className="btn btn-primary opt-run-btn"
            onClick={runOptimize}
            disabled={!text.trim() || running}
          >
            {running ? (
              <>
                <span className="opt-spinner" />
                Optimizing…
              </>
            ) : (
              <>
                <Icon name="optimize" size={15} />
                Optimize Prompt
              </>
            )}
          </button>
        </div>

        {/* ── Right: Results ────────────────────────────── */}
        <div className="opt-right">
          {/* Metrics */}
          {result && (
            <div className="opt-metrics card">
              <div className="opt-metric accent">
                <span className="opt-metric-val">{savings}%</span>
                <span className="opt-metric-lbl">Tokens Saved</span>
              </div>
              <div className="opt-metric success">
                <span className="opt-metric-val">{result.originalTokens - result.optimizedTokens}</span>
                <span className="opt-metric-lbl">Tokens Removed</span>
              </div>
              <div className="opt-metric cyan">
                <span className="opt-metric-val">{intentScore}%</span>
                <span className="opt-metric-lbl">Intent Preserved</span>
              </div>
              <div className="opt-metric warning">
                <span className="opt-metric-val">{result.steps.filter(s => s.applied).length}</span>
                <span className="opt-metric-lbl">Phases Applied</span>
              </div>
            </div>
          )}

          {/* Diff view */}
          {result && showDiff && (
            <div className="opt-diff card">
              <div className="opt-diff-header">
                <h3 className="section-title">Before / After</h3>
                <div className="opt-diff-tabs">
                  <span className="badge badge-danger">Before: {result.originalTokens} tokens</span>
                  <span className="badge badge-success">After: {result.optimizedTokens} tokens</span>
                </div>
              </div>
              <div className="opt-diff-panels">
                <div className="opt-diff-panel before">
                  <p className="opt-diff-label">Original</p>
                  <pre className="opt-diff-text">{text || DEMO.original}</pre>
                </div>
                <div className="opt-diff-panel after">
                  <p className="opt-diff-label">Optimized</p>
                  <pre className="opt-diff-text">{DEMO.optimized}</pre>
                </div>
              </div>
            </div>
          )}

          {/* Steps accordion */}
          {result && (
            <div className="opt-steps card">
              <h3 className="section-title" style={{ padding: '18px 20px 12px' }}>
                Optimization Steps
              </h3>
              {result.steps.map((step, i) => (
                <div key={i} className={`opt-step ${openStep === i ? 'open' : ''}`}>
                  <button
                    className="opt-step-header"
                    onClick={() => setOpenStep(openStep === i ? null : i)}
                  >
                    <span className={`opt-step-dot ${step.applied ? 'applied' : 'skipped'}`} />
                    <span className="opt-step-phase">{step.phase}</span>
                    {step.applied && (
                      <span className="badge badge-success" style={{ marginLeft: 'auto', marginRight: 8 }}>
                        −{step.tokensSaved} tokens
                      </span>
                    )}
                    <Icon name="chevronDown" size={14} className="opt-step-chevron" />
                  </button>
                  {openStep === i && (
                    <div className="opt-step-body">
                      <div className="opt-step-before">
                        <span className="opt-diff-label">Before:</span>
                        <code>{step.before}</code>
                      </div>
                      <div className="opt-step-after">
                        <span className="opt-diff-label" style={{ color: 'var(--success)' }}>After:</span>
                        <code>{step.after}</code>
                      </div>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}

          {/* Empty state */}
          {!result && !running && (
            <div className="opt-empty card">
              <div className="empty-state">
                <Icon name="optimize" size={40} />
                <p>Paste a prompt on the left and click <strong>Optimize Prompt</strong> to see results here.</p>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
