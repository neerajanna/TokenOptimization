import React, { useState } from 'react';
import { useLocation } from 'react-router-dom';
import Icon from '../common/Icon.jsx';
import './Header.css';

const PAGE_META = {
  '/dashboard':  { title: 'Dashboard',       subtitle: 'Overview of your token usage and savings' },
  '/analyze':    { title: 'Analyze Prompt',  subtitle: 'Count tokens and estimate costs across models' },
  '/optimize':   { title: 'Optimize Prompt', subtitle: 'Reduce tokens while preserving intent' },
  '/templates':  { title: 'Templates',       subtitle: 'Reusable prompt templates' },
  '/history':    { title: 'History',         subtitle: 'All past optimizations and analyses' },
  '/analytics':  { title: 'Analytics',       subtitle: 'Token usage trends and cost insights' },
  '/settings':   { title: 'Settings',        subtitle: 'API keys, preferences, and account' },
};

export default function Header() {
  const { pathname } = useLocation();
  const meta = PAGE_META[pathname] || { title: 'TokenPlatform', subtitle: '' };
  const [notifOpen, setNotifOpen] = useState(false);

  return (
    <header className="app-header">
      {/* ── Page title ─────────────────────────────────── */}
      <div className="header-title">
        <h2>{meta.title}</h2>
        <span className="header-subtitle">{meta.subtitle}</span>
      </div>

      {/* ── Right controls ─────────────────────────────── */}
      <div className="header-controls">
        {/* Search */}
        <div className="header-search">
          <Icon name="search" size={14} className="search-icon" />
          <input
            type="text"
            placeholder="Search prompts, history…"
            className="search-input"
            aria-label="Search"
          />
          <span className="search-shortcut">⌘K</span>
        </div>

        {/* Notifications */}
        <div className="header-notif-wrap">
          <button
            className="header-icon-btn"
            onClick={() => setNotifOpen(o => !o)}
            aria-label="Notifications"
          >
            <Icon name="bell" size={17} />
            <span className="notif-dot" />
          </button>

          {notifOpen && (
            <div className="notif-dropdown">
              <div className="notif-header">
                <span>Notifications</span>
                <button className="btn-ghost" style={{ fontSize: 11, padding: '2px 8px' }}>
                  Mark all read
                </button>
              </div>
              {[
                { icon: 'sparkles', color: 'var(--accent)', text: 'Optimization saved 64 tokens on your latest prompt', time: '2 min ago' },
                { icon: 'warning',  color: 'var(--warning)', text: 'GPT-4 Turbo pricing updated — review your cost estimates', time: '1 hr ago' },
                { icon: 'check',    color: 'var(--success)', text: 'Template "Code Review Request" saved successfully', time: '3 hr ago' },
              ].map((n, i) => (
                <div key={i} className="notif-item">
                  <span className="notif-item-icon" style={{ color: n.color }}>
                    <Icon name={n.icon} size={15} />
                  </span>
                  <div>
                    <p className="notif-item-text">{n.text}</p>
                    <p className="notif-item-time">{n.time}</p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* User */}
        <div className="header-user">
          <div className="header-avatar">AV</div>
          <span className="header-username">Anna</span>
          <Icon name="chevronDown" size={13} style={{ color: 'var(--text-muted)' }} />
        </div>
      </div>
    </header>
  );
}
