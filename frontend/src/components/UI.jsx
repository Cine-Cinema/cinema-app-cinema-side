/**
 * Shared accessible UI primitives used across all Cinema Manager pages.
 * Preserves the white/violet design tokens while keeping modals, tables,
 * and image fallbacks keyboard-accessible and responsive.
 */
import React, { useEffect, useRef, useState } from 'react';
import { Film, X, Search, LoaderCircle, AlertTriangle } from 'lucide-react';
import { money, niceDate } from '../lib/api';

/**
 * Semantic status pill shared across Showtimes, Dashboard, and Reservations.
 */
export function Badge({ status, children }) {
  const key = String(status || children || 'neutral').toLowerCase();
  const klass = key === 'paid' || key === 'active' || key === 'bookable'
    ? 'success'
    : key === 'confirmed' || key === 'upcoming'
      ? 'info'
      : key === 'in_progress'
        ? 'warning'
        : key === 'rejected' || key === 'inactive' || key === 'cancelled'
          ? 'danger'
          : 'neutral';
  return (
    <span className={`badge ${klass}`}>
      <span className="badge-dot" aria-hidden="true" />
      {children || status}
    </span>
  );
}

/**
 * Movie poster artwork with graceful fallback when no poster exists or fails to load.
 * Accepts cacheBust so replacing/deleting a poster refreshes browser-cached <img> URLs.
 */
export function Poster({ movie, small = false, cacheBust = 0 }) {
  const rawSrc = movie?.posterUrl || null;
  const src = rawSrc && cacheBust > 0 && rawSrc.startsWith('/api/')
    ? `${rawSrc}${rawSrc.includes('?') ? '&' : '?'}v=${cacheBust}`
    : rawSrc;
  const [imgFailed, setImgFailed] = useState(false);

  // Reset image error state whenever the poster URL or revision changes.
  useEffect(() => {
    setImgFailed(false);
  }, [src]);

  const title = movie?.title || 'Now showing';
  const palette = ['endgame', 'interstellar', 'dune', 'batman', 'other'];
  const art = movie?.art || palette[Math.abs(Number(movie?.id || 0)) % palette.length];

  return (
    <div className={`movie-art movie-art--${art} ${small ? 'movie-art--small' : ''}`}>
      {src && !imgFailed ? (
        <img
          src={src}
          alt={`${title} poster`}
          loading="lazy"
          onError={() => setImgFailed(true)}
        />
      ) : null}
      <div className="movie-art-shapes" aria-hidden="true"><span /><span /><span /></div>
      <div className="movie-art-copy">
        <Film size={small ? 17 : 23} />
        <strong>{title}</strong>
        <em>CINE CINEMA</em>
      </div>
    </div>
  );
}

/**
 * Accessible modal dialog with background scroll lock, Escape-to-close,
 * Tab focus trapping, and focus restoration to the triggering button.
 */
export function Modal({ title, subtitle, onClose, children }) {
  const dialogRef = useRef(null);
  const onCloseRef = useRef(onClose);

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  useEffect(() => {
    const triggerElement = document.activeElement;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        onCloseRef.current?.();
        return;
      }
      if (event.key !== 'Tab' || !dialogRef.current) return;

      const focusable = [...dialogRef.current.querySelectorAll(
        'button:not(:disabled),input:not(:disabled),textarea:not(:disabled),select:not(:disabled),a[href],[tabindex]:not([tabindex="-1"])'
      )].filter((el) => el.getClientRects().length > 0);

      if (!focusable.length) return;
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.body.style.overflow = previousOverflow;
      window.removeEventListener('keydown', handleKeyDown);
      if (triggerElement && typeof triggerElement.focus === 'function') {
        triggerElement.focus();
      }
    };
  }, []);

  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="modal-card" ref={dialogRef} role="dialog" aria-modal="true" aria-label={title}>
        <div className="modal-head">
          <div>
            <h2>{title}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          <button type="button" className="icon-button" aria-label="Close dialog" onClick={onClose}>
            <X size={19} />
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

/**
 * Reusable in-app confirmation modal replacing native window.confirm() prompts
 * for destructive or critical manager actions (delete movie, remove poster, status toggle, email change).
 */
export function ConfirmModal({
  title,
  subtitle,
  message,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  danger = false,
  busy = false,
  error = '',
  onConfirm,
  onCancel,
}) {
  return (
    <Modal title={title} subtitle={subtitle} onClose={() => !busy && onCancel()}>
      <div className="confirm-modal-body">
        <div className={`confirm-modal-icon ${danger ? 'danger' : ''}`}>
          <AlertTriangle size={22} />
        </div>
        <p>{message}</p>
        {error && <div className="reservation-action-error" role="alert">{error}</div>}
        <div className="modal-actions">
          <button type="button" className="outline-button" onClick={onCancel} disabled={busy}>
            {cancelLabel}
          </button>
          <button
            type="button"
            className={`button ${danger ? 'button-danger' : 'button-primary'}`}
            onClick={onConfirm}
            disabled={busy}
          >
            {busy ? 'Please wait…' : confirmLabel}
          </button>
        </div>
      </div>
    </Modal>
  );
}

export function EmptyState({
  title = 'Nothing here yet',
  message = 'Try another search or add a new item.',
  icon: Icon = Search,
}) {
  return (
    <div className="empty-state">
      <div className="empty-icon"><Icon size={23} /></div>
      <h3>{title}</h3>
      <p>{message}</p>
    </div>
  );
}

export function Spinner({ text = 'Loading...' }) {
  return (
    <div className="loading-state" role="status">
      <LoaderCircle size={24} className="spin" />
      <span>{text}</span>
    </div>
  );
}

export function SectionTitle({ eyebrow, title, action }) {
  return (
    <div className="section-title">
      <div>
        {eyebrow && <div className="eyebrow">{eyebrow}</div>}
        <h2>{title}</h2>
      </div>
      {action}
    </div>
  );
}

export function ReservationStatus({ r }) {
  return (
    <Badge status={r.status}>
      {String(r.status || 'UNKNOWN').toLowerCase().replace(/^./, (c) => c.toUpperCase())}
    </Badge>
  );
}

/**
 * Renders one reservation row.
 * Desktop renders as a table row; <= 700px CSS turns it into a labeled mobile card via data-label.
 */
export function ReservationRow({ r, onPay, onCancel, onView, canPay, paying = false }) {
  const seats = r.seatNumbers ?? r.seats;
  const id = r.id ?? r.reservationId;
  const status = String(r.status || 'UNKNOWN').toUpperCase();

  return (
    <tr>
      <td data-label="Customer / ID">
        <strong className="table-strong">{r.customerName || r.customer?.name || 'Guest'}</strong>
        <div className="table-sub" title={String(id || '')}>{String(id || '').slice(0, 18)}</div>
      </td>
      <td data-label="Movie">{r.movieTitle || r.title || `Showtime #${r.showtimeId ?? '—'}`}</td>
      <td data-label="Showtime">#{r.showtimeId ?? '—'}</td>
      <td data-label="Seats">
        {Array.isArray(seats)
          ? (seats.length ? `${seats.join(', ')}${status === 'CANCELLED' ? ' (released)' : ''}` : '—')
          : 'Unavailable'}
      </td>
      <td data-label="Amount" className="td-price">{money(r.totalAmount)}</td>
      <td data-label="Status"><ReservationStatus r={r} /></td>
      <td data-label="Actions" className="reservation-row-actions">
        <button type="button" className="table-link" onClick={() => onView(r)}>Details</button>
        {status === 'CONFIRMED' && canPay && (
          <button
            type="button"
            disabled={paying}
            className="table-link mark-paid-link"
            onClick={() => onPay(r)}
          >
            {paying ? 'Saving…' : 'Mark paid'}
          </button>
        )}
        {status === 'CONFIRMED' && onCancel && (
          <button
            type="button"
            disabled={paying}
            className="table-link cancel-res-link"
            onClick={() => onCancel(r)}
          >
            Cancel
          </button>
        )}
      </td>
    </tr>
  );
}

export function Metric({ icon: Icon, color, eyebrow, value, note, trend }) {
  return (
    <div className="metric">
      <div className="metric-top">
        <span className={`metric-icon ${color}`}><Icon size={20} /></span>
        {trend && <span className="metric-trend">{trend}</span>}
      </div>
      <div className="metric-number">{value}</div>
      <div className="metric-label">{eyebrow}</div>
      <div className="metric-note">{note}</div>
    </div>
  );
}

export function formatShowDate(s) {
  return `${niceDate(s.showDate)} · ${String(s.showTime || '').slice(0, 5)}`;
}
