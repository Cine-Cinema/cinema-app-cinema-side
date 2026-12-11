/**
 * Cinema Manager registration screen.
 *
 * Calls POST /api/auth/register using RegisterRequest fields:
 *   - name (required, max 100)
 *   - address (optional, max 200)
 *   - email (required, valid email, max 100)
 *   - password (required, 8..72 UTF-8 bytes)
 *
 * Sends the manager enrollment key strictly through the X-Cine-Enrollment-Key header.
 * Security rules:
 *   - Enrollment key is NEVER hardcoded, read from VITE_* env vars, or saved in storage.
 *   - confirmPassword and enrollmentKey are NEVER placed in the JSON request body.
 *   - On HTTP 201, instructs the manager to verify their email before signing in.
 *   - On HTTP 503 ("Account saved..."), guides the manager to /resend-verification instead
 *     of attempting duplicate registration.
 */
import PasswordRequirements from '../components/PasswordRequirements';
import React, {
  useEffect,
  useState
} from 'react';

import {
  Link,
  useLocation
} from 'react-router';

import {
  ArrowLeft, ArrowRight, Building2, Eye, EyeOff, KeyRound,
  LockKeyhole, Mail, MapPin, ShieldCheck, AlertCircle, CheckCircle2, AlertTriangle
} from 'lucide-react';
import AuthShell from '../components/AuthShell';
import { register, registerPayload } from '../lib/api';

const initialForm = {
  name: '',
  address: '',
  email: '',
  enrollmentKey: '',
  password: '',
  confirmPassword: '',
};

/**
 * Validates and submits manager registration while guarding against duplicate submissions
 * and handling email-delivery-failed (503) states cleanly.
 */
export async function executeRegistration({
  form,
  registerFn = register,
  setErrorMessage,
  setResultState,
  setWorking,
  setForm,
  notice,
}) {
  setErrorMessage('');
  try {
    registerPayload(form);
  } catch (validationError) {
    setErrorMessage(validationError.message);
    return false;
  }

  const normalizedEmail = String(form.email || '').trim().toLowerCase();
  setWorking(true);

  try {
    const created = await registerFn(form);
    const createdEmail = created?.email || normalizedEmail;
    // Clear sensitive password & enrollment key fields from memory as soon as registration completes.
    setForm?.((prev) => ({
      ...prev,
      enrollmentKey: '',
      password: '',
      confirmPassword: '',
    }));
    setResultState?.({
      type: 'verified_pending',
      email: createdEmail,
      message: `Account created for ${createdEmail}. Please check your Gmail inbox and click the verification link (valid for 30 minutes) before signing in.`,
    });
    notice?.(`Account created for ${createdEmail}. Check your email to verify.`, 'success');
    return true;
  } catch (error) {
    const status = error?.status;
    const rawMsg = error?.message || 'Registration failed. Please check your details and try again.';

    // Backend saves the account first and then sends the email; 503 means the account IS saved!
    if (status === 503 || /Account saved/i.test(rawMsg)) {
      setForm?.((prev) => ({
        ...prev,
        enrollmentKey: '',
        password: '',
        confirmPassword: '',
      }));
      const deliveryMessage =
        'Your manager account was saved, but the verification email could not be delivered right now. Do not register again — use Resend Verification once the email service is available.';
      setResultState?.({
        type: 'delivery_failed',
        email: normalizedEmail,
        message: deliveryMessage,
      });
      notice?.(deliveryMessage, 'error');
      return false;
    }

    let friendlyMsg = rawMsg;
    if (status === 403) {
      friendlyMsg = 'Registration is not authorized. Please check your manager enrollment key.';
    } else if (status === 429) {
      friendlyMsg = 'Too many registration requests. Please wait before trying again.';
    }

    setErrorMessage(friendlyMsg);
    notice?.(friendlyMsg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}

export default function Register({
  notice,
  isSubmitting = false,
  registrationDraftRef
}) {

  const location = useLocation();

  const [form, setForm] = useState(() => ({

    ...initialForm,

    email: location.state?.email || ''

  }));
  const [showEnrollmentKey, setShowEnrollmentKey] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [working, setWorking] = useState(Boolean(isSubmitting));
  const [errorMessage, setErrorMessage] = useState('');
  const [resultState, setResultState] = useState(null);

  useEffect(() => {

  const draft = registrationDraftRef?.current;

  if (!draft) {
    return;
  }

  // Immediately consume and clear the handoff.

  registrationDraftRef.current = null;

  // Ignore expired handoffs.

  if (Date.now() >= draft.expiresAt) {
    return;
  }

  // Ensure the password belongs to this navigation.

  if (draft.email !== (location.state?.email || '')) {
    return;
  }

  setForm(previous => ({

    ...previous,

    password: draft.password,

    confirmPassword: ''

  }));

}, [registrationDraftRef, location.state?.email]);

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
      setResultState,
      setWorking,
      setForm,
      notice,
    });
  }

  if (resultState) {
    const isDeliveryFailed = resultState.type === 'delivery_failed';
    return (
      <AuthShell
        artHeadline={<>One cinema,<br /><em>one shared team.</em></>}
        artDescription="Create a manager account to access the shared single-hall catalog, screening calendar, seat overview, and reservation desk."
        statTitle="Shared Single-Hall Workspace"
        statSubtitle="New manager accounts manage the same cinema hall and catalog."
        topLinkTo="/login"
        topLinkLabel="Sign in instead"

        topLinkState={{
          email: form.email.trim()
        }}
        topLinkIcon={<ArrowLeft size={17} />}
        formSideClassName="register-form-side"
        icon={isDeliveryFailed ? <AlertTriangle size={23} /> : <CheckCircle2 size={23} />}
        eyebrow={isDeliveryFailed ? 'ACTION REQUIRED' : 'VERIFY YOUR EMAIL'}
        title={isDeliveryFailed ? <>Account saved —<br />resend verification</> : <>Check your inbox<br />to verify</>}
        subtitle={resultState.message}
        footnote="Manager accounts require a verified email address before two-step OTP sign-in is enabled."
      >
        <div className={isDeliveryFailed ? 'auth-warning-box' : 'login-connected-box'} role="status">
          {isDeliveryFailed ? <AlertTriangle size={18} /> : <CheckCircle2 size={18} />}
          <div>
            <strong>{resultState.email}</strong>
            <p>
              {isDeliveryFailed
                ? 'Avoid submitting registration again, as your email is already saved. Request a fresh verification link instead.'
                : 'Open the verification link from your Gmail inbox, confirm verification, and then sign in with your password + OTP.'}
            </p>
          </div>
        </div>

        <div className="auth-action-stack">
          <Link
            to="/resend-verification"
            state={{ email: resultState.email }}
            className={`button ${isDeliveryFailed ? 'button-primary' : 'outline-button'}`}
          >
            Resend verification email <ArrowRight size={17} />
          </Link>
          <Link
            to="/login"
            state={{
            email: resultState.email,
            registeredEmail: isDeliveryFailed ? '' : resultState.email
          }}
            className={`button ${isDeliveryFailed ? 'outline-button' : 'button-primary'}`}
          >
            Go to sign in <ArrowRight size={17} />
          </Link>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      artHeadline={<>One cinema,<br /><em>one shared team.</em></>}
      artDescription="Create a manager account to access the shared single-hall catalog, screening calendar, seat overview, and reservation desk."
      statTitle="Shared Single-Hall Workspace"
      statSubtitle="New manager accounts manage the same cinema hall and catalog."
      topLinkTo="/login"
      topLinkLabel="Sign in instead"
      topLinkState={{ email: form.email.trim() }}
      topLinkIcon={<ArrowLeft size={17} />}
      formSideClassName="register-form-side"
      icon={<Building2 size={23} />}
      eyebrow="MANAGER ONBOARDING"
      title={<>Create your<br />manager account</>}
      subtitle="Register with your cinema details and authorized enrollment key to manage Screen 01."
      footnote="Creating an account requires an administrator-issued enrollment key and email verification."
    >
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
          Manager enrollment key <span className="req-mark">*</span>
          <div className="login-field">
            <KeyRound size={18} aria-hidden="true" />
            <input
              type={showEnrollmentKey ? 'text' : 'password'}
              name="enrollmentKey"
              autoComplete="off"
              placeholder="64-character enrollment key"
              value={form.enrollmentKey}
              onChange={(e) => updateField('enrollmentKey', e.target.value)}
              required
            />
            <button
              type="button"
              onClick={() => setShowEnrollmentKey((prev) => !prev)}
              aria-label={showEnrollmentKey ? 'Hide enrollment key' : 'Show enrollment key'}
            >
              {showEnrollmentKey ? <EyeOff size={18} /> : <Eye size={18} />}
            </button>
          </div>
          <small className="field-hint">
            Sent securely in X-Cine-Enrollment-Key header and never saved in the browser.
          </small>
        </label>

        <label>
          Password <span className="req-mark">*</span>
          <div className="login-field">
            <LockKeyhole size={18} aria-hidden="true" />
            <input
              type={showPassword ? 'text' : 'password'}
              name="password"
              autoComplete="new-password"
              placeholder="Create a strong password"
              minLength={8}
              maxLength={72}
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
        </label>
        <PasswordRequirements password={form.password} />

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
              maxLength={72}
              value={form.confirmPassword}
              onChange={(e) => updateField('confirmPassword', e.target.value)}
              required
            />
            {form.confirmPassword && (
  <small
    className={
      form.password === form.confirmPassword
        ? 'password-match-success'
        : 'password-match-error'
    }
    aria-live="polite"
  >
    {form.password === form.confirmPassword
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
          {working ? 'Creating account…' : 'Create manager account'}
          <ArrowRight size={18} />
        </button>
      </form>

      <div className="auth-utility-links">
        <p className="auth-switch-copy">
          Already have a manager account?{' '}
          <Link
            to="/login"

            state={{
              email: form.email.trim()
            }}

            className="auth-inline-link"
          >
            Sign in here
          </Link>
        </p>
        <p className="auth-switch-copy">
          Account saved earlier but missing email?{' '}
          <Link
            to="/resend-verification"

            state={{
              email: form.email.trim()
            }}

            className="auth-inline-link"
          >
            Resend verification
          </Link>
        </p>
      </div>
    </AuthShell>
  );
}
