import React, { useState } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import Sidebar from './components/layout/Sidebar.jsx';
import Header  from './components/layout/Header.jsx';
import DashboardPage  from './pages/DashboardPage.jsx';
import AnalyzePage    from './pages/AnalyzePage.jsx';
import OptimizePage   from './pages/OptimizePage.jsx';
import TemplatesPage  from './pages/TemplatesPage.jsx';
import HistoryPage    from './pages/HistoryPage.jsx';
import AnalyticsPage  from './pages/AnalyticsPage.jsx';
import SettingsPage   from './pages/SettingsPage.jsx';
import './App.css';

export default function App() {
  const [collapsed, setCollapsed] = useState(false);

  return (
    <BrowserRouter>
      <div className={`app-shell ${collapsed ? 'sidebar-off' : ''}`}>
        <Sidebar collapsed={collapsed} onToggle={() => setCollapsed(c => !c)} />
        <div className="app-body">
          <Header />
          <main className="app-main">
            <Routes>
              <Route path="/"           element={<Navigate to="/dashboard" replace />} />
              <Route path="/dashboard"  element={<DashboardPage />} />
              <Route path="/analyze"    element={<AnalyzePage />} />
              <Route path="/optimize"   element={<OptimizePage />} />
              <Route path="/templates"  element={<TemplatesPage />} />
              <Route path="/history"    element={<HistoryPage />} />
              <Route path="/analytics"  element={<AnalyticsPage />} />
              <Route path="/settings"   element={<SettingsPage />} />
            </Routes>
          </main>
        </div>
      </div>
    </BrowserRouter>
  );
}
