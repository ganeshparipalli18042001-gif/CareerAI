import React, { useEffect, useMemo, useState } from 'react';
import './tailoring.css';

const API = (import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\\/$/, '');

export default function ResumeTailoring({ token, resumes = [], onApplied }) {
  const [resumeId, setResumeId] = useState('');
  const [jobTitle, setJobTitle] = useState('');
  const [jobDescription, setJobDescription] = useState('');
  const [session, setSession] = useState(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');

  useEffect(() => {
    if (!resumeId && resumes.length) setResumeId(resumes[0].id);
  }, [resumes, resumeId]);

  const selectedResume = useMemo(
    () => resumes.find(resume => resume.id === resumeId),
    [resumes, resumeId]
  );

  async function request(path, options = {}) {
    const response = await fetch(`${API}${path}`, {
      ...options,
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
        ...(options.headers || {})
      }
    });
    if (!response.ok) {
      let detail = `Request failed (${response.status})`;
      try {
        const body = await response.json();
        detail = body.message || body.detail || body.error || detail;
      } catch { /* keep the HTTP fallback */ }
      throw new Error(detail);
    }
    return response.status === 204 ? null : response.json();
  }

  async function generateSuggestions(event) {
    event.preventDefault();
    setBusy(true);
    setMessage('');
    setSession(null);
    try {
      const result = await request('/tailoring/sessions', {
        method: 'POST',
        body: JSON.stringify({ resumeId, jobTitle, jobDescription })
      });
      setSession(result);
      setMessage(result.suggestions?.length
        ? 'Review each suggestion. Nothing has changed in your original resume.'
        : 'No safe changes were suggested. Your original resume remains unchanged.');
    } catch (error) {
      setMessage(error.message);
    } finally {
      setBusy(false);
    }
  }

  async function updateSuggestion(suggestionId, status) {
    setBusy(true);
    try {
      await request(`/tailoring/sessions/${session.id}/suggestions/${suggestionId}`, {
        method: 'PATCH',
        body: JSON.stringify({ status })
      });
      const refreshed = await request(`/tailoring/sessions/${session.id}`);
      setSession(refreshed);
    } catch (error) {
      setMessage(error.message);
    } finally {
      setBusy(false);
    }
  }

  async function applyAccepted() {
    setBusy(true);
    try {
      const result = await request(`/tailoring/sessions/${session.id}/apply`, {
        method: 'POST'
      });
      setSession(current => current ? { ...current, status: 'APPLIED' } : current);
      setMessage('Tailored resume version created. Your original resume is preserved.');
      if (onApplied) await onApplied(result.resume);
    } catch (error) {
      setMessage(error.message);
    } finally {
      setBusy(false);
    }
  }

  const acceptedCount = session?.suggestions?.filter(item => item.status === 'ACCEPTED').length || 0;

  return (
    <section className="tailoring card">
      <div className="tailoring-heading">
        <div>
          <div className="eyebrow">PHASE 4 · GROK-POWERED</div>
          <h2>AI Resume Tailoring</h2>
          <p>Compare your resume with a job description and review evidence-based improvements.</p>
        </div>
        <span className="tailoring-pill">Human review required</span>
      </div>

      <form className="tailoring-form" onSubmit={generateSuggestions}>
        <label>
          Select resume
          <select value={resumeId} onChange={event => setResumeId(event.target.value)} required>
            <option value="">Choose a saved resume</option>
            {resumes.map(resume => (
              <option value={resume.id} key={resume.id}>{resume.title}</option>
            ))}
          </select>
        </label>
        <label>
          Target job title
          <input value={jobTitle} onChange={event => setJobTitle(event.target.value)}
            placeholder="Java Backend Developer" maxLength={200} required />
        </label>
        <label className="tailoring-full">
          Job description
          <textarea value={jobDescription} onChange={event => setJobDescription(event.target.value)}
            rows={7} minLength={80} maxLength={20000}
            placeholder="Paste the complete job description here..." required />
        </label>
        <button className="primary" disabled={busy || !selectedResume || jobDescription.trim().length < 80}>
          {busy ? 'Generating...' : 'Generate tailoring suggestions'}
        </button>
      </form>

      {message && <p className="tailoring-message" role="status">{message}</p>}

      {session && (
        <div className="tailoring-results">
          <div className="tailoring-results-head">
            <div>
              <h3>{session.jobTitle}</h3>
              <small>Model: {session.model} · Provider: {session.provider}</small>
            </div>
            <span>{acceptedCount} accepted</span>
          </div>

          {session.suggestions.map((suggestion, index) => (
            <article className="suggestion-card" key={suggestion.id}>
              <div className="suggestion-meta">
                <strong>{suggestion.section}</strong>
                <span className={`suggestion-status status-${suggestion.status.toLowerCase()}`}>
                  {suggestion.status}
                </span>
              </div>
              <small className="suggestion-target">{suggestion.targetPath}</small>
              <div className="suggestion-columns">
                <div>
                  <label>Current content</label>
                  <p>{suggestion.originalText || 'No existing text'}</p>
                </div>
                <div>
                  <label>Suggested content</label>
                  <p>{suggestion.suggestedText}</p>
                </div>
              </div>
              <p className="suggestion-rationale"><b>Why:</b> {suggestion.rationale}</p>
              {suggestion.evidence && <p className="suggestion-rationale"><b>Job evidence:</b> {suggestion.evidence}</p>}
              {session.status !== 'APPLIED' && suggestion.status !== 'ACCEPTED' && (
                <button className="suggestion-accept" disabled={busy}
                  onClick={() => updateSuggestion(suggestion.id, 'ACCEPTED')}>Accept</button>
              )}
              {session.status !== 'APPLIED' && suggestion.status !== 'REJECTED' && (
                <button className="suggestion-reject" disabled={busy}
                  onClick={() => updateSuggestion(suggestion.id, 'REJECTED')}>Reject</button>
              )}
              {session.status !== 'APPLIED' && suggestion.status === 'ACCEPTED' && (
                <button className="suggestion-reset" disabled={busy}
                  onClick={() => updateSuggestion(suggestion.id, 'PENDING')}>Undo acceptance</button>
              )}
            </article>
          ))}

          {session.status !== 'APPLIED' && (
            <button className="primary tailoring-apply" disabled={busy || acceptedCount === 0}
              onClick={applyAccepted}>
              Create tailored resume from {acceptedCount} accepted suggestion{acceptedCount === 1 ? '' : 's'}
            </button>
          )}
          {session.status === 'APPLIED' && <p className="tailoring-message">This session has already created a tailored resume version.</p>}
        </div>
      )}
    </section>
  );
}
