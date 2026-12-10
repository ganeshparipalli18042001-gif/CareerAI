import React, { useEffect, useState } from 'react';
import './ats.css';

const API = (import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\\/$/, '');

export default function AtsAnalyzer() {
  const [resumes, setResumes] = useState([]);
  const [resumeId, setResumeId] = useState('');
  const [jobTitle, setJobTitle] = useState('');
  const [companyName, setCompanyName] = useState('');
  const [jobDescription, setJobDescription] = useState('');
  const [analyses, setAnalyses] = useState([]);
  const [active, setActive] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const token = () => localStorage.getItem('token') || '';
  async function api(path, options = {}) {
    const response = await fetch(`${API}${path}`, {
      ...options,
      headers: {
        Authorization: `Bearer ${token()}`,
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        ...(options.headers || {}),
      },
    });
    if (!response.ok) {
      let message = `Request failed (${response.status})`;
      try {
        const body = await response.json();
        message = body.message || body.detail || body.error || message;
      } catch {}
      throw new Error(message);
    }
    return response.status === 204 ? null : response.json();
  }

  async function refresh() {
    const [resumeRows, analysisRows] = await Promise.all([
      api('/resumes'),
      api('/ats/analyses'),
    ]);
    setResumes(resumeRows);
    setAnalyses(analysisRows);
    setResumeId(current => current || resumeRows[0]?.id || '');
  }

  useEffect(() => {
    refresh().catch(e => setError(e.message));
  }, []);

  async function runAnalysis(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    if (!resumeId) return setError('Create or upload and save a resume first.');
    setBusy(true);
    try {
      const result = await api('/ats/analyze', {
        method: 'POST',
        body: JSON.stringify({ resumeId, jobTitle, companyName, jobDescription }),
      });
      setActive(result);
      await refresh();
      setNotice('Analysis completed and saved.');
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  async function openAnalysis(id) {
    setError('');
    try {
      setActive(await api(`/ats/analyses/${id}`));
    } catch (e) {
      setError(e.message);
    }
  }

  async function setRecommendationStatus(recommendationId, status) {
    if (!active) return;
    setError('');
    try {
      await api(`/ats/analyses/${active.id}/recommendations/${recommendationId}`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      });
      setActive(await api(`/ats/analyses/${active.id}`));
      setNotice(`Recommendation marked ${status.toLowerCase()}.`);
    } catch (e) {
      setError(e.message);
    }
  }

  const result = active?.result || {};
  const score = Number(active?.overallScore ?? result.overallScore ?? 0);
  const scoreColor = score >= 75 ? 'good' : score >= 50 ? 'mid' : 'low';

  return (
    <section className="ats-shell">
      <div className="ats-heading">
        <div>
          <div className="ats-eyebrow">PHASE 3 · JOB MATCH INTELLIGENCE</div>
          <h2>ATS Resume Analyzer</h2>
          <p>Compare a saved resume with a job description and identify evidence-based gaps.</p>
        </div>
        <span className="ats-tag">Explainable scoring</span>
      </div>

      <div className="ats-layout">
        <form className="ats-card ats-form" onSubmit={runAnalysis}>
          <h3>Analyze a job</h3>
          <label>
            Select saved resume
            <select value={resumeId} onChange={e => setResumeId(e.target.value)} required>
              <option value="">Choose a resume</option>
              {resumes.map(r => <option key={r.id} value={r.id}>{r.title}</option>)}
            </select>
          </label>
          <label>
            Job title
            <input value={jobTitle} onChange={e => setJobTitle(e.target.value)} maxLength="200" placeholder="Java Backend Developer" required />
          </label>
          <label>
            Company (optional)
            <input value={companyName} onChange={e => setCompanyName(e.target.value)} maxLength="200" placeholder="Company name" />
          </label>
          <label>
            Job description
            <textarea value={jobDescription} onChange={e => setJobDescription(e.target.value)} minLength="80" maxLength="20000" rows="10" placeholder="Paste the complete job description here..." required />
          </label>
          <button className="ats-primary" disabled={busy || !resumeId}>
            {busy ? 'Analyzing resume…' : 'Analyze resume'}
          </button>
          <small>Minimum 80 characters. Your resume and job description are processed by your local AI service.</small>
          {error && <div className="ats-alert error">{error}</div>}
          {notice && <div className="ats-alert">{notice}</div>}
        </form>

        <div className="ats-card ats-history">
          <h3>Analysis history</h3>
          {analyses.length === 0 && <p className="ats-muted">Your saved analyses will appear here.</p>}
          {analyses.map(a => (
            <button className={`ats-history-row ${active?.id === a.id ? 'selected' : ''}`} key={a.id} onClick={() => openAnalysis(a.id)}>
              <span><b>{a.jobTitle}</b><small>{a.companyName || 'Company not specified'} · {new Date(a.createdAt).toLocaleDateString()}</small></span>
              <strong>{Number(a.overallScore).toFixed(0)}%</strong>
            </button>
          ))}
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
            <div className="ats-card">
              <h3>Matched skills <span className="ats-count">{result.matchedSkills?.length || 0}</span></h3>
              <div className="ats-chips">{(result.matchedSkills || []).map(x => <span className="ats-chip matched" key={x}>{x}</span>)}</div>
              {!result.matchedSkills?.length && <p className="ats-muted">No recognized skill matches detected.</p>}
            </div>
            <div className="ats-card">
              <h3>Missing skills <span className="ats-count">{result.missingSkills?.length || 0}</span></h3>
              <div className="ats-chips">{(result.missingSkills || []).map(x => <span className="ats-chip missing" key={x}>{x}</span>)}</div>
              {!result.missingSkills?.length && <p className="ats-muted">No missing recognized skills detected.</p>}
            </div>
            <div className="ats-card">
              <h3>Matched keywords <span className="ats-count">{result.matchedKeywords?.length || 0}</span></h3>
              <div className="ats-chips">{(result.matchedKeywords || []).slice(0, 30).map(x => <span className="ats-chip matched" key={x}>{x}</span>)}</div>
            </div>
            <div className="ats-card">
              <h3>Missing keywords <span className="ats-count">{result.missingKeywords?.length || 0}</span></h3>
              <div className="ats-chips">{(result.missingKeywords || []).slice(0, 30).map(x => <span className="ats-chip missing" key={x}>{x}</span>)}</div>
            </div>
          </div>

          <div className="ats-card">
            <h3>Recommendations</h3>
            <p className="ats-muted">Review each suggestion. Accepting a suggestion records your decision; it does not automatically change your resume.</p>
            {(active.recommendations || []).map(r => (
              <article className="ats-recommendation" key={r.id}>
                <div className="ats-rec-main">
                  <span className="ats-category">{r.category.replaceAll('_', ' ')}</span>
                  <p>{r.recommendation}</p>
                  {r.sourceEvidence && <small>Evidence: {r.sourceEvidence}</small>}
                </div>
                <div className="ats-rec-actions">
                  <span className={`ats-status ${r.status.toLowerCase()}`}>{r.status}</span>
                  <button type="button" onClick={() => setRecommendationStatus(r.id, 'ACCEPTED')} disabled={r.status === 'ACCEPTED'}>Accept</button>
                  <button type="button" className="reject" onClick={() => setRecommendationStatus(r.id, 'REJECTED')} disabled={r.status === 'REJECTED'}>Reject</button>
                </div>
              </article>
            ))}
            {(active.recommendations || []).length === 0 && <p className="ats-muted">No recommendations generated.</p>}
          </div>
        </div>
      )}
    </section>
  );
}
