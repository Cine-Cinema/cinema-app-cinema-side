/**
 * Cinema manager profile & workspace settings: GET/PUT /api/cinema/profile.
 * Uses UpdateCinemaProfileRequest fields: name (<=100), address (<=200), email (<=100).
 * Warns the manager with an explicit confirmation dialog before changing their login email.
 */
import React, { useEffect, useState } from 'react';
import {
  Building2, MapPin, Mail, ShieldCheck, CalendarDays, Users,
  Sparkles, Info, Pencil, RefreshCw
} from 'lucide-react';
import { ConfirmModal } from '../components/UI';
import { profilePayload } from '../lib/api';

export default function Profile({
  profile,
  loading = false,
  onSaveProfile,
  onReload,
  notice,
}) {
  const [form, setForm] = useState({ name: '', address: '', email: '' });
  const [editing, setEditing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [confirmEmailChange, setConfirmEmailChange] = useState(false);

  useEffect(() => {
    if (profile) {
      setForm({
        name: profile.name || '',
        address: profile.address || '',
        email: profile.email || '',
      });
    }
  }, [profile]);

  async function executeSave() {
    setBusy(true);
    setError('');
    try {
      await onSaveProfile(form);
      setEditing(false);
      setConfirmEmailChange(false);
    } catch (err) {
      setError(err.message || 'Unable to update cinema profile.');
      setConfirmEmailChange(false);
      notice(err.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    let validated;
    try {
      validated = profilePayload(form);
    } catch (err) {
      setError(err.message);
      return;
    }

    if (profile?.email && validated.email.toLowerCase() !== String(profile.email).toLowerCase()) {
      setConfirmEmailChange(true);
      return;
    }

    await executeSave();
  }

  return (
    <>
      <div className="page-intro">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> WORKSPACE SETTINGS</div>
          <h1>Cinema profile</h1>
          <p>Manage your manager account details and cinema workspace summary.</p>
        </div>
        <span className="readonly-pill"><ShieldCheck size={16} /> Manager workspace</span>
      </div>

      <div className="settings-grid">
        <div className="panel settings-panel">
          <div className="profile-cover">
            <div className="profile-logo"><Building2 size={29} /></div>
          </div>

          <div className="profile-details">
            <div className="eyebrow">ONE CINEMA · ONE SCREEN</div>
            {loading ? (
              <p>Loading profile…</p>
            ) : profile ? (
              <>
                <h2>{profile.name}</h2>
                <div className="profile-line">
                  <MapPin size={17} />
                  <span>{profile.address || 'No address set'}</span>
                </div>
                <div className="profile-line">
                  <Mail size={17} />
                  <span>{profile.email}</span>
                </div>
              </>
            ) : (
              <div className="profile-missing">
                <p className="form-error" role="alert">Could not load cinema profile.</p>
                {onReload && (
                  <button type="button" className="outline-button" onClick={onReload}>
                    <RefreshCw size={15} /> Retry loading profile
                  </button>
                )}
              </div>
            )}

            <button
              type="button"
              className="outline-button profile-edit-trigger"
              disabled={loading || !profile}
              onClick={() => {
                setError('');
                setEditing((v) => !v);
              }}
            >
              <Pencil size={16} />
              {editing ? 'Cancel editing' : 'Edit profile'}
            </button>

            {editing && (
              <form className="modal-form embedded-form" onSubmit={handleSubmit}>
                {error && (
                  <div className="reservation-action-error" role="alert">{error}</div>
                )}
                <label>
                  Cinema / Workspace name <span>*</span>
                  <input
                    required
                    maxLength={100}
                    value={form.name}
                    onChange={(e) => setForm({ ...form, name: e.target.value })}
                  />
                </label>
                <label>
                  Address
                  <input
                    maxLength={200}
                    placeholder="Optional venue address"
                    value={form.address}
                    onChange={(e) => setForm({ ...form, address: e.target.value })}
                  />
                </label>
                <label>
                  Manager email <span>*</span>
                  <input
                    type="email"
                    required
                    maxLength={100}
                    value={form.email}
                    onChange={(e) => setForm({ ...form, email: e.target.value })}
                  />
                </label>
                <button type="submit" className="button button-primary" disabled={busy}>
                  {busy ? 'Saving…' : 'Save profile'}
                </button>
              </form>
            )}
          </div>

          <div className="settings-note">
            <Info size={19} />
            <div>
              <strong>Manager account &amp; shared hall</strong>
              <p>
                All registered cinema managers manage the same Screen 01 catalog and bookings.
                Changing this email updates the sign-in address for this account.
              </p>
            </div>
          </div>
        </div>

        <div className="panel settings-panel">
          <div className="panel-heading">
            <div>
              <div className="eyebrow">CINEMA SETUP</div>
              <h2>Workspace overview</h2>
              <p>Key operating policies for your single-hall cinema</p>
            </div>
          </div>
          <div className="connection-row">
            <span className="connection-icon blue"><Building2 size={20} /></span>
            <span><strong>Single auditorium</strong><small>Screen 01 manages all scheduled showtimes</small></span>
            <span className="status-tag">Active</span>
          </div>
          <div className="connection-row">
            <span className="connection-icon violet"><CalendarDays size={20} /></span>
            <span><strong>Overlap protection</strong><small>Conflicting screening windows are blocked</small></span>
            <span className="status-tag">Enabled</span>
          </div>
          <div className="connection-row">
            <span className="connection-icon mint"><Users size={20} /></span>
            <span><strong>Shared team access</strong><small>Managers operate on the same catalog &amp; bookings</small></span>
            <span className="status-tag">Shared</span>
          </div>
          <div className="connection-row">
            <span className="connection-icon peach"><Sparkles size={20} /></span>
            <span><strong>AI assistant</strong><small>Read-only cinema assistant available via sidebar &amp; quick button</small></span>
            <span className="status-tag">Active</span>
          </div>
        </div>
      </div>

      {confirmEmailChange && (
        <ConfirmModal
          title="Change manager account email?"
          subtitle={`From ${profile?.email} to ${form.email.trim()}`}
          message="This changes the email address used to sign in to this manager account. Are you sure you want to continue?"
          confirmLabel="Update email & profile"
          busy={busy}
          error={error}
          onConfirm={executeSave}
          onCancel={() => setConfirmEmailChange(false)}
        />
      )}
    </>
  );
}
