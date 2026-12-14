/**
 * Cinema Manager two-step authentication screen (Password -> 6-digit Login OTP).
 *
 * Step 1: Submits email and password to POST /api/auth/login.
 *         Backend validates credentials and verified email status, then returns an
 *         OTP challenge ({ status: "OTP_REQUIRED", challengeId, expiresAt, expiresInSeconds })
 *         without issuing a JWT.
 *
 * Step 2: Manager enters the 6-digit OTP sent to their email and submits POST /api/auth/verify-otp.
 *         Only after OTP verification succeeds does React receive and store the JWT via onLogin().
 *
 * Security rules:
 *   - Never saves passwords or OTPs in localStorage or sessionStorage.
 *   - Clears the password input from memory as soon as Step 1 succeeds.
 *   - Requesting a replacement code returns to Step 1 so the manager re-enters credentials
 *     (matching AuthController policy).
 */
import React, { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import {
  ArrowLeft, ArrowRight, Eye, EyeOff, KeyRound, LockKeyhole, Mail,
  RefreshCw, AlertCircle, CheckCircle2, Clock
} from 'lucide-react';
import AuthShell from '../components/AuthShell';
import { login, verifyOtp } from '../lib/api';

const EMPTY_DIGITS = ['', '', '', '', '', ''];


/**
 * Formats an HTTP error from Step 1 login into a clear, student- and manager-friendly message.
 */
export function describeLoginError(error) {
  const status = error?.status;
  if (status === 400) {
    return {
      message: error.message || 'Please check your email address and password format.',
      needsVerification: false,
    };
  }
  if (status === 401) {
    return {
      message: error.message || 'Invalid email or password.',
      needsVerification: false,
    };
  }
  if (status === 403) {
    return {
      message: 'Please verify your email address before signing in. You can request a fresh verification link below.',
      needsVerification: true,
    };
  }
  if (status === 429) {
    return {
      message: error.message || 'Too many login requests. Please wait a few minutes and try again.',
      needsVerification: false,
    };
  }
  if (status === 502) {
    return {
      message: 'The email service returned an invalid confirmation while sending your login code. Please try again.',
      needsVerification: false,
    };
  }
  if (status === 503) {
    return {
      message: 'The verification email service is temporarily unavailable. Please try again shortly.',
      needsVerification: false,
    };
  }
  return {
    message: error?.message || 'Sign in failed. Please check your email and password.',
    needsVerification: false,
  };
}

/**
 * Formats an HTTP error from Step 2 OTP verification.
 */
export function describeOtpError(error) {
  const status = error?.status;
  if (status === 400) {
    return error.message || 'Verification code must contain exactly six digits.';
  }
  if (status === 401) {
    return 'Invalid, expired, or locked verification code. Please check the 6 digits or request a replacement code.';
  }
  if (status === 429) {
    return error.message || 'Too many OTP verification attempts. Please wait before trying again.';
  }
  return error?.message || 'Unable to verify the code. Please try again.';
}

/**
 * Executes Step 1 (email + password -> OTP challenge).
 * Never saves a JWT; stores the returned challenge in React state via setChallenge().
 */
export async function executeLoginChallenge({
  email,
  password,
  loginFn = login,
  setChallenge,
  setPassword,
  setOtpDigits,
  setNeedsVerification,
  setErrorMessage,
  setWorking,
  notice,
}) {
  setWorking(true);
  setErrorMessage('');
  setNeedsVerification?.(false);

  try {
    const challenge = await loginFn(email, password);
    // Do not keep the raw password in React state after Step 1 succeeds.
    setPassword?.('');
    setOtpDigits?.([...EMPTY_DIGITS]);
    setChallenge(challenge);
    notice?.('Verification code sent to your email. Enter the 6-digit code to continue.', 'info');
    return true;
  } catch (error) {
    const details = describeLoginError(error);
    setErrorMessage(details.message);
    setNeedsVerification?.(details.needsVerification);
    notice?.(details.message, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

/**
 * Executes Step 2 (challengeId + 6-digit OTP -> signed JWT).
 * Only calls onLogin(token) and navigates to the dashboard after OTP verification succeeds.
 */
export async function executeOtpVerification({
  challengeId,
  otp,
  verifyOtpFn = verifyOtp,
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
    const { token } = await verifyOtpFn(challengeId, otp);
    onLogin(token);
    notice?.('Signed in successfully.', 'success');
    navigate(redirectTarget, { replace: true });
    return true;
  } catch (error) {
    const message = describeOtpError(error);
    setErrorMessage(message);
    notice?.(message, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

/**
 * Computes remaining whole seconds until challenge expiration.
 */
function computeRemainingSeconds(challenge, nowMs = Date.now()) {
  if (!challenge) return 0;
  if (challenge.expiresAt) {
    const targetMs = Date.parse(challenge.expiresAt);
    if (Number.isFinite(targetMs)) {
      return Math.max(0, Math.ceil((targetMs - nowMs) / 1000));
    }
  }
  return Math.max(0, Number(challenge.expiresInSeconds) || 0);
}

function formatCountdown(totalSeconds) {
  const mins = Math.floor(totalSeconds / 60);
  const secs = totalSeconds % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

function maskEmail(email) {
  const value = String(email || '').trim();
  const atIndex = value.lastIndexOf('@');

  if (atIndex <= 0) {
    return 'your registered email address';
  }

  const name = value.slice(0, atIndex);
  const domain = value.slice(atIndex + 1);

  return `${name.charAt(0)}••••••@${domain}`;
}

export default function Login({
  onLogin,
  notice,
  isSubmitting = false,
  initialChallenge = null,
  registrationDraftRef
}) {
  const location = useLocation();
  const navigate = useNavigate();

  const registeredEmail = location.state?.registeredEmail || '';
  const emailVerified = Boolean(location.state?.emailVerified);
  const passwordReset = Boolean(location.state?.passwordReset);
  const fromPath = typeof location.state?.from === 'string' ? location.state.from : '';
  const redirectTarget = fromPath.startsWith('/') && !fromPath.startsWith('//') &&
    !fromPath.startsWith('/login') && !fromPath.startsWith('/register')
    ? fromPath
    : '/';

  const [email, setEmail] = useState(
  () => registeredEmail ||
        location.state?.email ||
        ''
);
  const [password, setPassword] = useState('');
  const [visible, setVisible] = useState(false);
  const [working, setWorking] = useState(Boolean(isSubmitting));
  const [errorMessage, setErrorMessage] = useState('');
  const [needsVerification, setNeedsVerification] = useState(false);

  // Step 2 challenge lives strictly in React component state (never browser storage).
  const [challenge, setChallenge] = useState(initialChallenge);
  const [otpDigits, setOtpDigits] = useState([...EMPTY_DIGITS]);
  const [remainingSeconds, setRemainingSeconds] = useState(() =>
    computeRemainingSeconds(initialChallenge)
  );
  const otpRefs = useRef([]);

  // Update the OTP expiration countdown once per second while Step 2 is active.
  useEffect(() => {
    if (!challenge) {
      setRemainingSeconds(0);
      return undefined;
    }

    const fallbackDeadline = Date.now() + ((Number(challenge.expiresInSeconds) || 300) * 1000);
    const expiresMs = challenge.expiresAt && Number.isFinite(Date.parse(challenge.expiresAt))
      ? Date.parse(challenge.expiresAt)
      : fallbackDeadline;

    const tick = () => {
      setRemainingSeconds(Math.max(0, Math.ceil((expiresMs - Date.now()) / 1000)));
    };

    tick();
    const timer = setInterval(tick, 1000);
    return () => clearInterval(timer);
  }, [challenge]);

  // Focus the first OTP box when transitioning into Step 2.

  const emailInputRef = useRef(null);
  const passwordInputRef = useRef(null);

  useEffect(() => {
    if (challenge) {
      return;
    }

    if (emailInputRef.current?.value.trim()) {
      passwordInputRef.current?.focus();
    } else {
      emailInputRef.current?.focus();
    }
  }, [challenge]);

  useEffect(() => {
    if (challenge) {
      otpRefs.current[0]?.focus();
    }
  }, [challenge]);

  function returnToCredentialsStep() {
    setChallenge(null);
    setOtpDigits([...EMPTY_DIGITS]);
    setPassword('');
    setErrorMessage('');
    setNeedsVerification(false);
    setVisible(false);
  }

  function requestReplacementCode() {
    if (working) return;

    returnToCredentialsStep();

    notice?.(
      'Re-enter your password to receive a new verification code.',
      'info'
    );
  }

  function clearOtpCode() {
  if (working) return;

  setOtpDigits([...EMPTY_DIGITS]);
  setErrorMessage('');

  otpRefs.current[0]?.focus();
}

  function updateOtpFromText(startIndex, rawText) {
    const digitsOnly = String(rawText || '').replace(/\D/g, '');
    if (!digitsOnly) return;

    const next = [...otpDigits];
    // When pasting or autofilling multiple digits (e.g. "048291"), fill cleanly from slot 0 if >= 6 chars.
    const cursorStart = digitsOnly.length >= 6 ? 0 : startIndex;
    for (let offset = 0; offset < digitsOnly.length && cursorStart + offset < 6; offset += 1) {
      next[cursorStart + offset] = digitsOnly[offset];
    }
    setOtpDigits(next);
    if (errorMessage) setErrorMessage('');

    const nextFocus = Math.min(5, cursorStart + digitsOnly.length);
    otpRefs.current[nextFocus]?.focus();
  }

  function handleOtpChange(index, event) {
    const rawValue = event.target.value;
    if (!rawValue) {
      const next = [...otpDigits];
      next[index] = '';
      setOtpDigits(next);
      if (errorMessage) setErrorMessage('');
      return;
    }
    updateOtpFromText(index, rawValue);
  }

  function handleOtpKeyDown(index, event) {
    if (event.key === 'Backspace') {
      setErrorMessage('');
      if (otpDigits[index]) {
        const next = [...otpDigits];
        next[index] = '';
        setOtpDigits(next);
      } else if (index > 0) {
        const next = [...otpDigits];
        next[index - 1] = '';
        setOtpDigits(next);
        otpRefs.current[index - 1]?.focus();
      }
      event.preventDefault();
    } else if (event.key === 'ArrowLeft' && index > 0) {
      otpRefs.current[index - 1]?.focus();
      event.preventDefault();
    } else if (event.key === 'ArrowRight' && index < 5) {
      otpRefs.current[index + 1]?.focus();
      event.preventDefault();
    }
  }

  function handleEmailChange(event) {

  setEmail(event.target.value);

  setErrorMessage('');

  setNeedsVerification(false);
}

function handlePasswordChange(event) {

  setPassword(event.target.value);

  setErrorMessage('');

  setNeedsVerification(false);
}

  function prepareRegistration(event) {

  // Do not transfer credentials during OTP verification
  // or when a login request is processing.

  if (
    working ||
    challenge ||
    event.defaultPrevented ||
    event.button !== 0 ||
    event.ctrlKey ||
    event.metaKey ||
    event.shiftKey ||
    event.altKey
  ) {
    return;
  }

  if (!registrationDraftRef) {
    return;
  }

  registrationDraftRef.current = {

    email: email.trim(),

    password,

    expiresAt: Date.now() + 30_000

  };
}

  function handleOtpPaste(index, event) {
    const pasted = event.clipboardData?.getData('text') || '';
    if (pasted) {
      event.preventDefault();
      updateOtpFromText(index, pasted);
    }
  }

  async function submitCredentials(event) {
    event.preventDefault();
    if (working) return;
    await executeLoginChallenge({
      email,
      password,
      setChallenge,
      setPassword,
      setOtpDigits,
      setNeedsVerification,
      setErrorMessage,
      setWorking,
      notice,
    });
  }

  async function submitOtp(event) {
    event.preventDefault();
    if (working || !challenge) return;
    const otp = otpDigits.join('');
    if (!/^\d{6}$/.test(otp)) {
      setErrorMessage('Please enter all six digits.');
      return;
    }
    await executeOtpVerification({
      challengeId: challenge.challengeId,
      otp,
      onLogin,
      notice,
      navigate,
      redirectTarget,
      setErrorMessage,
      setWorking,
    });
  }

  const otpCode = otpDigits.join('');
  const isOtpComplete = /^\d{6}$/.test(otpCode);

  if (challenge) {
    return (
      <AuthShell
        artHeadline={<>Two-step<br /><em>verification.</em></>}
        artDescription="Enter the single-use 6-digit code sent to your Gmail address to complete sign-in and issue your workspace session."
        statTitle="Single-Use OTP Protection"
        statSubtitle="Codes expire in 5 minutes and lock automatically after 5 wrong attempts."
        topLinkTo="/register"
        topLinkLabel="Create manager account"
        topLinkIcon={<ArrowRight size={17} />}
        icon={<KeyRound size={23} />}
        eyebrow="STEP 2 · LOGIN VERIFICATION"
        title={<>Enter your<br />6-digit code</>}
        subtitle={`We sent a 6-digit verification code to ${maskEmail(challenge.email || email)}. Check your inbox or spam folder.`}
        footnote="Your password was verified. A workspace JWT is issued only after this OTP code succeeds."
      >
        <div
          className={`otp-timer-bar ${
            remainingSeconds === 0 ? 'expired' : ''
          }`}
        >
          <Clock size={16} aria-hidden="true" />

          {remainingSeconds > 0 ? (
            <span role="timer" aria-live="off">
              Code expires in {formatCountdown(remainingSeconds)}
            </span>
          ) : (
            <span role="status">
              Code may have expired. Request a replacement
              if verification fails.
            </span>
          )}
        </div>

        {errorMessage && (
          <div className="reservation-action-error login-error-box" role="alert">
            <AlertCircle size={17} />
            <span>{errorMessage}</span>
          </div>
        )}

        <form onSubmit={submitOtp} noValidate>
          <fieldset className="otp-fieldset">
            <legend className="otp-legend">6-digit verification code <span className="req-mark">*</span></legend>
            <div className="otp-boxes" role="group" aria-label="Six-digit verification code">
              {otpDigits.map((digit, index) => (
                <input
                  key={index}
                  ref={(el) => { otpRefs.current[index] = el; }}
                  type="text"
                  inputMode="numeric"
                  pattern="[0-9]*"
                  autoComplete={index === 0 ? 'one-time-code' : 'off'}
                  maxLength={index === 0 ? 6 : 1}
                  aria-label={`Verification code digit ${index + 1} of 6`}
                  className="otp-digit-input"
                  value={digit}
                  onFocus={(event) => event.target.select()}
                  onChange={(e) => handleOtpChange(index, e)}
                  onKeyDown={(e) => handleOtpKeyDown(index, e)}
                  onPaste={(e) => handleOtpPaste(index, e)}
                  disabled={working}
                />
              ))}
            </div>
            <small className="field-hint">
              Leading zeros are preserved. You can paste all 6 digits directly.
            </small>
          </fieldset>

          <button
            className="button button-primary login-submit"
            disabled={working || !isOtpComplete}
            type="submit"
          >
            {working ? 'Verifying code…' : 'Verify & sign in'}
            <ArrowRight size={18} />
          </button>
        </form>

        <div className="otp-secondary-actions">
          <button
            type="button"
            className="text-button"
            onClick={clearOtpCode}
            disabled={working || !otpDigits.some(Boolean)}
          >
            Clear code
          </button>
          <button
            type="button"
            className="outline-button"
            onClick={requestReplacementCode}
            disabled={working}
          >
            <RefreshCw size={15} /> Request replacement code
          </button>
          <button
            type="button"
            className="text-button"
            onClick={returnToCredentialsStep}
            disabled={working}
          >
            <ArrowLeft size={15} /> Return to login
          </button>
        </div>
        <p className="field-hint otp-policy-note">
          For your security, requesting a replacement code requires re-entering your manager password.
        </p>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      artHeadline={<>Your cinema,<br /><em>under control.</em></>}
      artDescription="An effortless way to run screenings, manage reservations, and keep the magic moving."
      statTitle="One beautiful workspace."
      statSubtitle="Movies. Showtimes. Reservations. Everything."
      topLinkTo="/register"
      topLinkLabel="Create manager account"
      topLinkIcon={<ArrowRight size={17} />}

      topLinkState={{
        email: email.trim()
      }}

      topLinkOnClick={prepareRegistration}
      icon={<LockKeyhole size={23} />}
      eyebrow="WELCOME BACK"
      title={<>Sign in to your<br />cinema workspace</>}
      subtitle="Step 1 verifies your verified manager credentials and emails a 6-digit login code."
    >
      {registeredEmail && !errorMessage && (
        <div className="login-connected-box" role="status">
          <CheckCircle2 size={18} />
          <div>
            <strong>Account created — verify your email first</strong>
            <p>Check your Gmail inbox for the verification link before signing in.</p>
          </div>
        </div>
      )}

      {emailVerified && !errorMessage && (
        <div className="login-connected-box" role="status">
          <CheckCircle2 size={18} />
          <div>
            <strong>Email verified</strong>
            <p>Your account is ready. Sign in below to receive your 6-digit login OTP.</p>
          </div>
        </div>
      )}

      {passwordReset && !errorMessage && (
        <div className="login-connected-box" role="status">
          <CheckCircle2 size={18} />
          <div>
            <strong>Password updated</strong>
            <p>Sign in with your new password to start a fresh verified session.</p>
          </div>
        </div>
      )}

      {errorMessage && (
        <div className="reservation-action-error login-error-box" role="alert">
          <AlertCircle size={17} />
          <div className="login-error-copy">
            <span>{errorMessage}</span>
            {needsVerification && (
              <Link
                to="/resend-verification"
                state={{ email: email.trim().toLowerCase() }}
                className="auth-inline-link auth-error-action"
              >
                Resend verification email <ArrowRight size={14} />
              </Link>
            )}
          </div>
        </div>
      )}

      <form onSubmit={submitCredentials} noValidate>
        <label>
          Email address <span className="req-mark">*</span>
          <div className="login-field">
            <Mail size={18} aria-hidden="true" />
            <input
              ref={emailInputRef}
              autoComplete="username"
              type="email"
              placeholder="manager@example.com"
              value={email}
              onChange={handleEmailChange}
              required
            />
          </div>
        </label>

        <label>
          <span className="label-row">
            <span>Password <span className="req-mark">*</span></span>
            <Link
              to="/forgot-password"

              state={{
                email: email.trim()
              }}

              className="auth-inline-link auth-label-link"
            >
              Forgot password?
            </Link>
          </span>
          <div className="login-field">
            <LockKeyhole size={18} aria-hidden="true" />
            <input
              ref={passwordInputRef}
              autoComplete="current-password"
              type={visible ? 'text' : 'password'}
              placeholder="Your password"
              value={password}
              onChange={handlePasswordChange}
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
          {working ? 'Sending login code…' : 'Continue with OTP'}
          <ArrowRight size={18} />
        </button>
      </form>

      <div className="auth-utility-links">
        <p className="auth-switch-copy">
          Didn&apos;t receive a verification email?{' '}
          <Link
            to="/resend-verification"

            state={{
              email: email.trim()
            }}

            className="auth-inline-link"
          >
            Resend verification
          </Link>
        </p>
        <p className="auth-switch-copy">
          Need a new manager account?{' '}
          <Link
            to="/register"

            state={{
              email: email.trim()
            }}

            onClick={prepareRegistration}

            className="auth-inline-link"
          >
            Register here
          </Link>
        </p>
      </div>
    </AuthShell>
  );
}
