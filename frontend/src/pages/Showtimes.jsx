/**
 * Single-screen screening schedule management.
 * Supports filtering by date, movie, and search text; creating/editing showtimes;
 * and toggling active status via PATCH /api/showtimes/{id}/status.
 *
 * The backend enforces single-hall overlap checks, Asia/Colombo future-time rules,
 * and schedule/price/row-layout locks once tickets have been reserved.
 */
import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router';
import {
  CalendarDays, Plus, Info, Pencil, Power, Armchair, RotateCcw
} from 'lucide-react';
import { Badge, ConfirmModal, EmptyState, Modal } from '../components/UI';
import { money, niceDate, shortTime, showtimePayload } from '../lib/api';

const makeBlank = () => ({
  movieId: '',
  showDate: '',
  showTime: '10:00',
  price: 1500,
  totalSeats: 60,
  seatsPerRow: 10,
});

export default function Showtimes({
  showtimes,
  movies,
  query,
  onSave,
  onToggle,
  notice,
}) {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();

  const [dateFilter, setDateFilter] = useState('');
  const [movieFilter, setMovieFilter] = useState('ALL');

  const [modal, setModal] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(makeBlank);
  const [formError, setFormError] = useState('');
  const [busy, setBusy] = useState(false);

  const [toggleTarget, setToggleTarget] = useState(null);
  const [toggleError, setToggleError] = useState('');

  const sorted = useMemo(() => {
    const q = query.trim().toLowerCase();
    return [...showtimes]
      .filter((s) => {
        const matchesQuery = !q ||
          `${s.title} ${s.showDate} ${s.showTime} ${s.showtimeId}`.toLowerCase().includes(q);
        const matchesDate = !dateFilter || String(s.showDate).slice(0, 10) === dateFilter;
        const matchesMovie = movieFilter === 'ALL' || String(s.movieId) === movieFilter;
        return matchesQuery && matchesDate && matchesMovie;
      })
      .sort((a, b) => `${a.showDate} ${a.showTime}`.localeCompare(`${b.showDate} ${b.showTime}`));
  }, [showtimes, query, dateFilter, movieFilter]);

  useEffect(() => {
    if (searchParams.get('new') === '1') {
      openCreate();
      const next = new URLSearchParams(searchParams);
      next.delete('new');
      setSearchParams(next, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  function openCreate() {
    setEditing(null);
    setForm(makeBlank());
    setFormError('');
    setModal(true);
  }

  function openEdit(s) {
    setEditing(s);
    setForm({
      movieId: String(s.movieId ?? ''),
      showDate: s.showDate || '',
      showTime: shortTime(s.showTime) === '—' ? '10:00' : shortTime(s.showTime),
      price: s.price ?? 1500,
      totalSeats: s.totalSeats ?? 60,
      seatsPerRow: s.seatsPerRow ?? 10,
    });
    setFormError('');
    setModal(true);
  }

  async function save(event) {
    event.preventDefault();
    setFormError('');
    try {
      showtimePayload(form);
    } catch (error) {
      setFormError(error.message);
      return;
    }

    setBusy(true);
    try {
      await onSave(form, editing);
      setModal(false);
    } catch (error) {
      setFormError(error.message || 'Unable to save showtime.');
      notice(error.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  async function confirmStatusChange() {
    if (!toggleTarget || busy) return;
    setBusy(true);
    setToggleError('');
    try {
      await onToggle(toggleTarget);
      setToggleTarget(null);
    } catch (error) {
      setToggleError(error.message || 'Unable to change showtime status.');
      notice(error.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  const editingHasCommittedSeats = Array.isArray(editing?.reservedSeats) &&
    editing.reservedSeats.length > 0;
  const highestReservedSeat = editingHasCommittedSeats
    ? Math.max(...editing.reservedSeats)
    : 0;
  const filtersActive = Boolean(dateFilter || movieFilter !== 'ALL');

  return (
    <>
      <div className="page-intro">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> SCREENING CALENDAR</div>
          <h1>Showtimes</h1>
          <p>Plan screenings for your cinema&apos;s single hall without time overlaps.</p>
        </div>
        <button type="button" className="button button-primary" onClick={openCreate}>
          <Plus size={18} /> New showtime
        </button>
      </div>

      <div className="inline-info">
        <CalendarDays size={19} />
        <div>
          <strong>One screen, no overlaps</strong>
          <span>
            Single-hall scheduling validates future times (Asia/Colombo), prevents overlapping intervals,
            and protects schedule, price, and row layout once tickets are confirmed.
          </span>
        </div>
      </div>

      <div className="showtime-filters">
        <label className="filter-control">
          <span>Filter by date</span>
          <input
            type="date"
            aria-label="Filter showtimes by date"
            value={dateFilter}
            onChange={(e) => setDateFilter(e.target.value)}
          />
        </label>
        <label className="filter-control">
          <span>Filter by movie</span>
          <select
            aria-label="Filter showtimes by movie"
            value={movieFilter}
            onChange={(e) => setMovieFilter(e.target.value)}
          >
            <option value="ALL">All movies</option>
            {movies.map((movie) => (
              <option key={movie.id} value={String(movie.id)}>{movie.title}</option>
            ))}
          </select>
        </label>
        {filtersActive && (
          <button
            type="button"
            className="outline-button filter-reset"
            onClick={() => { setDateFilter(''); setMovieFilter('ALL'); }}
          >
            <RotateCcw size={15} /> Reset filters
          </button>
        )}
      </div>

      <div className="panel full-panel">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">ALL SCREENINGS</div>
            <h2>Screening schedule</h2>
            <p>{sorted.length} showtime{sorted.length === 1 ? '' : 's'}</p>
          </div>
        </div>

        {sorted.length ? (
          <div className="table-scroll">
            <table className="simple-table responsive-table">
              <thead>
                <tr>
                  <th>Movie</th>
                  <th>Date</th>
                  <th>Time window</th>
                  <th>Ticket price</th>
                  <th>Availability</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {sorted.map((s) => {
                  const pct = s.totalSeats && s.availableSeats != null
                    ? Math.max(0, Math.min(100, (100 * s.availableSeats) / s.totalSeats))
                    : 0;
                  const crossesMidnight = s.endDate && s.showDate && s.endDate !== s.showDate;
                  return (
                    <tr key={s.showtimeId}>
                      <td data-label="Movie">
                        <strong className="table-strong">{s.title}</strong>
                        <div className="table-sub">Showtime #{s.showtimeId}</div>
                      </td>
                      <td data-label="Date">{niceDate(s.showDate)}</td>
                      <td data-label="Time window">
                        {shortTime(s.showTime)}
                        {s.endTime ? ` – ${shortTime(s.endTime)}` : ''}
                        {crossesMidnight ? ' (+1d)' : ''}
                      </td>
                      <td data-label="Ticket price" className="td-price">{money(s.price)}</td>
                      <td data-label="Availability">
                        <div className="available">
                          <span className="capacity-mini"><i style={{ width: `${pct}%` }} /></span>
                          <span>
                            {s.availableSeats == null ? 'Unknown' : `${s.availableSeats}/${s.totalSeats}`}
                          </span>
                        </div>
                      </td>
                      <td data-label="Status">
                        <Badge status={s.active ? 'active' : 'inactive'}>
                          {s.active ? 'Active' : 'Inactive'}
                        </Badge>
                      </td>
                      <td data-label="Actions">
                        <div className="showtime-row-actions">
                          <button
                            type="button"
                            className="icon-button"
                            title="Edit showtime"
                            aria-label={`Edit showtime ${s.showtimeId}`}
                            onClick={() => openEdit(s)}
                            disabled={busy}
                          >
                            <Pencil size={17} />
                          </button>
                          <button
                            type="button"
                            className="icon-button"
                            title={s.active ? 'Deactivate showtime' : 'Activate showtime'}
                            aria-label={`${s.active ? 'Deactivate' : 'Activate'} showtime ${s.showtimeId}`}
                            onClick={() => { setToggleError(''); setToggleTarget(s); }}
                            disabled={busy}
                          >
                            <Power size={17} />
                          </button>
                          <button
                            type="button"
                            className="icon-button"
                            title="View reserved seats"
                            aria-label={`View seats for showtime ${s.showtimeId}`}
                            onClick={() => navigate(`/seats?showtime=${s.showtimeId}`)}
                          >
                            <Armchair size={17} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ) : (
          <EmptyState
            title="No showtimes found"
            message={filtersActive
              ? 'No screenings match the selected date or movie filters.'
              : 'Schedule your first showtime to publish it to the catalog.'}
            icon={CalendarDays}
          />
        )}
      </div>

      {modal && (
        <Modal
          title={editing ? 'Edit screening' : 'Schedule a screening'}
          subtitle="Timing, overlap, and seating rules are verified automatically."
          onClose={() => !busy && setModal(false)}
        >
          <form className="modal-form" onSubmit={save}>
            {formError && (
              <div className="reservation-action-error" role="alert">{formError}</div>
            )}
            {editingHasCommittedSeats && (
              <div className="form-note form-note-warn">
                <Info size={17} />
                <span>
                  Tickets are already reserved (highest seat #{highestReservedSeat}).
                  Movie, date, time, price, and seats per row are locked; total seats must stay at least {highestReservedSeat}.
                </span>
              </div>
            )}

            <label>
              Movie <span>*</span>
              <select
                required
                value={form.movieId}
                onChange={(e) => setForm({ ...form, movieId: e.target.value })}
              >
                <option value="">Choose a movie</option>
                {movies.map((movie) => (
                  <option value={movie.id} key={movie.id}>{movie.title}</option>
                ))}
              </select>
            </label>

            <div className="form-grid">
              <label>
                Show date <span>*</span>
                <input
                  required
                  type="date"
                  value={form.showDate}
                  onChange={(e) => setForm({ ...form, showDate: e.target.value })}
                />
              </label>
              <label>
                Start time (Asia/Colombo) <span>*</span>
                <input
                  required
                  type="time"
                  value={form.showTime}
                  onChange={(e) => setForm({ ...form, showTime: e.target.value })}
                />
              </label>
            </div>

            <div className="form-grid">
              <label>
                Ticket price (Rs.) <span>*</span>
                <input
                  type="number"
                  min="0.01"
                  max="99999999.99"
                  step="0.01"
                  required
                  value={form.price}
                  onChange={(e) => setForm({ ...form, price: e.target.value })}
                />
              </label>
              <label>
                Total seats <span>*</span>
                <input
                  type="number"
                  min={Math.max(1, highestReservedSeat)}
                  step="1"
                  required
                  value={form.totalSeats}
                  onChange={(e) => setForm({ ...form, totalSeats: e.target.value })}
                />
              </label>
            </div>

            <label>
              Seats per row <span>*</span>
              <input
                type="number"
                min="1"
                step="1"
                required
                value={form.seatsPerRow}
                onChange={(e) => setForm({ ...form, seatsPerRow: e.target.value })}
              />
            </label>

            <div className="form-note">
              <Info size={17} />
              Seat arrangement is generated automatically. Managers cannot book seats here.
            </div>

            <div className="modal-actions">
              <button
                type="button"
                className="outline-button"
                disabled={busy}
                onClick={() => setModal(false)}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="button button-primary"
                disabled={busy || movies.length === 0}
              >
                {busy ? 'Saving…' : editing ? 'Update showtime' : 'Create showtime'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {toggleTarget && (
        <ConfirmModal
          title={toggleTarget.active ? 'Deactivate showtime?' : 'Activate showtime?'}
          subtitle={`${toggleTarget.title} · ${niceDate(toggleTarget.showDate)} ${shortTime(toggleTarget.showTime)}`}
          message={toggleTarget.active
            ? 'New customer reservations will be blocked while this screening is inactive.'
            : 'Re-enables customer bookings for this screening (past showtimes cannot be reactivated).'}
          confirmLabel={toggleTarget.active ? 'Deactivate' : 'Activate'}
          danger={toggleTarget.active}
          busy={busy}
          error={toggleError}
          onConfirm={confirmStatusChange}
          onCancel={() => setToggleTarget(null)}
        />
      )}
    </>
  );
}
