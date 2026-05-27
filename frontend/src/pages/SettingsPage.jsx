import React, { useState } from 'react';
import Icon from '../components/common/Icon.jsx';

function SettingRow({ icon, iconColor, label, description, children }) {
  return (
    <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', gap: 20, padding: '18px 0', borderBottom: '1px solid var(--border)' }}>
      <div style={{ display: 'flex', gap: 14, flex: 1 }}>
        <span style={{ width: 36, height: 36, borderRadius: 'var(--r-md)', background: 'rgba(255,255,255,0.05)', display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0, color: iconColor || 'var(--text-secondary)' }}>
          <Icon name={icon} size={17} />
        </span>
        <div>
          <p style={{ fontSize: 13.5, fontWeight: 600, color: 'var(--text-primary)' }}>{label}</p>
          <p style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 3, lineHeight: 1.5 }}>{description}</p>
        </div>
      </div>
      <div style={{ flexShrink: 0 }}>{children}</div>
    </div>
  );
}

function SectionCard({ title, icon, children }) {
  return (
    <div className="card" style={{ padding: '0 24px 8px' }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '20px 0 0', marginBottom: 4 }}>
        <Icon name={icon} size={16} style={{ color: 'var(--accent)' }} />
        <h3 style={{ fontSize: 15, fontWeight: 700 }}>{title}</h3>
      </div>
      {children}
    </div>
  );
}

export default function SettingsPage() {
  const [notifications, setNotifications] = useState({ email: true, browser: true, weekly: false });
  const [defaultModel, setDefaultModel]   = useState('gpt-4o');
  const [apiKeyVisible, setApiKeyVisible] = useState(false);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 24, maxWidth: 760 }}>
      <div className="page-header">
        <h1>Settings</h1>
        <p>Manage your account, API keys, and preferences</p>
      </div>

      {/* ── Profile ────────────────────────────────── */}
      <SectionCard title="Profile" icon="user">
        <SettingRow icon="user" iconColor="var(--accent)" label="Display Name" description="Name shown across the dashboard">
          <input className="input" style={{ width: 220 }} defaultValue="Anna Venka" />
        </SettingRow>
        <SettingRow icon="info" label="Email" description="Used for billing and notifications">
          <input className="input" style={{ width: 220 }} defaultValue="anna@company.io" type="email" />
        </SettingRow>
        <div style={{ paddingTop: 12, paddingBottom: 12 }}>
          <button className="btn btn-primary">Save Profile</button>
        </div>
      </SectionCard>

      {/* ── API Keys ───────────────────────────────── */}
      <SectionCard title="API Keys" icon="key">
        <SettingRow icon="key" iconColor="var(--warning)" label="OpenAI API Key" description="Used for GPT-4o and GPT-4o mini models">
          <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
            <input
              className="input"
              style={{ width: 220, fontFamily: 'monospace' }}
              type={apiKeyVisible ? 'text' : 'password'}
              defaultValue="sk-proj-xxxxxxxxxxxxxxxxxxxx"
            />
            <button className="btn btn-ghost" onClick={() => setApiKeyVisible(v => !v)}>
              <Icon name="eye" size={14} />
            </button>
          </div>
        </SettingRow>
        <SettingRow icon="key" iconColor="var(--cyan)" label="Anthropic API Key" description="Used for Claude 3.5 Sonnet and Claude 3 Haiku">
          <input className="input" style={{ width: 220, fontFamily: 'monospace' }} type="password" defaultValue="sk-ant-api03-xxxx" />
        </SettingRow>
        <SettingRow icon="key" iconColor="var(--info)" label="Google AI API Key" description="Used for Gemini 1.5 Pro">
          <input className="input" style={{ width: 220, fontFamily: 'monospace' }} type="password" defaultValue="" placeholder="Not configured" />
        </SettingRow>
        <div style={{ paddingTop: 12, paddingBottom: 12 }}>
          <button className="btn btn-primary">Save API Keys</button>
        </div>
      </SectionCard>

      {/* ── Preferences ────────────────────────────── */}
      <SectionCard title="Preferences" icon="settings">
        <SettingRow icon="zap" iconColor="var(--accent)" label="Default Model" description="Pre-selected model for new analyses">
          <select className="input" style={{ width: 200 }} value={defaultModel} onChange={e => setDefaultModel(e.target.value)}>
            <option value="gpt-4o">GPT-4o</option>
            <option value="gpt-4o-mini">GPT-4o mini</option>
            <option value="claude-3-5-sonnet">Claude 3.5 Sonnet</option>
            <option value="claude-3-haiku">Claude 3 Haiku</option>
            <option value="gemini-1-5-pro">Gemini 1.5 Pro</option>
          </select>
        </SettingRow>
        <SettingRow icon="sparkles" label="Auto-optimize on paste" description="Automatically run optimization when you paste a prompt">
          <label className="toggle">
            <input type="checkbox" defaultChecked={false} />
            <span className="toggle-track" />
          </label>
        </SettingRow>
        <SettingRow icon="analytics" label="Show cost in real-time" description="Display running cost estimate while typing">
          <label className="toggle">
            <input type="checkbox" defaultChecked />
            <span className="toggle-track" />
          </label>
        </SettingRow>
      </SectionCard>

      {/* ── Notifications ──────────────────────────── */}
      <SectionCard title="Notifications" icon="bell">
        <SettingRow icon="bell" iconColor="var(--success)" label="Email notifications" description="Receive weekly usage reports via email">
          <label className="toggle">
            <input type="checkbox" checked={notifications.email} onChange={() => setNotifications(n => ({ ...n, email: !n.email }))} />
            <span className="toggle-track" />
          </label>
        </SettingRow>
        <SettingRow icon="bell" label="Browser notifications" description="Push notifications for optimization completions">
          <label className="toggle">
            <input type="checkbox" checked={notifications.browser} onChange={() => setNotifications(n => ({ ...n, browser: !n.browser }))} />
            <span className="toggle-track" />
          </label>
        </SettingRow>
        <SettingRow icon="analytics" label="Weekly digest" description="Summary of token usage and savings every Monday">
          <label className="toggle">
            <input type="checkbox" checked={notifications.weekly} onChange={() => setNotifications(n => ({ ...n, weekly: !n.weekly }))} />
            <span className="toggle-track" />
          </label>
        </SettingRow>
      </SectionCard>

      {/* ── Danger zone ────────────────────────────── */}
      <SectionCard title="Danger Zone" icon="warning">
        <SettingRow icon="trash" iconColor="var(--danger)" label="Clear all history" description="Permanently delete all prompt analyses and optimization history">
          <button className="btn btn-danger">
            <Icon name="trash" size={13} /> Clear History
          </button>
        </SettingRow>
        <SettingRow icon="logout" iconColor="var(--danger)" label="Delete account" description="Permanently delete your account and all associated data">
          <button className="btn btn-danger">
            <Icon name="logout" size={13} /> Delete Account
          </button>
        </SettingRow>
      </SectionCard>
    </div>
  );
}
