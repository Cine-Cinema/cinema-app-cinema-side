/**
 * Forgot password request screen (/forgot-password).
 *
 * Calls POST /api/auth/forgot-password with { email }.
 * Security rules:
 *   - Never reveals whether an email address is registered.
 *   - Explains clearly that HTTP 202 Accepted means the request was queued for background
 *     processing, not guaranteed delivered (only verified accounts receive reset emails).
 */
import React, { useState } from 'react';
import {
  Link,
  useLocation
} from 'react-router';

import {
  AlertCircle, ArrowLeft, ArrowRight, CheckCircle2, KeyRound, Mail
} from 'lucide-react';
import AuthShell from '../components/AuthShell';
import { forgotPassword } from '../lib/api';

/**
 * Submits a password recovery request and updates UI state safely.
 */
export async function executeForgotPassword({
  email,
  forgotPasswordFn = forgotPassword,
  setSuccessMessage,
  setErrorMessage,
  setWorking,
  notice,
}) {
  setWorking(true);
  setErrorMessage('');
  setSuccessMessage('');

  try {
    const response = await forgotPasswordFn(email);
    const msg =
      response?.message ||
      'If an eligible account exists, password reset instructions will be sent.';
    setSuccessMessage(msg);
    notice?.(msg, 'info');
    return true;
  } catch (error) {
    const status = error?.status;
    let msg = error?.message || 'Unable to process password recovery request.';
    if (status === 429) {
      msg = 'Too many password recovery requests. Please wait 15 minutes before trying again.';
    } else if (status === 503) {
      msg = 'Password recovery is temporarily busy. Please try again shortly.';
    }
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

export default function ForgotPassword({ notice }) {

  const location = useLocation();

  const [email, setEmail] = useState(
    () => location.state?.email || ''
  );
  const [working, setWorking] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [successMessage, setSuccessMessage] = useState('');

  async function submit(event) {
    event.preventDefault();
    if (working) return;
    await executeForgotPassword({
      email,
      setSuccessMessage,
      setErrorMessage,
      setWorking,
      notice,
    });
  }

  return (
    <AuthShell
      artHeadline={<>Recover your<br /><em>manager access.</em></>}
      artDescription="Reset links are single-use, valid for 15 minutes, and automatically revoke all older active sessions once completed."
      statTitle="Account-Enumeration Safe"
      statSubtitle="Responses stay identical whether or not an email address is registered."
      topLinkTo="/login"
      topLinkLabel="Return to sign in"
      topLinkState={{
        email: email.trim()
      }}
      topLinkIcon={<ArrowLeft size={17} />}
      icon={<KeyRound size={23} />}
      eyebrow="PASSWORD RECOVERY"
      title={<>Forgot your<br />password?</>}
      subtitle="Enter your manager email address to request a single-use password reset link."
    >
      {successMessage && (
        <div className="login-connected-box" role="status">
          <CheckCircle2 size={18} />
          <div>
            <strong>Recovery request accepted</strong>
            <p>
              {successMessage} Acceptance means the request was queued — check your Gmail inbox
              (and spam folder) if your account is registered and email-verified.
            </p>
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
          Manager email <span className="req-mark">*</span>
          <div className="login-field">
            <Mail size={18} aria-hidden="true" />
            <input
              autoFocus
              type="email"
              autoComplete="username"
              placeholder="manager@example.com"
              maxLength={100}
              value={email}
              onChange={(e) => {

                setEmail(e.target.value);

                setErrorMessage('');

                setSuccessMessage('');

              }}
              required
            />
          </div>
        </label>

        <button
          className="button button-primary login-submit"
          disabled={working}
          type="submit"
        >
          {working ? 'Submitting request…' : 'Send reset instructions'}
          <ArrowRight size={18} />
        </button>
      </form>

      <div className="auth-utility-links">
        <p className="auth-switch-copy">
          Remembered your password?{' '}
          <Link
            to="/login"

            state={{
              email: email.trim()
            }}

            className="auth-inline-link"
          >
            Return to sign in
          </Link>
        </p>
      </div>
    </AuthShell>
  );
}
