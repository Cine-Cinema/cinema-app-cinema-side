/**
 * Reservation Management — manager read screen and in-person payment confirmation.
 * Desktop displays a table; <=700px CSS converts each row into a labeled mobile card.
 * Spring Boot owns booking & payment truth; the browser always reloads committed records.
 */
import React, { useMemo, useState } from 'react';
import {
  Ticket, AlertCircle, Download, Search, Wallet, ShieldCheck, RefreshCw, Ban, Archive
} from 'lucide-react';
import { EmptyState, ReservationRow, Modal, Badge } from '../components/UI';
import { money, niceDate, niceDateTime, shortTime, todayInColombo } from '../lib/api';

const TABS = [
  ['ALL', 'All bookings'],
  ['CONFIRMED', 'Confirmed'],
  ['PAID', 'Paid'],
  ['CANCELLED', 'Cancelled'],
  ['REJECTED', 'Rejected'],
];

/**
 * Mitigates CSV/spreadsheet formula injection when exporting customer-supplied fields.
 */
function safeCsvCell(value) {
  const text = String(value ?? '');
  const escaped = /^[\s]*[=+@-]/.test(text) ? `'${text}` : text;
  return `"${escaped.replace(/"/g, '""')}"`;
}

function exportCsv(rows) {
  const columns = [
    'reservationId',
    'customerName',
    'showtimeId',
    'movieTitle',
    'seatNumbers',
    'totalAmount',
    'status',
    'reason',
    'createdAt',
  ];
  const csv = [
    columns.join(','),
    ...rows.map((r) => columns.map((column) => safeCsvCell(
      column === 'seatNumbers'
        ? (Array.isArray(r.seatNumbers) ? r.seatNumbers.join(' ') : '')
        : r[column]
    )).join(',')),
  ].join('\r\n');

  const url = URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = `cine-cinema-reservations-${todayInColombo()}.csv`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 500);
}

export default function Reservations({
  reservations = [],
  archivedReservations = [],
  showtimes = [],
  query = '',
  onPay,
  onCancel,
  hasLoadError = false,
  onRetry,
  payingReservationId,
}) {
  const [filter, setFilter] = useState('ALL');
  const [selectedShowtime, setSelectedShowtime] = useState('ALL');
  const [sort, setSort] = useState('recent');
  const [view, setView] = useState(null);
  const [confirm, setConfirm] = useState(null);
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelReason, setCancelReason] = useState('');
  const [showArchiveModal, setShowArchiveModal] = useState(false);
  const [actionError, setActionError] = useState('');
  const [saving, setSaving] = useState(false);

  const showtimeLookup = useMemo(
    () => new Map(showtimes.map((s) => [String(s.showtimeId ?? s.id), s])),
    [showtimes]
  );

  const showtimeIds = useMemo(() => [...new Set(
    reservations.map((r) => r.showtimeId).filter((x) => x != null)
  )].sort((a, b) => Number(a) - Number(b)), [reservations]);

  const counts = Object.fromEntries(TABS.map(([key]) => [
    key,
    key === 'ALL'
      ? reservations.length
      : reservations.filter((r) => String(r.status).toUpperCase() === key).length,
  ]));

  const filtered = useMemo(() => reservations
    .filter((r) => {
      const search = `${r.customerName || ''} ${r.movieTitle || ''} ${r.title || ''} ${r.showtimeId ?? ''} ${r.id ?? r.reservationId ?? ''}`.toLowerCase();
      return (filter === 'ALL' || String(r.status).toUpperCase() === filter) &&
        (selectedShowtime === 'ALL' || String(r.showtimeId) === selectedShowtime) &&
        search.includes(query.trim().toLowerCase());
    })
    .sort((a, b) => {
      if (sort === 'amount') return Number(b.totalAmount || 0) - Number(a.totalAmount || 0);
      if (sort === 'name') return String(a.customerName || '').localeCompare(String(b.customerName || ''));
      return String(b.createdAt || '').localeCompare(String(a.createdAt || ''));
    }), [reservations, filter, selectedShowtime, query, sort]);

  async function confirmPayment() {
    if (!confirm || saving) return;
    setSaving(true);
    setActionError('');
    try {
      await onPay(confirm);
      setConfirm(null);
      setView(null);
    } catch (error) {
      setActionError(error.message || 'Unable to update reservation.');
    } finally {
      setSaving(false);
    }
  }

  async function confirmCancellation(event) {
    event.preventDefault();
    if (!cancelTarget || !onCancel || saving) return;
    setSaving(true);
    setActionError('');
    try {
      await onCancel(cancelTarget, cancelReason.trim());
      setCancelTarget(null);
      setCancelReason('');
      setView(null);
    } catch (error) {
      setActionError(error.message || 'Unable to cancel reservation.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <div className="page-intro">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> BOOKING CONTROL</div>
          <h1>Reservations</h1>
          <p>Track confirmed bookings, rejected requests, and in-person payments.</p>
        </div>
        <span className="date-chip">
          <Ticket size={17} />
          {hasLoadError ? 'Unavailable' : `${reservations.length} bookings`}
        </span>
      </div>

      {hasLoadError && (
        <section className="api-error-panel" role="alert">
          <div className="api-error-text">
            <AlertCircle size={20} />
            <div>
              <strong>Unable to load reservations</strong>
              <p>Booking records could not be retrieved right now. Please try again.</p>
            </div>
          </div>
          {onRetry && (
            <button type="button" className="outline-button" onClick={onRetry}>
              <RefreshCw size={15} /> Retry
            </button>
          )}
        </section>
      )}

      <div className="reservation-kpis" aria-label="Reservation statistics">
        <div><span><Ticket size={17} /> All bookings</span><strong>{hasLoadError ? '—' : counts.ALL}</strong></div>
        <div><span><ShieldCheck size={17} /> Confirmed</span><strong>{hasLoadError ? '—' : counts.CONFIRMED}</strong></div>
        <div><span><Wallet size={17} /> Paid</span><strong>{hasLoadError ? '—' : counts.PAID}</strong></div>
        <div><span><Ban size={17} /> Cancelled</span><strong>{hasLoadError ? '—' : counts.CANCELLED}</strong></div>
      </div>

      <div className="reservation-toolbar">
        <div className="filter-tabs" role="group" aria-label="Filter booking status">
          {TABS.map(([key, label]) => (
            <button
              key={key}
              type="button"
              className={filter === key ? 'selected' : ''}
              disabled={hasLoadError}
              onClick={() => setFilter(key)}
            >
              {label} <span>{hasLoadError ? '—' : counts[key]}</span>
            </button>
          ))}
        </div>

        <div className="reservation-toolbar-actions">
          <label className="sr-only" htmlFor="booking-showtime">Showtime filter</label>
          <select
            id="booking-showtime"
            className="reservation-select"
            value={selectedShowtime}
            disabled={hasLoadError}
            onChange={(e) => setSelectedShowtime(e.target.value)}
          >
            <option value="ALL">All showtimes</option>
            {showtimeIds.map((id) => {
              const st = showtimeLookup.get(String(id));
              return (
                <option key={id} value={String(id)}>
                  {st ? `#${id} · ${st.title} (${niceDate(st.showDate)} ${shortTime(st.showTime)})` : `Showtime #${id}`}
                </option>
              );
            })}
          </select>

          <label className="sr-only" htmlFor="booking-sort">Sort reservations</label>
          <select
            id="booking-sort"
            className="reservation-select"
            value={sort}
            disabled={hasLoadError}
            onChange={(e) => setSort(e.target.value)}
          >
            <option value="recent">Newest first</option>
            <option value="amount">Highest amount</option>
            <option value="name">Customer name</option>
          </select>

          <button
            type="button"
            className="outline-button reservation-export"
            onClick={() => exportCsv(filtered)}
            disabled={hasLoadError || filtered.length === 0}
            title="Download filtered reservations as CSV."
          >
            <Download size={16} /> Export CSV
          </button>
        </div>
      </div>

      <section className="panel full-panel">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">TRANSACTIONS</div>
            <h2>Booking history</h2>
            <p>
              {hasLoadError
                ? 'Could not load booking history'
                : `${filtered.length} bookings match the current filters`}
            </p>
          </div>
        </div>

        {!hasLoadError && filtered.length ? (
          <div className="table-scroll">
            <table className="simple-table responsive-table">
              <thead>
                <tr>
                  <th>Customer / ID</th>
                  <th>Movie</th>
                  <th>Showtime</th>
                  <th>Seats</th>
                  <th>Amount</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((r) => (
                  <ReservationRow
                    key={r.id ?? r.reservationId}
                    r={r}
                    canPay
                    paying={String(payingReservationId || '') === String(r.id ?? r.reservationId)}
                    onView={setView}
                    onPay={(item) => { setActionError(''); setConfirm(item); }}
                    onCancel={onCancel
                      ? (item) => { setActionError(''); setCancelReason(''); setCancelTarget(item); }
                      : undefined}
                  />
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <EmptyState
            title={hasLoadError ? 'Reservations unavailable' : 'No matching reservations'}
            icon={Search}
            message={hasLoadError
              ? 'Use Retry above once the server is available.'
              : 'Try a different filter or use the search bar in the header.'}
          />
        )}
      </section>

      <div className="inline-info">
        <AlertCircle size={19} />
        <div style={{ flex: 1 }}>
          <strong>Payments are recorded at the cinema</strong>
          <span>
            Confirm bookings here and mark them as paid only after receiving the customer&apos;s payment.
            Only unpaid CONFIRMED reservations can be cancelled to release seats.
          </span>
          {archivedReservations.length > 0 && (
            <div className="archive-history-bar">
              <button
                type="button"
                className="outline-button"
                onClick={() => setShowArchiveModal(true)}
              >
                <Archive size={15} /> View archived payment history ({archivedReservations.length})
              </button>
            </div>
          )}
        </div>
      </div>

      {view && (
        <Modal
          title="Reservation details"
          subtitle="Manager view · read-only"
          onClose={() => setView(null)}
        >
          <div className="reservation-modal-body">
            <div className="reservation-detail-head">
              <span>Booking status</span>
              <Badge status={view.status}>{view.status}</Badge>
            </div>
            <dl className="reservation-dl">
              <div>
                <dt>Reservation ID</dt>
                <dd className="reservation-id">{view.reservationId ?? view.id ?? '—'}</dd>
              </div>
              <div><dt>Customer</dt><dd>{view.customerName || '—'}</dd></div>
              <div><dt>Customer ID</dt><dd>{view.customerId ?? '—'}</dd></div>
              <div><dt>Movie</dt><dd>{view.movieTitle ?? view.title ?? '—'}</dd></div>
              <div><dt>Showtime</dt><dd>#{view.showtimeId ?? '—'}</dd></div>
              <div>
                <dt>Seats</dt>
                <dd>
                  {Array.isArray(view.seatNumbers)
                    ? (view.seatNumbers.length ? view.seatNumbers.join(', ') : 'None')
                    : 'Unavailable'}
                </dd>
              </div>
              <div><dt>Amount</dt><dd>{money(view.totalAmount)}</dd></div>
              <div><dt>Created (Colombo)</dt><dd>{niceDateTime(view.createdAt)}</dd></div>
              {view.cancelledAt && <div><dt>Cancelled (Colombo)</dt><dd>{niceDateTime(view.cancelledAt)}</dd></div>}
              {view.reason && <div><dt>{view.status === 'CANCELLED' ? 'Cancellation reason' : 'Rejection reason'}</dt><dd>{view.reason}</dd></div>}
            </dl>
            <div className="modal-actions">
              <button type="button" className="outline-button" onClick={() => setView(null)}>
                Close
              </button>
              {view.status === 'CONFIRMED' && onCancel && (
                <button
                  type="button"
                  className="outline-button danger-outline"
                  onClick={() => { setActionError(''); setCancelReason(''); setCancelTarget(view); setView(null); }}
                >
                  Cancel booking
                </button>
              )}
              {view.status === 'CONFIRMED' && (
                <button
                  type="button"
                  className="button button-primary"
                  onClick={() => { setActionError(''); setConfirm(view); setView(null); }}
                >
                  Mark paid
                </button>
              )}
            </div>
          </div>
        </Modal>
      )}

      {confirm && (
        <Modal
          title="Confirm payment"
          subtitle="A manager-only action"
          onClose={() => !saving && setConfirm(null)}
        >
          <div className="reservation-modal-body">
            <div className="reservation-confirm-icon"><Wallet size={24} /></div>
            <h3>Has the customer actually paid?</h3>
            <p>
              You are about to mark booking{' '}
              <strong>{String(confirm.reservationId ?? confirm.id)}</strong> as PAID.
              Seats remain allocated to this reservation.
            </p>
            <div className="payment-highlight">
              <span>Amount received</span>
              <strong>{money(confirm.totalAmount)}</strong>
            </div>
            {actionError && (
              <div className="reservation-action-error" role="alert">{actionError}</div>
            )}
            <div className="modal-actions">
              <button
                type="button"
                className="outline-button"
                onClick={() => setConfirm(null)}
                disabled={saving}
              >
                Cancel
              </button>
              <button
                className="button button-primary"
                type="button"
                disabled={saving}
                onClick={confirmPayment}
              >
                {saving ? 'Saving…' : 'Yes, payment received'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {cancelTarget && (
        <Modal
          title="Cancel unpaid reservation?"
          subtitle="Releases reserved seats for new bookings"
          onClose={() => !saving && setCancelTarget(null)}
        >
          <form className="modal-form" onSubmit={confirmCancellation}>
            <p>
              Cancelling booking{' '}
              <strong>{String(cancelTarget.reservationId ?? cancelTarget.id)}</strong>{' '}
              changes its status to CANCELLED and releases seats{' '}
              <strong>{Array.isArray(cancelTarget.seatNumbers) ? cancelTarget.seatNumbers.join(', ') : '—'}</strong>.
              Original amount ({money(cancelTarget.totalAmount)}) and seat history are preserved.
            </p>
            {actionError && (
              <div className="reservation-action-error" role="alert">{actionError}</div>
            )}
            <label>
              Cancellation reason (optional)
              <input
                maxLength={200}
                placeholder="e.g. Customer requested cancellation"
                value={cancelReason}
                onChange={(e) => setCancelReason(e.target.value)}
              />
            </label>
            <div className="modal-actions">
              <button
                type="button"
                className="outline-button"
                onClick={() => setCancelTarget(null)}
                disabled={saving}
              >
                Keep booking
              </button>
              <button type="submit" className="button button-danger" disabled={saving}>
                {saving ? 'Cancelling…' : 'Yes, cancel booking'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {showArchiveModal && (
        <Modal
          title="Archived payment & booking history"
          subtitle="Preserved from permanently deleted/purged showtimes"
          onClose={() => setShowArchiveModal(false)}
        >
          <div className="reservation-modal-body">
            <div className="table-scroll">
              <table className="simple-table compact">
                <thead>
                  <tr>
                    <th>Customer</th>
                    <th>Movie</th>
                    <th>Seats</th>
                    <th>Amount</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {archivedReservations.map((item) => (
                    <tr key={item.reservationId}>
                      <td>{item.customerName || 'Guest'}</td>
                      <td>{item.movieTitle}</td>
                      <td>{item.seatNumbers || '—'}</td>
                      <td className="td-price">{money(item.totalAmount)}</td>
                      <td><Badge status={item.status}>{item.status}</Badge></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="modal-actions">
              <button type="button" className="outline-button" onClick={() => setShowArchiveModal(false)}>
                Close
              </button>
            </div>
          </div>
        </Modal>
      )}
    </>
  );
}
