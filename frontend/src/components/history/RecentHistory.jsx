import React, { useState } from 'react';
import Icon from '../common/Icon.jsx';
import { recentHistory } from '../../data/mockData.js';
import './RecentHistory.css';

function fmt(dateStr) {
  const d = new Date(dateStr);
  return d.toLocaleDateString('en-GB', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
}

export default function RecentHistory({ limit = 7, showHeader = true }) {
  const [page,   setPage]   = useState(0);
  const [filter, setFilter] = useState('all');

  const filtered = filter === 'all'
    ? recentHistory
    : recentHistory.filter(r => r.status === filter);

  const rows = limit ? filtered.slice(page * limit, page * limit + limit) : filtered;

  return (
    <div className="rh-wrap card">
      {showHeader && (
        <div className="rh-header">
          <div>
            <h3 className="section-title">Recent History</h3>
            <p className="section-subtitle">{filtered.length} optimization{filtered.length !== 1 ? 's' : ''}</p>
          </div>
          <div className="rh-filters">
            {['all', 'optimized', 'analyzed'].map(f => (
              <button
                key={f}
                className={`rh-filter-btn ${filter === f ? 'active' : ''}`}
                onClick={() => setFilter(f)}
              >
                {f.charAt(0).toUpperCase() + f.slice(1)}
              </button>
            ))}
          </div>
        </div>
      )}

      <div className="rh-table-wrap">
        <table className="rh-table">
          <thead>
            <tr>
              <th>Prompt</th>
              <th>Model</th>
              <th>Tokens</th>
              <th>Saved</th>
              <th>Cost</th>
              <th>Date</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {rows.map(row => (
              <tr key={row.id} className="rh-row">
                <td className="rh-prompt-cell">
                  <span className={`rh-status-dot ${row.status}`} />
                  <span className="rh-prompt-text truncate">{row.promptSnippet}</span>
                </td>
                <td>
                  <span className="rh-model">{row.model}</span>
                </td>
                <td className="rh-tokens">
                  <span className="rh-orig">{row.originalTokens}</span>
                  <Icon name="chevronRight" size={10} style={{ color: 'var(--text-muted)' }} />
                  <span className="rh-opt">{row.optimizedTokens}</span>
                </td>
                <td>
                  <span className="rh-savings-pct">−{row.savingsPercent.toFixed(1)}%</span>
                </td>
                <td>
                  <span className="rh-cost">${row.cost.toFixed(4)}</span>
                </td>
                <td className="rh-date">{fmt(row.date)}</td>
                <td>
                  <button className="btn-ghost rh-action" aria-label="View">
                    <Icon name="eye" size={14} />
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      {limit && filtered.length > limit && (
        <div className="rh-pagination">
          <button
            className="btn btn-ghost"
            disabled={page === 0}
            onClick={() => setPage(p => p - 1)}
          >
            <Icon name="chevronLeft" size={14} />
            Prev
          </button>
          <span className="rh-page-info">
            {page + 1} / {Math.ceil(filtered.length / limit)}
          </span>
          <button
            className="btn btn-ghost"
            disabled={(page + 1) * limit >= filtered.length}
            onClick={() => setPage(p => p + 1)}
          >
            Next
            <Icon name="chevronRight" size={14} />
          </button>
        </div>
      )}
    </div>
  );
}
