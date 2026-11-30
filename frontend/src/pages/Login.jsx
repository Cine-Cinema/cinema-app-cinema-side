/**
 * Cinema Manager login screen.
 * Calls POST /api/auth/login and stores the signed JWT in sessionStorage via onLogin().
 * Redirects back to the originally requested workspace route (or '/') on success.
 */
import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import {
  ArrowRight, Clapperboard, Eye, EyeOff, LockKeyhole,
  Mail, Sparkles, ShieldCheck, AlertCircle, CheckCircle2
} from 'lucide-react';
import { login } from '../lib/api';

/**
 * Executes manager login and transitions loading/error state safely.
 */
export async function executeLogin({
  email,
  password,
  loginFn = login,
  onLogin,
  notice,
  navigate,
  redirectTarget = '/',
  setErrorMessage,
  setWorking,
}) {
  setWorking(true);
  setErrorMessage('');
  try {
    const { token } = await loginFn(email, password);
    onLogin(token);
    notice?.('Signed in successfully.', 'success');
    navigate(redirectTarget, { replace: true });
    return true;
  } catch (error) {
    const msg = error.message || 'Sign in failed. Please check your email and password.';
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

export default function Login({ onLogin, notice, isSubmitting = false }) {
  const location = useLocation();
  const registeredEmail = location.state?.registeredEmail || '';
  const fromPath = typeof location.state?.from === 'string' ? location.state.from : '';
  const redirectTarget = fromPath.startsWith('/') && !fromPath.startsWith('//') &&
    !fromPath.startsWith('/login') && !fromPath.startsWith('/register')
    ? fromPath
    : '/';

  const [email, setEmail] = useState(registeredEmail);
  const [password, setPassword] = useState('');
  const [visible, setVisible] = useState(false);
  const [working, setWorking] = useState(Boolean(isSubmitting));
  const [errorMessage, setErrorMessage] = useState('');
  const navigate = useNavigate();

  async function submit(event) {
    event.preventDefault();
    if (working) return;
    await executeLogin({
      email,
      password,
      onLogin,
      notice,
      navigate,
      redirectTarget,
      setErrorMessage,
      setWorking,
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
          <h1>Your cinema,<br /><em>under control.</em></h1>
          <p>
            An effortless way to run screenings, manage reservations, and keep the magic moving.
          </p>
          <div className="login-stat">
            <span className="stat-shine">✦</span>
            <span>
              <strong>One beautiful workspace.</strong>
              <small>Movies. Showtimes. Reservations. Everything.</small>
            </span>
          </div>
        </div>
        <span className="login-art-footer">CINE CINEMA © {new Date().getFullYear()}</span>
      </div>

      <div className="login-form-side">
        <Link to="/register" className="back-preview">
          Create manager account <ArrowRight size={17} />
        </Link>

        <div className="login-form-wrap">
          <div className="login-icon"><LockKeyhole size={23} /></div>
          <span className="eyebrow">WELCOME BACK</span>
          <h2>Sign in to your<br />cinema workspace</h2>
          <p>Use your Cinema Manager credentials to manage movies, showtimes, and bookings.</p>

          {registeredEmail && !errorMessage && (
            <div className="login-connected-box" role="status">
              <CheckCircle2 size={18} />
              <div>
                <strong>Account created</strong>
                <p>Sign in with your new manager credentials to open the workspace.</p>
              </div>
            </div>
          )}

          {errorMessage && (
            <div className="reservation-action-error login-error-box" role="alert">
              <AlertCircle size={17} />
              <span>{errorMessage}</span>
            </div>
          )}

          <form onSubmit={submit} noValidate>
            <label>
              Email address <span className="req-mark">*</span>
              <div className="login-field">
                <Mail size={18} aria-hidden="true" />
                <input
                  autoComplete="username"
                  type="email"
                  placeholder="manager@example.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                />
              </div>
            </label>

            <label>
              Password <span className="req-mark">*</span>
              <div className="login-field">
                <LockKeyhole size={18} aria-hidden="true" />
                <input
                  autoComplete="current-password"
                  type={visible ? 'text' : 'password'}
                  placeholder="Your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                />
                <button
                  type="button"
                  onClick={() => setVisible((prev) => !prev)}
                  aria-label={visible ? 'Hide password' : 'Show password'}
                >
                  {visible ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </label>

            <button
              className="button button-primary login-submit"
              disabled={working}
              type="submit"
            >
              {working ? 'Signing in…' : 'Sign in to workspace'}
              <ArrowRight size={18} />
            </button>
          </form>

          <p className="auth-switch-copy">
            Need a new manager account?{' '}
            <Link to="/register" className="auth-inline-link">Register here</Link>
          </p>

          <div className="login-footnote">
            <ShieldCheck size={18} />
            <span>
              Protected access for authorized Cine Cinema management accounts.
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
