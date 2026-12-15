import React, { useState } from 'react';
import './job-discovery.css';

const API = '/api/v1';
const TRACKS = [
  { value: 'ALL', label: 'All matching roles' },
  { value: 'BACKEND', label: 'Backend' },
  { value: 'FRONTEND', label: 'Frontend' },
  { value: 'FULL_STACK', label: 'Full Stack' },
];

export default function JobDiscovery({ onTailor }) {
  const [track, setTrack] = useState('ALL');
  const [location, setLocation] = useState('India');
  const [jobs, setJobs] = useState([]);
  const [profile, setProfile] = useState(null);
  const [message, setMessage] = useState('');
  const [providerConfigured, setProviderConfigured] = useState(true);
  const [busy, setBusy] = useState(false);
  const [searched, setSearched] = useState(false);
  const [error, setError] = useState('');

  async function discover(e) {
    e?.preventDefault();
    setBusy(true); setError(''); setMessage('');
    try {
      const params = new URLSearchParams({ track, location: location.trim() || 'India' });
      const response = await fetch(API + '/jobs/recommendations?' + params, {
        headers: { Authorization: 'Bearer ' + (localStorage.getItem('token') || '') }
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.message || data.detail || 'Job discovery failed.');
      setProfile(data.profile || null);
      setJobs(data.jobs || []);
      setProviderConfigured(data.providerConfigured !== false);
      setMessage(data.message || '');
      setSearched(true);
    } catch (err) {
      setError(err.message || 'Could not discover jobs. Please try again.');
    } finally { setBusy(false); }
  }

  function prepareTailoring(job) {
    const description = [job.title, 'Company: ' + job.company, 'Location: ' + job.location, job.description].join('\n\n');
    onTailor?.(description);
    document.getElementById('resume-tailor')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  return <section className="job-discovery">
    <div className="job-discovery-heading">
      <div><div className="job-eyebrow">PHASE 5 · RESUME-DRIVEN JOB DISCOVERY</div>
        <h2>Jobs matched to your skills</h2>
        <p>CareerAI reads your saved resume and checks job descriptions—not just job titles—to find relevant opportunities.</p></div>
      <span className="job-source-pill">India job search</span>
    </div>
    <form className="job-search-controls" onSubmit={discover}>
      <label>Development area
        <select value={track} onChange={e => setTrack(e.target.value)}>
          {TRACKS.map(item => <option key={item.value} value={item.value}>{item.label}</option>)}
        </select>
      </label>
      <label>Location
        <input value={location} onChange={e => setLocation(e.target.value)} placeholder="India, Hyderabad, Bengaluru…" />
      </label>
      <button className="job-search-button" disabled={busy}>{busy ? 'Finding matches…' : 'Discover relevant jobs'}</button>
    </form>
    {profile && <div className="job-profile">
      <div><strong>Resume profile detected</strong><small>Experience: {profile.experienceLabel || 'Not clearly stated'}</small></div>
      <div className="job-chips">{(profile.skills || []).map(skill => <span key={skill}>{skill}</span>)}</div>
      <small>Detected areas: {(profile.tracks || []).map(x => x.replace('_', ' ')).join(' · ') || 'Based on extracted skills'}</small>
    </div>}
    {error && <div className="job-error">{error}</div>}
    {searched && !providerConfigured && <div className="job-provider-note">{message}</div>}
    {searched && providerConfigured && message && <p className="job-result-message">{message}</p>}
    {jobs.length > 0 && <div className="job-results">
      <div className="job-results-heading"><h3>Relevant opportunities</h3><span>{jobs.length} matches</span></div>
      {jobs.map(job => <article className="job-card" key={job.id}>
        <div className="job-card-top">
          <div><h3>{job.title}</h3><p>{job.company} · {job.location}</p></div>
          <div className="job-match"><strong>{job.matchScore}%</strong><small>resume match</small></div>
        </div>
        <div className="job-card-meta">
          {job.postedAt && <span>{job.postedAt}</span>}
          {(job.salaryMin || job.salaryMax) && <span>₹{Math.round(job.salaryMin || job.salaryMax).toLocaleString('en-IN')} {job.salaryMax ? '– ₹' + Math.round(job.salaryMax).toLocaleString('en-IN') : '+'}</span>}
          {job.matchedTrack && <span>{job.matchedTrack.replace('_', ' ')}</span>}
        </div>
        {job.matchedSkills?.length > 0 && <div className="job-chips">{job.matchedSkills.map(skill => <span key={skill}>{skill}</span>)}</div>}
        <details className="job-description"><summary>View job description</summary><p>{job.description}</p></details>
        <div className="job-card-actions">
          <button type="button" className="job-tailor-button" onClick={() => prepareTailoring(job)}>Tailor my resume</button>
          {job.applyUrl && <a href={job.applyUrl} target="_blank" rel="noreferrer">View original listing ↗</a>}
        </div>
        <small className="job-source">Source: {job.source}</small>
      </article>)}
    </div>}
    {searched && providerConfigured && jobs.length === 0 && <div className="job-empty">No matching listings found for this search. Try All matching roles or a broader location.</div>}
  </section>;
}
