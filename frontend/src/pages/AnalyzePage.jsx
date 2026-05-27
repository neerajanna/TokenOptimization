import React from 'react';
import PromptAnalyzer       from '../components/analyzer/PromptAnalyzer.jsx';
import CostComparisonCards  from '../components/cost/CostComparisonCards.jsx';

export default function AnalyzePage() {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 24 }}>
      <div className="page-header">
        <h1>Analyze Prompt</h1>
        <p>Estimate token count and cost across all major models before sending your prompt</p>
      </div>
      <PromptAnalyzer />
      <CostComparisonCards />
    </div>
  );
}
