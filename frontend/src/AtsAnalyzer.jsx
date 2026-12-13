import React, { useState } from 'react';
import './ats.css';

const API = '/api/v1';

export default function AtsAnalyzer({ resumeText }) {
  const [jobTitle, setJobTitle] = useState('');
  const [companyName, setCompanyName] = useState('');
  const [jobDescription, setJobDescription] = useState('');
  const [active, setActive] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function runAnalysis(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    if ((resumeText || '').trim().length < 30) {
      setError('Add resume details or upload a PDF/DOCX before analysis.');
      return;
    }
    setBusy(true);
    try {
      const response = await fetch(`${API}/ats/analyze`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${localStorage.getItem('token') || ''}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({ resumeText, jobTitle, companyName, jobDescription }),
      });
      if (!response.ok) {
        let message = `Request failed (${response.status})`;
        try {
          const body = await response.json();
          message = body.message || body.detail || body.error || message;
        } catch {}
        throw new Error(message);
      }
      const responseBody = await response.json();
      setActive(responseBody.result);
      setNotice('Analysis completed. This result is temporary and is not saved.');
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  const result = active || {};
  const score = Number(result.overallScore || 0);
  const scoreColor = score >= 75 ? 'good' : score >= 50 ? 'mid' : 'low';

  return (
    <section className="ats-shell">
      <div className="ats-heading">
        <div>
          <div className="ats-eyebrow">PHASE 3 · JOB MATCH INTELLIGENCE</div>
          <h2>ATS Resume Analyzer</h2>
          <p>Compare your current resume with a job description and identify evidence-based gaps.</p>
        </div>
        <span className="ats-tag">Explainable scoring</span>
      </div>
      <div className="ats-layout">
        <form className="ats-card ats-form" onSubmit={runAnalysis}>
          <h3>Analyze a job</h3>
          <label>Job title
            <input value={jobTitle} onChange={e => setJobTitle(e.target.value)} maxLength="200" placeholder="Java Backend Developer" required />
          </label>
          <label>Company (optional)
            <input value={companyName} onChange={e => setCompanyName(e.target.value)} maxLength="200" placeholder="Company name" />
          </label>
          <label>Job description
            <textarea value={jobDescription} onChange={e => setJobDescription(e.target.value)} minLength="80" maxLength="20000" rows="10" placeholder="Paste the complete job description here..." required />
          </label>
          <button className="ats-primary" disabled={busy || (resumeText || '').trim().length < 30}>
            {busy ? 'Analyzing resume…' : 'Analyze resume'}
          </button>
          <small>Resume text is sent for processing only and is not stored as ATS history.</small>
          {error && <div className="ats-alert error">{error}</div>}
          {notice && <div className="ats-alert">{notice}</div>}
        </form>
        <div className="ats-card ats-history">
          <h3>Privacy-first processing</h3>
          <p className="ats-muted">Your edited resume stays in this browser session. CareerAI does not keep a saved-resume list or ATS analysis history.</p>
          <p className="ats-muted">Sign out or close the session to clear the current editor state.</p>
        </div>
      </div>
      {active && (
        <div className="ats-results">
          <div className="ats-card ats-score-card">
            <div className={`ats-score ${scoreColor}`}><strong>{score.toFixed(0)}%</strong><span>Match score</span></div>
            <div className="ats-score-copy">
              <h3>{score >= 75 ? 'Strong alignment' : score >= 50 ? 'Partial alignment' : 'More alignment needed'}</h3>
              <p>{result.methodology}</p>
              <small>{result.disclaimer}</small>
              <div className="ats-breakdown">
                <span>Skill coverage <b>{Number(result.scoreBreakdown?.skillCoverage || 0).toFixed(0)}%</b></span>
                <span>Keyword coverage <b>{Number(result.scoreBreakdown?.keywordCoverage || 0).toFixed(0)}%</b></span>
              </div>
            </div>
          </div>
          <div className="ats-columns">
            {[
              ['Matched skills', result.matchedSkills, 'matched'],
              ['Missing skills', result.missingSkills, 'missing'],
              ['Matched keywords', result.matchedKeywords, 'matched'],
              ['Missing keywords', result.missingKeywords, 'missing'],
            ].map(([heading, values, kind]) => (
              <div className="ats-card" key={heading}>
                <h3>{heading} <span className="ats-count">{values?.length || 0}</span></h3>
                <div className="ats-chips">{(values || []).slice(0, 30).map(x => <span className={`ats-chip ${kind}`} key={x}>{x}</span>)}</div>
                {!values?.length && <p className="ats-muted">No items detected.</p>}
              </div>
            ))}
          </div>
          <div className="ats-card">
            <h3>Recommendations</h3>
            <p className="ats-muted">Suggestions are generated for this session only. Review each one before editing your resume.</p>
            {(result.recommendations || []).map((r, i) => (
              <article className="ats-recommendation" key={i}>
                <div className="ats-rec-main">
                  <span className="ats-category">{String(r.category || 'GENERAL').replaceAll('_', ' ')}</span>
                  <p>{r.recommendation}</p>
                  {r.sourceEvidence && <small>Evidence: {r.sourceEvidence}</small>}
                </div>
              </article>
            ))}
            {!(result.recommendations || []).length && <p className="ats-muted">No recommendations generated.</p>}
          </div>
        </div>
      )}
    </section>
  );
}
