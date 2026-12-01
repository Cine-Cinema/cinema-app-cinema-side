/**
 * READ-ONLY seating inventory overview for cinema managers.
 *
 * Displays the hall grid generated automatically from totalSeats and seatsPerRow,
 * using authoritative reservedSeats returned by GET /api/showtimes/{id}/seats.
 * Managers never click-to-reserve seats here; customer seat selection belongs on the Fan side.
 *
 * Edge cases handled:
 *   - Missing/unrecognized seat response -> warning (never marks unknown seats green)
 *   - Zero or invalid capacity -> clear invalid-capacity message
 *   - Partial last rows -> cleanly aligned row-by-row layout
 *   - Very large seat maps (>300 seats) -> row-level pagination to avoid freezing the browser
 */
import React, { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router';
import {
  Armchair, Info, MonitorPlay, ChevronDown, RefreshCw, ChevronLeft, ChevronRight
} from 'lucide-react';
import { Badge, EmptyState } from '../components/UI';
import { money, niceDate, shortTime } from '../lib/api';

const MAX_UNPAGED_SEATS = 300;

export default function Seats({
  showtimes = [],
  movies = [],
  query = '',
  onRefreshSeats,
}) {
  const [params, setParams] = useSearchParams();
  const [refreshingOne, setRefreshingOne] = useState(false);
  const [rowPage, setRowPage] = useState(0);

  const filteredShowtimes = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return showtimes;
    return showtimes.filter((x) =>
      `${x.title || ''} ${x.showDate || ''} ${x.showTime || ''} ${x.showtimeId || ''}`
        .toLowerCase()
        .includes(q)
    );
  }, [showtimes, query]);

  const selectedParam = params.get('showtime');
  const s = filteredShowtimes.find((x) => String(x.showtimeId || x.id) === selectedParam) ||
    showtimes.find((x) => String(x.showtimeId || x.id) === selectedParam) ||
    filteredShowtimes[0] ||
    showtimes[0];

  const count = Number(s?.totalSeats);
  const columns = Number(s?.seatsPerRow);
  const validCapacity = Number.isInteger(count) && count > 0 && Number.isInteger(columns) && columns > 0;
  const booked = useMemo(() => new Set((s?.reservedSeats || []).map(Number)), [s]);

  useEffect(() => {
    setRowPage(0);
  }, [s?.showtimeId]);

  const rowsPerPage = validCapacity
    ? Math.max(1, Math.floor(MAX_UNPAGED_SEATS / Math.min(columns, 50)))
    : 20;
  const totalRows = validCapacity ? Math.ceil(count / columns) : 0;
  const totalPages = validCapacity && count > MAX_UNPAGED_SEATS
    ? Math.ceil(totalRows / rowsPerPage)
    : 1;
  const safePage = Math.min(rowPage, Math.max(0, totalPages - 1));
  const startRow = safePage * rowsPerPage;
  const endRow = totalPages > 1 ? Math.min(totalRows, startRow + rowsPerPage) : totalRows;

  const visibleRows = useMemo(() => {
    if (!validCapacity) return [];
    const list = [];
    for (let r = startRow; r < endRow; r += 1) {
      const rowSeats = [];
      for (let c = 0; c < columns; c += 1) {
        const seatNumber = r * columns + c + 1;
        if (seatNumber <= count) {
          rowSeats.push(seatNumber);
        }
      }
      list.push({ rowIndex: r + 1, seats: rowSeats });
    }
    return list;
  }, [validCapacity, startRow, endRow, columns, count]);

  const available = validCapacity ? Math.max(0, count - booked.size) : 0;

  async function handleRefresh() {
    if (!s || !onRefreshSeats || refreshingOne) return;
    setRefreshingOne(true);
    try {
      await onRefreshSeats(s.showtimeId);
    } finally {
      setRefreshingOne(false);
    }
  }

  return (
    <>
      <div className="page-intro">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> SEAT INVENTORY</div>
          <h1>Seating overview</h1>
          <p>Read-only visual layout of your single cinema hall.</p>
        </div>
        <span className="readonly-pill"><Armchair size={16} /> Read-only manager view</span>
      </div>

      <div className="seats-workspace">
        <div className="panel seat-map-panel">
          <div className="panel-heading">
            <div>
              <div className="eyebrow">YOUR AUDITORIUM</div>
              <h2>
                Screen 01 <span className="screen-type">Standard</span>
                {s && (
                  <span className="seat-status-inline">
                    <Badge status={s.active ? 'active' : 'inactive'}>
                      {s.active ? 'Active' : 'Inactive'}
                    </Badge>
                  </span>
                )}
              </h2>
              <p>Seats are generated from your configured capacity and seats per row.</p>
            </div>
            {s && onRefreshSeats && (
              <button
                type="button"
                className="outline-button seat-refresh-btn"
                onClick={handleRefresh}
                disabled={refreshingOne}
              >
                <RefreshCw size={15} className={refreshingOne ? 'spin' : ''} />
                {refreshingOne ? 'Refreshing…' : 'Refresh seats'}
              </button>
            )}
          </div>

          <div className="screen-curtain">
            <div className="screen-line" />
            <span><MonitorPlay size={15} /> SCREEN THIS WAY</span>
          </div>

          {!s ? (
            <EmptyState
              title="No showtimes yet"
              message="Schedule a showtime first to inspect its seat map."
              icon={Armchair}
            />
          ) : !validCapacity ? (
            <div className="seat-data-warning" role="alert">
              <Info size={25} />
              <h3>Invalid or zero hall capacity</h3>
              <p>
                Showtime #{s.showtimeId} reports totalSeats={String(s.totalSeats)} and
                seatsPerRow={String(s.seatsPerRow)}. Both must be positive integers.
              </p>
            </div>
          ) : !Array.isArray(s.reservedSeats) ? (
            <div className="seat-data-warning" role="alert">
              <Info size={25} />
              <h3>Exact seat availability is currently unavailable</h3>
              <p>
                Reserved seat data could not be confirmed for this screening.
                Try refreshing seats; unknown seats are never displayed as available.
              </p>
            </div>
          ) : (
            <div className="seat-map">
              {totalPages > 1 && (
                <div className="seat-pagination" role="navigation" aria-label="Seat map row pages">
                  <span>
                    Large hall ({count} seats): showing rows {startRow + 1}–{endRow} of {totalRows}
                  </span>
                  <div className="seat-pagination-controls">
                    <button
                      type="button"
                      className="outline-button"
                      disabled={safePage === 0}
                      onClick={() => setRowPage((p) => Math.max(0, p - 1))}
                    >
                      <ChevronLeft size={15} /> Prev
                    </button>
                    <button
                      type="button"
                      className="outline-button"
                      disabled={safePage >= totalPages - 1}
                      onClick={() => setRowPage((p) => Math.min(totalPages - 1, p + 1))}
                    >
                      Next <ChevronRight size={15} />
                    </button>
                  </div>
                </div>
              )}

              <div
                className="seat-grid-scroll"
                role="region"
                aria-label="Seat layout, scroll sideways to view all seats"
                tabIndex={0}
              >
                <div className="seat-rows-container">
                  {visibleRows.map((row) => (
                    <div className="seat-row-line" key={row.rowIndex}>
                      <span className="seat-row-label" aria-hidden="true">R{row.rowIndex}</span>
                      <div className="seat-grid" style={{ '--cols': columns }}>
                        {row.seats.map((number) => {
                          const isReserved = booked.has(number);
                          return (
                            <div
                              key={number}
                              className={`seat ${isReserved ? 'reserved' : 'open'}`}
                              title={`Row ${row.rowIndex}, Seat ${number} • ${isReserved ? 'Reserved' : 'Available'}`}
                              aria-label={`Row ${row.rowIndex}, Seat ${number}, ${isReserved ? 'reserved' : 'available'}`}
                            >
                              <span>{number}</span>
                            </div>
                          );
                        })}
                      </div>
                    </div>
                  ))}
                </div>
              </div>

              <p className="seat-swipe-hint">Swipe sideways to see every seat →</p>
              <div className="seat-legend">
                <span><i className="seat-demo open" /> Available (open)</span>
                <span><i className="seat-demo reserved" /> Reserved (occupied)</span>
                <span><i className="seat-demo none" /> Read-only (no click)</span>
              </div>
            </div>
          )}
        </div>

        <aside className="seat-side">
          <div className="panel seat-settings">
            <div className="eyebrow">SHOWTIME DETAILS</div>
            <h2>Choose a screening</h2>
            <label className="select-wrap">
              <select
                aria-label="Select showtime"
                value={String(s?.showtimeId || s?.id || '')}
                onChange={(e) => setParams({ showtime: e.target.value })}
              >
                {filteredShowtimes.map((x) => (
                  <option key={x.showtimeId || x.id} value={x.showtimeId || x.id}>
                    #{x.showtimeId} · {x.title} · {niceDate(x.showDate)} {shortTime(x.showTime)}
                  </option>
                ))}
              </select>
              <ChevronDown size={17} />
            </label>

            {s && (
              <>
                <div className="seat-summary">
                  <div>
                    <span>Movie</span>
                    <strong>
                      {s.title || movies.find((m) => String(m.id) === String(s.movieId))?.title}
                    </strong>
                  </div>
                  <div>
                    <span>Date &amp; time</span>
                    <strong>{niceDate(s.showDate)} · {shortTime(s.showTime)}</strong>
                  </div>
                  <div>
                    <span>Ticket price</span>
                    <strong>{money(s.price)}</strong>
                  </div>
                  <div>
                    <span>Layout</span>
                    <strong>
                      {validCapacity ? `${s.seatsPerRow} seats per row (${totalRows} rows)` : 'Invalid layout'}
                    </strong>
                  </div>
                  <div>
                    <span>Booking readiness</span>
                    <strong>
                      {s.bookable
                        ? 'Bookable (Open to customers)'
                        : !s.active
                          ? 'Manually inactive'
                          : s.movieArchived
                            ? 'Movie archived (booking closed)'
                            : s.lifecycleStatus === 'IN_PROGRESS'
                              ? 'In progress (booking closed)'
                              : s.lifecycleStatus === 'COMPLETED'
                                ? 'Completed (booking closed)'
                                : 'Booking closed'}
                    </strong>
                  </div>
                </div>

                <div className="seat-stats">
                  <div><strong>{validCapacity ? count : '—'}</strong><span>Total seats</span></div>
                  <div>
                    <strong>{validCapacity && Array.isArray(s.reservedSeats) ? available : '—'}</strong>
                    <span>Available</span>
                  </div>
                  <div>
                    <strong>{Array.isArray(s.reservedSeats) ? booked.size : '—'}</strong>
                    <span>Reserved</span>
                  </div>
                </div>
              </>
            )}
          </div>

          <div className="seat-help">
            <div className="help-badge"><Info size={19} /></div>
            <strong>Availability is authoritative</strong>
            <p>
              Every booking is validated atomically on the server.
              Customers select seats in the customer app; this manager view is intentionally read-only.
            </p>
          </div>
        </aside>
      </div>
    </>
  );
}
