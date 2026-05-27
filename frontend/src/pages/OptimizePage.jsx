import React from 'react';
import OptimizationPanel from '../components/optimizer/OptimizationPanel.jsx';

export default function OptimizePage() {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 24 }}>
      <div className="page-header">
        <h1>Optimize Prompt</h1>
        <p>Run the five-phase pipeline — redundancy removal, filler stripping, deduplication, compression, restructuring</p>
      </div>
      <OptimizationPanel />
    </div>
  );
}
