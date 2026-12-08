/**
 * Password reset page (/reset-password).
 *
 * Captures challengeId and token from the email URL hash fragment (#challengeId=...&token=...)
 * into React memory, immediately strips sensitive fragment parameters from the browser address
 * bar using window.history.replaceState(), and submits POST /api/auth/reset-password.
 *
 * Security rules:
 *   - Respects backend password policy and BCrypt's 72-byte UTF-8 limit.
 *   - Never auto-logs in after resetting the password.
 *   - Clears any obsolete local JWT/session state on success because backend incremented auth_version.
 */

import PasswordRequirements from '../components/PasswordRequirements';
import React, { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router';
import {
  AlertCircle, ArrowLeft, ArrowRight, CheckCircle2, Eye, EyeOff,
  LockKeyhole, ShieldCheck
} from 'lucide-react';
import AuthShell from '../components/AuthShell';
import { parseAuthFragment, resetPassword, validateNewPassword } from '../lib/api';

/**
 * Validates new password inputs, calls POST /api/auth/reset-password, and clears obsolete
 * local session state without automatically signing the user in.
 */
export async function executePasswordReset({
  challengeId,
  token,
  newPassword,
  confirmPassword,
  resetPasswordFn = resetPassword,
  onPasswordResetSuccess,
  setStatus,
  setNewPassword,
  setConfirmPassword,
  setErrorMessage,
  setWorking,
  notice,
}) {
  setErrorMessage('');
  try {
    validateNewPassword(newPassword, confirmPassword);
  } catch (validationError) {
    setErrorMessage(validationError.message);
    return false;
  }

  setWorking(true);
  try {
    await resetPasswordFn(challengeId, token, newPassword, confirmPassword);
    setNewPassword?.('');
    setConfirmPassword?.('');
    // Clear any stale JWT in sessionStorage because backend revoked all prior sessions.
    onPasswordResetSuccess?.();
    setStatus('success');
    notice?.('Password reset successfully. Sign in using your new password.', 'success');
    return true;
  } catch (error) {
    const httpStatus = error?.status;
    if (httpStatus === 429) {
      const msg = error.message || 'Too many password reset attempts. Please wait before trying again.';
      setErrorMessage(msg);
      notice?.(msg, 'error');
      return false;
    }

    const msg = error?.message || 'This password reset link is invalid, expired, or has already been used.';
    if (httpStatus === 400 && /link/i.test(msg)) {
      setStatus('invalid');
    }
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

export default function ResetPassword({ notice, onPasswordResetSuccess }) {
  const location = useLocation();
  const [captured, setCaptured] = useState(() => parseAuthFragment(location.hash));
  const [status, setStatus] = useState(() => (captured.isValidFormat ? 'ready' : 'invalid'));
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showNew, setShowNew] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [working, setWorking] = useState(false);
  const [errorMessage, setErrorMessage] = useState(() =>
    captured.isValidFormat
      ? ''
      : captured.hasParams
        ? 'This password reset link appears malformed or incomplete.'
        : 'No password reset link details were found in the URL.'
  );

  // Immediately remove challengeId and token from the visible browser URL bar.
  useEffect(() => {
    if (typeof window !== 'undefined' && window.location.hash) {
      window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}`);
    }
  }, []);

  async function submit(event) {
    event.preventDefault();
    if (working || !captured.isValidFormat) return;
    const ok = await executePasswordReset({
      challengeId: captured.challengeId,
      token: captured.token,
      newPassword,
      confirmPassword,
      onPasswordResetSuccess,
      setStatus,
      setNewPassword,
      setConfirmPassword,
      setErrorMessage,
      setWorking,
      notice,
    });
    if (ok) {
      // Drop the single-use token from memory after reset succeeds.
      setCaptured({ challengeId: '', token: '', hasParams: false, isValidFormat: false });
    }
  }

  return (
    <AuthShell
      artHeadline={<>Set a strong<br /><em>new password.</em></>}
      artDescription="Resetting your password immediately revokes all active JWT sessions for your account across every browser."
      statTitle="Session Revocation Included"
      statSubtitle="Old tokens stop working the moment your password changes."
      topLinkTo="/login"
      topLinkLabel="Return to sign in"
      topLinkIcon={<ArrowLeft size={17} />}
      icon={status === 'success' ? <CheckCircle2 size={23} /> : <LockKeyhole size={23} />}
      eyebrow="RESET PASSWORD"
      title={
        status === 'success'
          ? <>Password reset<br />complete</>
          : status === 'invalid'
            ? <>Reset link<br />unavailable</>
            : <>Choose a new<br />password</>
      }
      subtitle={
        status === 'success'
          ? 'Your password was updated and all previous sessions were signed out. Sign in with your new password.'
          : status === 'invalid'
            ? 'Password reset links are single-use and expire after 15 minutes.'
            : 'Enter a new password between 8 and 72 UTF-8 bytes to regain access to your manager workspace.'
      }
    >
      {status === 'success' && (
        <div className="auth-action-stack">
          <div className="login-connected-box" role="status">
            <CheckCircle2 size={18} />
            <div>
              <strong>Password updated</strong>
              <p>For security, you are not signed in automatically. Sign in with your new password and OTP.</p>
            </div>
          </div>
          <Link
            to="/login"
            state={{ passwordReset: true }}
            className="button button-primary login-submit"
          >
            Sign in with new password <ArrowRight size={18} />
          </Link>
        </div>
      )}

      {status === 'invalid' && (
        <div className="auth-action-stack">
          <div className="reservation-action-error login-error-box" role="alert">
            <AlertCircle size={17} />
            <span>{errorMessage}</span>
          </div>
          <Link to="/forgot-password" className="button button-primary login-submit">
            Request new reset link <ArrowRight size={17} />
          </Link>
          <Link to="/login" className="button outline-button">
            <ArrowLeft size={16} /> Return to sign in
          </Link>
        </div>
      )}

      {status === 'ready' && (
        <>
          {errorMessage && (
            <div className="reservation-action-error login-error-box" role="alert">
              <AlertCircle size={17} />
              <span>{errorMessage}</span>
            </div>
          )}

          <form onSubmit={submit} noValidate>
            <label>
              New password <span className="req-mark">*</span>
              <div className="login-field">
                <LockKeyhole size={18} aria-hidden="true" />
                <input
                  type={showNew ? 'text' : 'password'}
                  name="newPassword"
                  autoComplete="new-password"
                  placeholder="8 to 72 characters"
                  minLength={8}
                  maxLength={72}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  required
                />
                <button
                  type="button"
                  onClick={() => setShowNew((prev) => !prev)}
                  aria-label={showNew ? 'Hide new password' : 'Show new password'}
                >
                  {showNew ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </label>
            <PasswordRequirements password={newPassword} />

            <label>
              Confirm new password <span className="req-mark">*</span>
              <div className="login-field">
                <ShieldCheck size={18} aria-hidden="true" />
                <input
                  type={showConfirm ? 'text' : 'password'}
                  name="confirmPassword"
                  autoComplete="new-password"
                  placeholder="Re-enter your new password"
                  minLength={8}
                  maxLength={72}
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                />

                {confirmPassword && (
  <small
    className={
      newPassword === confirmPassword
        ? 'password-match-success'
        : 'password-match-error'
    }
    aria-live="polite"
  >
    {newPassword === confirmPassword
      ? '✓ Passwords match'
      : 'Passwords do not match'}
  </small>
)}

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
              {working ? 'Resetting password…' : 'Update password'}
              <ArrowRight size={18} />
            </button>
          </form>

          <div className="auth-utility-links">
            <p className="auth-switch-copy">
              Back to{' '}
              <Link to="/login" className="auth-inline-link">Sign in</Link>
            </p>
          </div>
        </>
      )}
    </AuthShell>
  );
}
