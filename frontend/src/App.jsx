import React, { useEffect, useMemo, useState } from 'react';
import AtsAnalyzer from './AtsAnalyzer';
import ResumeTailor from './ResumeTailor';
import JobDiscovery from './JobDiscovery';

const API = '/api/v1';
const blank = () => ({ fullName: '', email: '', phone: '', location: '', summary: '', skills: [], experience: [], education: [], projects: [], rawText: '' });

export default function App() {
  const [mode, setMode] = useState('register');
  const [token, setToken] = useState(localStorage.getItem('token') || '');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [message, setMessage] = useState('');
  const [title, setTitle] = useState('My Resume');
  const [content, setContent] = useState(blank());
  const [file, setFile] = useState(null);
  const [busy, setBusy] = useState(false);
  const [primaryResume, setPrimaryResume] = useState(null);
  const [resumeStatus, setResumeStatus] = useState(token ? 'loading' : 'unauthenticated');
  const [selectedJobDescription, setSelectedJobDescription] = useState('');

  const headers = () => ({ Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' });

  async function loadPrimary(authToken = token) {
    if (!authToken) { setResumeStatus('unauthenticated'); return; }
    setResumeStatus('loading');
    try {
      const response = await fetch(API + '/resumes/primary', { headers: { Authorization: 'Bearer ' + authToken } });
      if (response.status === 404) {
        setPrimaryResume(null);
        setResumeStatus('missing');
        return;
      }
      const data = await response.json();
      if (!response.ok) throw new Error(data.message || `Could not load primary resume (HTTP ${response.status})`);
      setPrimaryResume(data);
      setTitle(data.title || 'My Resume');
      setContent({ ...blank(), rawText: data.extractedText || '' });
      setResumeStatus('loaded');
    } catch (error) {
      setResumeStatus('error');
      setMessage(error.message || 'Could not load primary resume. Your saved resume has not been changed.');
    }
  }
  useEffect(() => { if (token) loadPrimary(token); }, [token]);
  const resumeText = useMemo(() => {
    const fields = [content.fullName, content.email, content.phone, content.location, content.summary,
      (content.skills || []).join(', '), ...(content.experience || []).flatMap(x => [x.role, x.company, x.startDate, x.endDate, x.description]),
      ...(content.education || []).flatMap(x => [x.degree, x.institution, x.year]),
      ...(content.projects || []).flatMap(x => [x.name, x.description])];
    return [content.rawText, ...fields].filter(Boolean).join('\n').slice(0, 30000);
  }, [content]);

  async function submit(e) {
    e.preventDefault();
    setMessage('Signing in...');
    try {
      const response = await fetch(`${API}/auth/${mode}`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(mode === 'register' ? { fullName: name, email, password } : { email, password }),
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.message || data.error || 'Authentication failed');
      localStorage.setItem('token', data.token);
      setResumeStatus('loading');
      setToken(data.token);
      setMessage('Welcome to CareerAI. Loading your primary resume…');
    } catch (error) { setMessage(error.message); }
  }

  async function upload() {
    if (!file) return;
    setBusy(true);
    setMessage('Uploading and parsing your resume...');
    try {
      const form = new FormData();
      form.append('file', file);
      const response = await fetch(`${API}/resumes/upload`, {
        method: 'POST', headers: { Authorization: `Bearer ${token}` }, body: form,
      });
      const responseText = await response.text();
      let data = {};
      try { data = responseText ? JSON.parse(responseText) : {}; }
      catch { data = { message: responseText.replace(/<[^>]*>/g, ' ').trim() }; }
      if (!response.ok) {
        throw new Error(data.message || data.detail || data.error || `Resume parsing failed (HTTP ${response.status})`);
      }
      const extractedText = typeof data.extractedText === 'string' ? data.extractedText.trim() : '';
      if (extractedText.length < 30) {
        throw new Error('CareerAI could not extract enough readable text. Please try another PDF or DOCX.');
      }
      setTitle(data.title || (data.fileName || file.name).replace(/\.(pdf|docx)$/i, ''));
      setContent({ ...blank(), rawText: extractedText });
      setPrimaryResume(data);
      setMessage(`Primary resume saved to your account (${data.characters || extractedText.length} extracted characters). A new upload replaces it.`);
      setFile(null);
    } catch (error) {
      setMessage(error.message || 'Resume upload failed. Please try again.');
    } finally {
      setBusy(false);
    }
  }

  async function exportPdf() {
    if (resumeText.trim().length < 10) { setMessage('Add resume details before exporting.'); return; }
    setBusy(true);
    try {
      const response = await fetch(`${API}/resumes/export`, {
        method: 'POST', headers: headers(), body: JSON.stringify({ content: { ...content, fullName: content.fullName || title } }),
      });
      if (!response.ok) {
        let detail = 'PDF export failed';
        try { const body = await response.json(); detail = body.message || detail; } catch {}
        throw new Error(detail);
      }
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url; anchor.download = 'careerai-resume.pdf'; anchor.click();
      URL.revokeObjectURL(url);
      await loadPrimary();
      setMessage('PDF exported. Temporary edits were cleared; your primary resume remains unchanged.');
    } catch (error) { setMessage(error.message); }
    finally { setBusy(false); }
  }

  function logout() {
    localStorage.removeItem('token');
    setToken('');
    setContent(blank());
    setPrimaryResume(null);
    setResumeStatus('unauthenticated');
    setTitle('My Resume');
    setMessage('Signed out. Your saved primary resume remains in your account.');
  }
  function setField(key, value) { setContent(current => ({ ...current, [key]: value })); }
  const updateList = (key, index, field, value) => setContent(c => ({ ...c, [key]: c[key].map((item, i) => i === index ? { ...item, [field]: value } : item) }));
  const addItem = (key, item) => setContent(c => ({ ...c, [key]: [...(c[key] || []), item] }));
  const removeItem = (key, index) => setContent(c => ({ ...c, [key]: c[key].filter((_, i) => i !== index) }));

  if (!token) return (
    <main>
      <header><div className="brand">✦ CareerAI</div><span>AI Resume & Job Intelligence</span></header>
      <section className="auth card">
        <div className="eyebrow">CAREER GROWTH, POWERED BY AI</div><h1>Build a resume that<br/><em>gets noticed.</em></h1>
        <p>Resume building and ATS insights in one privacy-first workspace.</p>
        <form onSubmit={submit}>
          {mode === 'register' && <input placeholder="Full name" value={name} onChange={e => setName(e.target.value)} required />}
          <input type="email" placeholder="Email address" value={email} onChange={e => setEmail(e.target.value)} required />
          <input type="password" minLength="8" placeholder="Password (8+ characters)" value={password} onChange={e => setPassword(e.target.value)} required />
          <button className="primary">{mode === 'register' ? 'Create free account' : 'Sign in'}</button>
        </form>
        <p className="switch">{mode === 'register' ? 'Already have an account?' : 'New to CareerAI?'} <a onClick={() => setMode(mode === 'register' ? 'login' : 'register')}>{mode === 'register' ? 'Sign in' : 'Create account'}</a></p>
        {message && <small>{message}</small>}
      </section><footer>CareerAI · Built for India</footer>
    </main>
  );

  return (
    <main>
      <header><div className="brand">✦ CareerAI</div><span>Resume Builder · Primary resume saved to your account</span><button className="ghost" onClick={logout}>Sign out</button></header>
      <section className="dashboard">
        <div className="welcome">
          <div><div className="eyebrow">YOUR CAREER WORKSPACE</div><h1>Resume Builder</h1><p>Your account keeps one primary resume. Tailored edits are temporary; exporting clears the working copy without changing your original.</p></div>
        </div>
        <div className="builder-grid">
          <aside className="card sidebar">
            {resumeStatus === 'loading' ? <>
              <h2>Loading your primary resume…</h2>
              <p className="muted">Checking your account. Your saved resume will not be replaced.</p>
            </> : resumeStatus === 'error' ? <>
              <h2>Could not load your primary resume</h2>
              <p className="muted">{message || 'Your saved resume may still be available. Please retry.'}</p>
              <button className="primary" disabled={busy} onClick={() => loadPrimary(token)}>Retry loading resume</button>
            </> : primaryResume ? <>
              <h2>Primary resume</h2>
              <div className="primary-resume-status">
                <strong>✓ Resume saved to your account</strong>
                <small>{primaryResume.fileName} · {(primaryResume.characters || primaryResume.extractedText?.length || 0).toLocaleString()} characters</small>
                <small>Your saved resume will be used automatically for every job description. No re-upload is needed.</small>
              </div>
              <details className="replace-resume">
                <summary>Replace primary resume</summary>
                <label className="upload-box">Choose a new PDF or DOCX<input type="file" accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document" onChange={e => setFile(e.target.files?.[0] || null)} /></label>
                {file && <><small>{file.name}</small><button className="primary" disabled={busy} onClick={upload}>Replace saved resume</button></>}
              </details>
              <button className="delete-text" disabled={busy} onClick={async () => { if (!window.confirm('Permanently delete your primary resume?')) return; const r = await fetch(API + '/resumes/primary', { method: 'DELETE', headers: { Authorization: 'Bearer ' + token } }); if (r.ok) { setPrimaryResume(null); setContent(blank()); setTitle('My Resume'); setMessage('Primary resume permanently deleted.'); } else setMessage('Could not delete primary resume.'); }}>Delete primary resume</button>
            </> : resumeStatus === 'missing' ? <>
              <h2>Set up your primary resume</h2>
              <p className="muted">Upload your resume once. CareerAI will save it to your account and reuse it automatically for future job descriptions.</p>
              <label className="upload-box">Upload PDF or DOCX<input type="file" accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document" onChange={e => setFile(e.target.files?.[0] || null)} /></label>
              {file && <><small>{file.name}</small><button className="primary" disabled={busy} onClick={upload}>Save primary resume</button></>}
            </> : <><h2>Resume status unavailable</h2><p className="muted">Sign in again to check your saved resume.</p></>}
          </aside>
          <section className="card editor">
            <div className="editor-head"><div><div className="eyebrow">RESUME EDITOR</div><h2>Edit resume</h2></div></div>
            <label>Resume title<input value={title} onChange={e => setTitle(e.target.value)} maxLength="160" /></label>
            <h3>Personal details</h3>
            <div className="form-grid">
              <label>Full name<input value={content.fullName || ''} onChange={e => setField('fullName', e.target.value)} /></label>
              <label>Email<input value={content.email || ''} onChange={e => setField('email', e.target.value)} /></label>
              <label>Phone<input value={content.phone || ''} onChange={e => setField('phone', e.target.value)} /></label>
              <label>Location<input value={content.location || ''} onChange={e => setField('location', e.target.value)} /></label>
            </div>
            <h3>Professional summary</h3><textarea rows="4" value={content.summary || ''} onChange={e => setField('summary', e.target.value)} placeholder="Write a concise professional summary..." />
            <h3>Skills</h3><input value={(content.skills || []).join(', ')} onChange={e => setField('skills', e.target.value.split(',').map(x => x.trim()).filter(Boolean))} placeholder="Java, Spring Boot, Microservices, PostgreSQL" />
            {['experience', 'education', 'projects'].map(key => (
              <section className="repeat-section" key={key}>
                <div className="section-title"><h3>{key[0].toUpperCase() + key.slice(1)}</h3><button className="ghost" onClick={() => addItem(key, key === 'experience' ? { role: '', company: '', startDate: '', endDate: '', description: '' } : key === 'education' ? { degree: '', institution: '', year: '' } : { name: '', description: '' })}>+ Add</button></div>
                {(content[key] || []).map((item, index) => (
                  <div className="repeat-card" key={index}>
                    {(key === 'experience' ? ['role', 'company', 'startDate', 'endDate', 'description'] : key === 'education' ? ['degree', 'institution', 'year'] : ['name', 'description']).map(field => (
                      <label key={field}>{field.replace(/([A-Z])/g, ' $1')}<input value={item[field] || ''} onChange={e => updateList(key, index, field, e.target.value)} /></label>
                    ))}
                    <button className="delete-text" onClick={() => removeItem(key, index)}>Remove</button>
                  </div>
                ))}
              </section>
            ))}
            {content.rawText && <details><summary>Original extracted text · {content.rawText.length.toLocaleString()} characters</summary><pre>{content.rawText}</pre></details>}
            
          </section>
        </div>
        <JobDiscovery onTailor={setSelectedJobDescription} />
        <ResumeTailor initialJobDescription={selectedJobDescription} />
        <AtsAnalyzer resumeText={resumeText} />
        {message && <p className="notice">{message}</p>}
      </section>
      <footer>CareerAI · One primary resume per account · Tailored working copies are temporary</footer>
    </main>
  );
}
