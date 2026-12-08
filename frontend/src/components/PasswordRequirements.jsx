import React from 'react';
import { CheckCircle2, Circle } from 'lucide-react';
import { getPasswordRequirements } from '../lib/api';

export default function PasswordRequirements({ password }) {
  const requirements = getPasswordRequirements(password);

  const passed = requirements.filter(
    (requirement) => requirement.valid
  ).length;

  const allValid = passed === requirements.length;

  return (
    <div className="password-requirements">

      <div className="password-requirements-header">
        <strong>Password requirements</strong>

        <span aria-live="polite">
          {passed}/{requirements.length}
        </span>
      </div>

      <ul className="password-checklist">
        {requirements.map((requirement) => (
          <li
            key={requirement.label}
            className={
              requirement.valid
                ? 'password-rule passed'
                : 'password-rule pending'
            }
          >
            {requirement.valid ? (
              <CheckCircle2 size={15} aria-hidden="true" />
            ) : (
              <Circle size={15} aria-hidden="true" />
            )}

            <span>
              {requirement.label}
            </span>

            <span className="password-sr-only">
              {requirement.valid ? 'Met' : 'Not met'}
            </span>
          </li>
        ))}
      </ul>

      {allValid && (
        <div
          className="password-valid-message"
          role="status"
        >
          <CheckCircle2 size={16} />
          All password requirements met
        </div>
      )}

    </div>
  );
}