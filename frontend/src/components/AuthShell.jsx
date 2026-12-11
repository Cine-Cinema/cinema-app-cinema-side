/**
 * Shared two-column branding shell for all authentication & recovery screens
 * (/login, /register, /verify-email, /resend-verification, /forgot-password, /reset-password).
 *
 * Preserves Cine Cinema's existing branding, gradients, icons, and responsive breakpoints
 * without duplicating the art panel and form container markup across six pages.
 */
import React from 'react';
import { Link } from 'react-router';
import { Clapperboard, Sparkles, ShieldCheck } from 'lucide-react';

export default function AuthShell({
  artHeadline,
  artDescription,
  statTitle = 'Protected Manager Access',
  statSubtitle = 'Email verification, two-step OTP sign-in, and session revocation.',
  topLinkTo,
  topLinkLabel,
  topLinkIcon,
  topLinkState,
  topLinkOnClick,
  formSideClassName = '',
  icon,
  eyebrow,
  title,
  subtitle,
  footnote = 'Protected access for authorized Cine Cinema management accounts.',
  children,
}) {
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
          <h1>{artHeadline}</h1>
          <p>{artDescription}</p>
          <div className="login-stat">
            <span className="stat-shine">✦</span>
            <span>
              <strong>{statTitle}</strong>
              <small>{statSubtitle}</small>
            </span>
          </div>
        </div>
        <span className="login-art-footer">CINE CINEMA © {new Date().getFullYear()}</span>
      </div>

      <div className={`login-form-side ${formSideClassName}`.trim()}>
        {topLinkTo && topLinkLabel && (
          <Link
            to={topLinkTo}
            state={topLinkState}
            onClick={topLinkOnClick}
            className="back-preview"
          >
            {topLinkLabel}
            {topLinkIcon}
          </Link>
        )}

        <div className="login-form-wrap">
          <div className="login-icon">{icon}</div>
          <span className="eyebrow">{eyebrow}</span>
          <h2>{title}</h2>
          {subtitle && <p>{subtitle}</p>}

          {children}

          <div className="login-footnote">
            <ShieldCheck size={18} />
            <span>{footnote}</span>
          </div>
        </div>
      </div>
    </div>
  );
}
