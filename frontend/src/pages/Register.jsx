/**
 * Cinema Manager registration screen.
 *
 * Calls POST /api/auth/register using RegisterRequest fields:
 *   - name (required, max 100)
 *   - address (optional, max 200)
 *   - email (required, valid email, max 100)
 *   - password (required, 8..100 chars)
 *
 * confirmPassword is validated strictly in React and is NEVER sent to Spring Boot.
 * Because registration returns CinemaResponse without a JWT, a successful submission
 * redirects the manager to /login with their email prefilled.
 */
import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import {
  ArrowLeft, ArrowRight, Building2, Clapperboard, Eye, EyeOff,
  LockKeyhole, Mail, MapPin, ShieldCheck, Sparkles, AlertCircle
} from 'lucide-react';
import { register, registerPayload } from '../lib/api';

const initialForm = {
  name: '',
  address: '',
  email: '',
  password: '',
  confirmPassword: '',
};

/**
 * Validates and submits manager registration while managing working/error state
 * cleanly so double submissions are ignored.
 */
export async function executeRegistration({
  form,
  registerFn = register,
  setErrorMessage,
  setWorking,
  notice,
  navigate,
}) {
  setErrorMessage('');
  try {
    registerPayload(form);
  } catch (validationError) {
    setErrorMessage(validationError.message);
    return false;
  }

  setWorking(true);
  try {
    const created = await registerFn(form);
    const createdEmail = created?.email || form.email.trim().toLowerCase();
    notice?.(`Account created for ${createdEmail}. Sign in to continue.`, 'success');
    navigate('/login', {
      replace: true,
      state: { registeredEmail: createdEmail },
    });
    return true;
  } catch (error) {
    const msg = error.message || 'Registration failed. Please check your details and try again.';
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

export default function Register({ notice, isSubmitting = false }) {
  const [form, setForm] = useState(initialForm);
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [working, setWorking] = useState(Boolean(isSubmitting));
  const [errorMessage, setErrorMessage] = useState('');
  const navigate = useNavigate();

  function updateField(field, value) {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (errorMessage) setErrorMessage('');
  }

  async function submit(event) {
    event.preventDefault();
    if (working) return;
    await executeRegistration({
      form,
      setErrorMessage,
      setWorking,
      notice,
      navigate,
    });
  }

  return (
    <div className="login-page">
      <div className="login-art">
        <div className="login-brand">
          <div className="brand-mark"><Clapperboard size={22} /></div>
          <strong>Cine Cinema</strong>
        </div>
        <div className="login-art-center">
          <div className="login-orb" />
          <span className="login-kicker"><Sparkles size={16} /> CINEMA MANAGEMENT STUDIO</span>
          <h1>One cinema,<br /><em>one shared team.</em></h1>
          <p>
            Create a manager account to access the shared single-hall catalog,
            screening calendar, seat overview, and reservation desk.
          </p>
          <div className="login-stat">
            <span className="stat-shine">✦</span>
            <span>
              <strong>Shared Single-Hall Workspace</strong>
              <small>New manager accounts manage the same cinema hall and catalog.</small>
            </span>
          </div>
        </div>
        <span className="login-art-footer">CINE CINEMA © {new Date().getFullYear()}</span>
      </div>

      <div className="login-form-side register-form-side">
        <Link to="/login" className="back-preview">
          <ArrowLeft size={17} /> Sign in instead
        </Link>

        <div className="login-form-wrap">
          <div className="login-icon"><Building2 size={23} /></div>
          <span className="eyebrow">MANAGER ONBOARDING</span>
          <h2>Create your<br />manager account</h2>
          <p>Register with your cinema details to manage Screen 01 screenings and bookings.</p>

          {errorMessage && (
            <div className="reservation-action-error login-error-box" role="alert">
              <AlertCircle size={17} />
              <span>{errorMessage}</span>
            </div>
          )}

          <form onSubmit={submit} noValidate>
            <label>
              Cinema / Workspace name <span className="req-mark">*</span>
              <div className="login-field">
                <Building2 size={18} aria-hidden="true" />
                <input
                  type="text"
                  name="name"
                  autoComplete="organization"
                  placeholder="e.g. Cine Cinema"
                  maxLength={100}
                  value={form.name}
                  onChange={(e) => updateField('name', e.target.value)}
                  required
                />
              </div>
            </label>

            <label>
              Cinema address <span className="opt-mark">(optional)</span>
              <div className="login-field">
                <MapPin size={18} aria-hidden="true" />
                <input
                  type="text"
                  name="address"
                  autoComplete="street-address"
                  placeholder="e.g. 42 Galle Road, Colombo 03"
                  maxLength={200}
                  value={form.address}
                  onChange={(e) => updateField('address', e.target.value)}
                />
              </div>
            </label>

            <label>
              Manager email <span className="req-mark">*</span>
              <div className="login-field">
                <Mail size={18} aria-hidden="true" />
                <input
                  type="email"
                  name="email"
                  autoComplete="email"
                  placeholder="manager@cinecinema.lk"
                  maxLength={100}
                  value={form.email}
                  onChange={(e) => updateField('email', e.target.value)}
                  required
                />
              </div>
            </label>

            <label>
              Password <span className="req-mark">*</span>
              <div className="login-field">
                <LockKeyhole size={18} aria-hidden="true" />
                <input
                  type={showPassword ? 'text' : 'password'}
                  name="password"
                  autoComplete="new-password"
                  placeholder="Minimum 8 characters"
                  minLength={8}
                  maxLength={100}
                  value={form.password}
                  onChange={(e) => updateField('password', e.target.value)}
                  required
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
              <small className="field-hint">Use 8 to 100 characters.</small>
            </label>

            <label>
              Confirm password <span className="req-mark">*</span>
              <div className="login-field">
                <ShieldCheck size={18} aria-hidden="true" />
                <input
                  type={showConfirm ? 'text' : 'password'}
                  name="confirmPassword"
                  autoComplete="new-password"
                  placeholder="Re-enter your password"
                  minLength={8}
                  maxLength={100}
                  value={form.confirmPassword}
                  onChange={(e) => updateField('confirmPassword', e.target.value)}
                  required
                />
                <button
                  type="button"
                  onClick={() => setShowConfirm((prev) => !prev)}
                  aria-label={showConfirm ? 'Hide confirm password' : 'Show confirm password'}
                >
                  {showConfirm ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </label>

            <button
              className="button button-primary login-submit"
              disabled={working}
              type="submit"
            >
              {working ? 'Creating account…' : 'Create manager account'}
              <ArrowRight size={18} />
            </button>
          </form>

          <p className="auth-switch-copy">
            Already have a manager account?{' '}
            <Link to="/login" className="auth-inline-link">Sign in here</Link>
          </p>

          <div className="login-footnote">
            <ShieldCheck size={18} />
            <span>
              Creating an account grants manager access to the shared cinema hall and catalog.
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
