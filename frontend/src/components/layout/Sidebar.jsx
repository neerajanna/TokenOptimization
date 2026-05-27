import React from 'react';
import { NavLink } from 'react-router-dom';
import Icon from '../common/Icon.jsx';
import './Sidebar.css';

const NAV_ITEMS = [
  { to: '/dashboard', icon: 'dashboard', label: 'Dashboard' },
  { to: '/analyze',   icon: 'analyze',   label: 'Analyze Prompt' },
  { to: '/optimize',  icon: 'optimize',  label: 'Optimize Prompt' },
  { to: '/templates', icon: 'templates', label: 'Templates' },
  { to: '/history',   icon: 'history',   label: 'History' },
  { to: '/analytics', icon: 'analytics', label: 'Analytics' },
];

export default function Sidebar({ collapsed, onToggle }) {
  return (
    <aside className={`sidebar ${collapsed ? 'collapsed' : ''}`}>
      {/* ── Brand ──────────────────────────────────────── */}
      <div className="sidebar-brand">
        <div className="brand-logo">
          <span>TP</span>
        </div>
        {!collapsed && (
          <div className="brand-text">
            <span className="brand-name">TokenPlatform</span>
            <span className="brand-env">Production</span>
          </div>
        )}
      </div>

      {/* ── Main nav ───────────────────────────────────── */}
      <nav className="sidebar-nav">
        <p className="nav-section-label">{!collapsed && 'MAIN MENU'}</p>
        {NAV_ITEMS.map(({ to, icon, label }) => (
          <NavLink
            key={to}
            to={to}
            className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
            title={collapsed ? label : undefined}
          >
            <Icon name={icon} size={18} className="nav-icon" />
            {!collapsed && <span className="nav-label">{label}</span>}
            {!collapsed && to === '/optimize' && (
              <span className="nav-badge">New</span>
            )}
          </NavLink>
        ))}
      </nav>

      {/* ── Bottom section ─────────────────────────────── */}
      <div className="sidebar-footer">
        <NavLink
          to="/settings"
          className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
          title={collapsed ? 'Settings' : undefined}
        >
          <Icon name="settings" size={18} className="nav-icon" />
          {!collapsed && <span className="nav-label">Settings</span>}
        </NavLink>

        <div className="sidebar-divider" />

        <div className="user-card">
          <div className="user-avatar">
            <span>AV</span>
          </div>
          {!collapsed && (
            <div className="user-info">
              <span className="user-name">Anna Venka</span>
              <span className="user-role">Admin</span>
            </div>
          )}
        </div>
      </div>

      {/* ── Toggle button ──────────────────────────────── */}
      <button
        className="sidebar-toggle"
        onClick={onToggle}
        aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
      >
        <Icon name={collapsed ? 'chevronRight' : 'chevronLeft'} size={14} />
      </button>
    </aside>
  );
}
