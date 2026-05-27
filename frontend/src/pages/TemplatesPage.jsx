import React, { useState } from 'react';
import Icon from '../components/common/Icon.jsx';
import { templates } from '../data/mockData.js';

const CATEGORIES = ['All', 'Engineering', 'Documentation', 'Database', 'Architecture'];

const CATEGORY_COLORS = {
  Engineering:   { bg: 'var(--accent-dim)',   color: 'var(--accent-light)' },
  Documentation: { bg: 'var(--cyan-dim)',     color: 'var(--cyan)' },
  Database:      { bg: 'var(--success-dim)',  color: 'var(--success)' },
  Architecture:  { bg: 'var(--warning-dim)', color: 'var(--warning)' },
};

export default function TemplatesPage() {
  const [cat, setCat] = useState('All');
  const [search, setSearch] = useState('');

  const filtered = templates.filter(t =>
    (cat === 'All' || t.category === cat) &&
    (t.name.toLowerCase().includes(search.toLowerCase()) ||
     t.description.toLowerCase().includes(search.toLowerCase()))
  );

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 24 }}>
      <div className="page-header">
        <h1>Templates</h1>
        <p>Reusable optimized prompt templates — save once, use across projects</p>
      </div>

      {/* Controls */}
      <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
        <div style={{ position: 'relative', flex: 1, minWidth: 200 }}>
          <Icon name="search" size={14} style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)', pointerEvents: 'none' }} />
          <input
            className="input"
            style={{ paddingLeft: 32 }}
            placeholder="Search templates…"
            value={search}
            onChange={e => setSearch(e.target.value)}
          />
        </div>
        <div style={{ display: 'flex', gap: 6, background: 'rgba(255,255,255,0.04)', borderRadius: 'var(--r-md)', padding: '3px', border: '1px solid var(--border)' }}>
          {CATEGORIES.map(c => (
            <button
              key={c}
              onClick={() => setCat(c)}
              style={{
                padding: '5px 12px',
                borderRadius: 'var(--r-sm)',
                fontSize: 12,
                fontWeight: 500,
                cursor: 'pointer',
                transition: 'all var(--t)',
                background: cat === c ? 'var(--accent-dim)' : 'none',
                color: cat === c ? 'var(--accent-light)' : 'var(--text-secondary)',
                border: cat === c ? '1px solid var(--accent-border)' : '1px solid transparent',
              }}
            >
              {c}
            </button>
          ))}
        </div>
        <button className="btn btn-primary">
          <Icon name="plus" size={14} /> New Template
        </button>
      </div>

      {/* Grid */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 16 }}>
        {filtered.map(t => {
          const cat_style = CATEGORY_COLORS[t.category] || {};
          return (
            <div key={t.id} className="card" style={{ padding: 20, display: 'flex', flexDirection: 'column', gap: 14, cursor: 'pointer' }}>
              <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', gap: 8 }}>
                <div>
                  <p style={{ fontSize: 14, fontWeight: 700, color: 'var(--text-primary)' }}>{t.name}</p>
                  <span style={{ fontSize: 10.5, fontWeight: 600, borderRadius: 999, padding: '2px 8px', marginTop: 5, display: 'inline-block', background: cat_style.bg, color: cat_style.color }}>{t.category}</span>
                </div>
                <div style={{ display: 'flex', gap: 4 }}>
                  <button className="btn-ghost" style={{ padding: '6px', borderRadius: 'var(--r-sm)' }}><Icon name="edit" size={13} /></button>
                  <button className="btn-ghost" style={{ padding: '6px', borderRadius: 'var(--r-sm)' }}><Icon name="trash" size={13} /></button>
                </div>
              </div>
              <p style={{ fontSize: 12.5, color: 'var(--text-secondary)', lineHeight: 1.6 }}>{t.description}</p>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', fontSize: 11.5, color: 'var(--text-muted)' }}>
                <span><Icon name="zap" size={11} style={{ verticalAlign: 'middle', marginRight: 4, color: 'var(--accent)' }} />{t.tokens} tokens</span>
                <span style={{ display: 'flex', alignItems: 'center', gap: 5 }}><Icon name="refresh" size={11} />{t.usageCount} uses</span>
              </div>
              <button className="btn btn-secondary" style={{ width: '100%', justifyContent: 'center' }}>
                <Icon name="copy" size={13} /> Use Template
              </button>
            </div>
          );
        })}
      </div>

      {filtered.length === 0 && (
        <div className="card">
          <div className="empty-state">
            <Icon name="templates" size={40} />
            <p>No templates match your search.</p>
          </div>
        </div>
      )}
    </div>
  );
}
