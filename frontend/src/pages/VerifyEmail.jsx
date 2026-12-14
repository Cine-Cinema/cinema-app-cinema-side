/**
 * Email verification page (/verify-email).
 *
 * Reads challengeId and token from the URL hash fragment (#challengeId=...&token=...),
 * captures them into React memory, and immediately removes sensitive values from the
 * browser address bar via window.history.replaceState().
 *
 * Security rules:
 *   - NEVER consumes tokens automatically on GET or page load (protects against email link scanners).
 *   - Requires an explicit button click sending POST /api/auth/verify-email.
 *   - Never logs verification tokens to the browser console.
 */
import React, { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router';
import {
  AlertCircle, ArrowLeft, ArrowRight, CheckCircle2, MailCheck, RefreshCw
} from 'lucide-react';
import AuthShell from '../components/AuthShell';
import { parseAuthFragment, verifyEmail } from '../lib/api';

/**
 * Executes explicit POST email verification and transitions UI status cleanly.
 */
export async function executeEmailVerification({
  challengeId,
  token,
  verifyEmailFn = verifyEmail,
  setStatus,
  setErrorMessage,
  setWorking,
  notice,
}) {
  setWorking(true);
  setErrorMessage('');

  try {
    await verifyEmailFn(challengeId, token);
    setStatus('success');
    notice?.('Email address verified. You can now sign in.', 'success');
    return true;
  } catch (error) {
    const httpStatus = error?.status;
    if (httpStatus === 429) {
      const msg = error.message || 'Too many email verification attempts. Please wait before trying again.';
      setStatus('rate_limited');
      setErrorMessage(msg);
      notice?.(msg, 'error');
      return false;
    }

    if (
      httpStatus == null ||
      httpStatus === 0 ||
      httpStatus >= 500
    ) {
      const msg =
        'Verification could not be confirmed. Check your connection and try again.';

      setStatus('retryable');
      setErrorMessage(msg);
      notice?.(msg, 'error');

      return false;
    }
    

    const msg = 'This verification link is invalid, expired, or has already been used.';
    setStatus('invalid');
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

export default function VerifyEmail({ notice }) {
  const location = useLocation();
  const [captured, setCaptured] = useState(
    () => parseAuthFragment(location.hash)
  );
  const [status, setStatus] = useState(() => (captured.isValidFormat ? 'ready' : 'invalid'));
  const [working, setWorking] = useState(false);
  const [errorMessage, setErrorMessage] = useState(() =>
    captured.isValidFormat
      ? ''
      : captured.hasParams
        ? 'This verification link appears malformed or incomplete.'
        : 'No verification link details were found in the URL.'
  );

  // Immediately strip sensitive challengeId and token from the visible browser address bar.
  useEffect(() => {
    if (typeof window !== 'undefined' && window.location.hash) {
      window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}`);
    }
  }, []);

  useEffect(() => {
  if (status === 'success' || status === 'invalid') {
    setCaptured({
      challengeId: '',
      token: '',
      hasParams: false,
      isValidFormat: false
    });
  }
}, [status]);

  async function handleConfirmVerify() {
    if (working || !captured.isValidFormat) return;
    await executeEmailVerification({
      challengeId: captured.challengeId,
      token: captured.token,
      setStatus,
      setErrorMessage,
      setWorking,
      notice,
    });
  }

  return (
    <AuthShell
      artHeadline={<>Confirm your<br /><em>manager email.</em></>}
      artDescription="Verifying your email ensures login OTP codes and password recovery links reach only the authorized cinema manager."
      statTitle="Explicit POST Verification"
      statSubtitle="Links are never consumed automatically on page load or by link previewers."
      topLinkTo="/login"
      topLinkLabel="Return to sign in"
      topLinkIcon={<ArrowLeft size={17} />}
      icon={status === 'success' ? <CheckCircle2 size={23} /> : <MailCheck size={23} />}
      eyebrow="EMAIL VERIFICATION"
      title={
        status === 'success'
          ? <>Email verified<br />successfully</>
          : status === 'invalid'
            ? <>Verification link<br />unavailable</>
            : <>Verify your<br />email address</>
      }
      subtitle={
        status === 'success'
          ? 'Your manager email is confirmed. Sign in with your password and 6-digit OTP.'
          : status === 'invalid'
            ? 'Verification links are single-use and expire after 30 minutes.'
            : 'Click the button below to confirm your manager email address and activate OTP login.'
      }
    >
      {status === 'ready' && (
        <div className="auth-action-stack">
          <div className="login-connected-box" role="status">
            <MailCheck size={18} />
            <div>
              <strong>Verification link captured securely</strong>
              <p>Click below to complete verification. This link can only be used once.</p>
            </div>
          </div>

          <button
            type="button"
            className="button button-primary login-submit"
            disabled={working}
            onClick={handleConfirmVerify}
          >
            {working ? 'Verifying email…' : 'Verify email address'}
            <ArrowRight size={18} />
          </button>
        </div>
      )}

      {status === 'success' && (
        <div className="auth-action-stack">
          <div className="login-connected-box" role="status">
            <CheckCircle2 size={18} />
            <div>
              <strong>Verification complete</strong>
              <p>Your account is now eligible for two-step OTP sign-in and password recovery.</p>
            </div>
          </div>
          <Link
            to="/login"
            state={{ emailVerified: true }}
            className="button button-primary login-submit"
          >
            Continue to sign in <ArrowRight size={18} />
          </Link>
        </div>
      )}

      {(status === 'retryable' || status === 'rate_limited') && (
        <div className="auth-action-stack">

          <div
            className="reservation-action-error login-error-box"
            role="alert"
          >
            <AlertCircle size={17} />
            <span>{errorMessage}</span>
          </div>

          {status === 'rate_limited' && (
            <p className="field-hint">
              Please wait before trying again.
            </p>
          )}

          <button
            type="button"
            className="button button-primary login-submit"
            disabled={working || !captured.isValidFormat}
            onClick={handleConfirmVerify}
          >
            <RefreshCw size={17} />

            {working ? 'Verifying email…' : 'Try again'}
          </button>

          <Link
            to="/login"
            className="button outline-button"
          >
            <ArrowLeft size={16} />
            Return to sign in
          </Link>

        </div>
      )}

      {status === 'invalid' && (
        <div className="auth-action-stack">
          <div className="reservation-action-error login-error-box" role="alert">
            <AlertCircle size={17} />
            <span>{errorMessage}</span>
          </div>
          <Link to="/resend-verification" className="button button-primary login-submit">
            <RefreshCw size={16} /> Resend verification email
          </Link>
          <Link to="/login" className="button outline-button">
            <ArrowLeft size={16} /> Return to sign in
          </Link>
        </div>
      )}
    </AuthShell>
  );
}
