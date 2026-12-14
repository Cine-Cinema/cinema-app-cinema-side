/**
 * Resend verification email screen (/resend-verification).
 *
 * Calls POST /api/auth/resend-verification with LoginRequest ({ email, password }).
 * Supports both newly registered managers whose email failed/expired AND managers whose
 * accounts existed before email verification was introduced — without ever modifying
 * database flags manually.
 */
import React, { useState } from 'react';
import { Link, useLocation } from 'react-router';
import {
  AlertCircle, ArrowLeft, ArrowRight, CheckCircle2, Eye, EyeOff,
  LockKeyhole, Mail, RefreshCw
} from 'lucide-react';
import AuthShell from '../components/AuthShell';
import { resendVerification } from '../lib/api';

/**
 * Validates credentials and submits POST /api/auth/resend-verification.
 */
export async function executeResendVerification({
  email,
  password,
  resendFn = resendVerification,
  setPassword,
  setSuccessMessage,
  setErrorMessage,
  setWorking,
  notice,
}) {
  setWorking(true);
  setErrorMessage('');
  setSuccessMessage('');

  try {
    const response = await resendFn(email, password);
    setPassword?.('');
    const msg =
      response?.message ||
      'If verification is required, a verification email has been requested. Please check your Gmail inbox.';
    setSuccessMessage(msg);
    notice?.(msg, 'success');
    return true;
  } catch (error) {
    const status = error?.status;
    let msg = error?.message || 'Unable to resend verification email.';
    if (status === 401) {
      msg = 'Invalid email or password.';
    } else if (status === 429) {
      msg = 'Too many verification email requests. Please wait 15 minutes before trying again.';
    } else if (status === 502 || status === 503) {
      msg = 'The verification email service is temporarily unavailable. Please try again later.';
    }
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

export default function ResendVerification({ notice }) {
  const location = useLocation();
  const initialEmail = location.state?.email || '';

  const [email, setEmail] = useState(initialEmail);
  const [password, setPassword] = useState('');
  const [visible, setVisible] = useState(false);
  const [working, setWorking] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [successMessage, setSuccessMessage] = useState('');

  async function submit(event) {
    event.preventDefault();
    if (working) return;
    await executeResendVerification({
      email,
      password,
      setPassword,
      setSuccessMessage,
      setErrorMessage,
      setWorking,
      notice,
    });
  }

  return (
    <AuthShell
      artHeadline={<>Activate your<br /><em>manager access.</em></>}
      artDescription="Existing and newly registered manager accounts can request a fresh verification link anytime after entering their credentials."
      statTitle="Credential-Protected Resend"
      statSubtitle="Only the account owner can trigger a replacement verification link."
      topLinkTo="/login"
      topLinkLabel="Return to sign in"

      topLinkState={{
        email: email.trim()
      }}
      topLinkIcon={<ArrowLeft size={17} />}
      icon={<RefreshCw size={23} />}
      eyebrow="EMAIL VERIFICATION"
      title={<>Resend verification<br />email</>}
      subtitle="Enter your manager email and password to request a new 30-minute verification link. Accounts created before verification was introduced can verify here too."
    >
      {successMessage && (
        <div className="login-connected-box" role="status">
          <CheckCircle2 size={18} />
          <div>
            <strong>Verification request submitted</strong>
            <p>{successMessage}</p>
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
              autoFocus={!initialEmail.trim()}
              type="email"
              autoComplete="username"
              placeholder="manager@example.com"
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

        <label>
          Password <span className="req-mark">*</span>
          <div className="login-field">
            <LockKeyhole size={18} aria-hidden="true" />
            <input
              autoFocus={Boolean(initialEmail.trim())}
              type={visible ? 'text' : 'password'}
              autoComplete="current-password"
              placeholder="Your manager password"
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                setErrorMessage('');
                setSuccessMessage('');
              }}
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
          {working ? 'Sending verification email…' : 'Send verification link'}
          <ArrowRight size={18} />
        </button>
      </form>

      <div className="auth-utility-links">
        <p className="auth-switch-copy">
          Already verified?{' '}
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
