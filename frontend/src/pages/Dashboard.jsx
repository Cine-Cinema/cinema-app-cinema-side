/**
 * Dashboard overview for the single cinema hall.
 * Metrics and summaries are derived strictly from committed backend responses.
 * When reservation loading fails, unavailable totals render as "—" rather than 0.
 */
import React, { useMemo } from 'react';
import { useNavigate } from 'react-router';
import {
  ArrowRight, ArrowUpRight, CalendarDays, ChevronRight, Clock3,
  Film, Plus, Sparkles, Ticket, Wallet, Activity
} from 'lucide-react';
import { Badge, Metric } from '../components/UI';
import {
  isUpcomingShowtime, money, niceDate, niceDateParts, shortTime, todayInColombo
} from '../lib/api';

export default function Dashboard({
  movies = [],
  showtimes = [],
  reservations = [],
  reservationsAvailable = true,
  query = '',
}) {
  const navigate = useNavigate();
  const normalizedQuery = query.trim().toLowerCase();

  // Only aggregate showtimes whose seat availability was confirmed by the backend.
  const knownShowtimes = useMemo(
    () => showtimes.filter((s) => s.totalSeats != null &&
      (Array.isArray(s.reservedSeats) || s.availableSeats != null)),
    [showtimes]
  );

  const totalSeats = knownShowtimes.reduce((sum, s) => sum + Number(s.totalSeats || 0), 0);
  const reserved = knownShowtimes.reduce(
    (sum, s) => sum + (Array.isArray(s.reservedSeats)
      ? s.reservedSeats.length
      : Math.max(0, Number(s.totalSeats) - Number(s.availableSeats))),
    0
  );
  const occupancy = totalSeats ? Math.round((100 * reserved) / totalSeats) : null;
  const incompleteSeatData = knownShowtimes.length !== showtimes.length;

  const paidBookings = reservations.filter((r) => String(r.status).toUpperCase() === 'PAID');
  const confirmedBookings = reservations.filter((r) => String(r.status).toUpperCase() === 'CONFIRMED');
  const paidRevenue = paidBookings.reduce((sum, r) => sum + Number(r.totalAmount || 0), 0);

  // Upcoming screenings are evaluated against backend lifecycleStatus or Asia/Colombo wall-clock time.
  const upcoming = useMemo(() => showtimes
    .filter((s) => (s.lifecycleStatus ? s.lifecycleStatus === 'UPCOMING' : isUpcomingShowtime(s.showDate, s.showTime)))
    .filter((s) => !normalizedQuery ||
      `${s.title || ''} ${s.showDate || ''} ${s.showTime || ''}`.toLowerCase().includes(normalizedQuery))
    .sort((a, b) => `${a.showDate}T${a.showTime}`.localeCompare(`${b.showDate}T${b.showTime}`))
    .slice(0, 4), [showtimes, normalizedQuery]);

  const latestReservations = useMemo(() => reservations
    .filter((r) => !normalizedQuery ||
      `${r.customerName || ''} ${r.movieTitle || ''} ${r.status || ''} ${r.reservationId || ''}`
        .toLowerCase()
        .includes(normalizedQuery))
    .slice(0, 4), [reservations, normalizedQuery]);

  const hour = Number(
    new Intl.DateTimeFormat('en-US', {
      timeZone: 'Asia/Colombo',
      hour: 'numeric',
      hour12: false,
    }).format(new Date())
  );
  const greeting = hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening';
  const todayFormatted = niceDate(todayInColombo());

  return (
    <>
      <div className="page-intro">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> YOUR CINEMA AT A GLANCE</div>
          <h1>{greeting}, Manager <span className="wave">✳</span></h1>
          <p>Here&apos;s what&apos;s happening at your cinema. Stay one step ahead.</p>
        </div>
        <span className="date-chip"><CalendarDays size={17} />{todayFormatted}</span>
      </div>

      <div className="hero-banner">
        <div className="hero-copy">
          <span className="hero-eyebrow"><Sparkles size={15} /> ONE PLACE FOR EVERYTHING</span>
          <h2>Make every show<br /><em>a great show.</em></h2>
          <p>
            Manage movies, showtimes, and reservations with confidence.
            Your cinema, beautifully organized.
          </p>
          <button type="button" className="button button-white" onClick={() => navigate('/showtimes')}>
            View showtimes <ArrowRight size={17} />
          </button>
        </div>
        <div className="hero-scene" aria-hidden="true">
          <div className="hero-orbit one" />
          <div className="hero-orbit two" />
          <div className="hero-ticket">
            <div className="ticket-card-head"><span>CINE CINEMA</span><Film size={20} /></div>
            <div className="ticket-film">TONIGHT&apos;S PREMIERE</div>
            <div className="ticket-title">LIGHTS.<br />CAMERA.<br />MAGIC.</div>
            <div className="ticket-line" />
            <div className="ticket-meta"><span>ROW A • SEAT 01</span><span>ADMIT ONE</span></div>
          </div>
          <div className="hero-floating">✦</div>
        </div>
      </div>

      <div className="metrics-grid">
        <Metric
          icon={Film}
          color="violet"
          eyebrow="Total movies"
          value={movies.length.toString().padStart(2, '0')}
          note="Movies in your catalog"
        />
        <Metric
          icon={CalendarDays}
          color="blue"
          eyebrow="Scheduled shows"
          value={showtimes.length.toString().padStart(2, '0')}
          note="Across your single screen"
        />
        <Metric
          icon={Ticket}
          color="orange"
          eyebrow="Reserved seats"
          value={incompleteSeatData && !knownShowtimes.length ? '—' : reserved}
          note={incompleteSeatData
            ? 'Some seat data unavailable'
            : `${occupancy == null ? '—' : `${occupancy}%`} overall occupancy`}
        />
        <Metric
          icon={Wallet}
          color="mint"
          eyebrow="Paid bookings"
          value={reservationsAvailable ? money(paidRevenue) : '—'}
          note={reservationsAvailable
            ? `${paidBookings.length} paid · ${confirmedBookings.length} awaiting payment`
            : 'Reservation data unavailable'}
        />
      </div>

      <div className="dashboard-grid">
        <div className="panel showtimes-panel">
          <div className="panel-heading">
            <div>
              <div className="eyebrow">PROGRAMMING</div>
              <h2>Upcoming screenings</h2>
              <p>Next scheduled showtimes in Asia/Colombo time</p>
            </div>
            <button type="button" className="text-button" onClick={() => navigate('/showtimes')}>
              View all <ArrowUpRight size={16} />
            </button>
          </div>
          <div className="screening-list">
            {upcoming.length ? upcoming.map((s) => {
              const dateParts = niceDateParts(s.showDate);
              const movieTitle = s.title ||
                movies.find((m) => String(m.id) === String(s.movieId))?.title ||
                'Movie';
              return (
                <button
                  type="button"
                  onClick={() => navigate(`/seats?showtime=${s.showtimeId}`)}
                  className="screening-row"
                  key={s.showtimeId || s.id}
                >
                  <span className="screening-date">
                    <b>{dateParts.day}</b>
                    <small>{dateParts.month}</small>
                  </span>
                  <span className="screening-details">
                    <strong>{movieTitle}</strong>
                    <span>
                      <Clock3 size={13} />
                      {shortTime(s.showTime)}
                      {s.endTime ? ` – ${shortTime(s.endTime)}` : ''} · {money(s.price)} per seat
                    </span>
                  </span>
                  <Badge status={s.active ? 'active' : 'inactive'}>
                    {s.active ? 'Active' : 'Inactive'}
                  </Badge>
                  <ChevronRight size={17} className="row-chevron" />
                </button>
              );
            }) : (
              <p className="placeholder-text">
                {normalizedQuery
                  ? 'No upcoming screenings match your search.'
                  : 'No upcoming showtimes scheduled yet.'}
              </p>
            )}
          </div>
        </div>

        <div className="panel occupancy-panel">
          <div className="panel-heading">
            <div>
              <div className="eyebrow">CAPACITY</div>
              <h2>Seat occupancy</h2>
              <p>Across scheduled screenings</p>
            </div>
            <span className="tiny-pill"><Activity size={14} /> Overview</span>
          </div>
          <div className="occupancy-center">
            <div className="donut" style={{ '--pct': `${occupancy ?? 0}%` }}>
              <div>
                <strong>{occupancy == null ? '—' : `${occupancy}%`}</strong>
                <span>{incompleteSeatData ? 'Partial data' : 'Occupied'}</span>
              </div>
            </div>
          </div>
          <div className="occupancy-legends">
            <div>
              <i className="legend-dot purple" /> Reserved seats
              <strong>{incompleteSeatData && !knownShowtimes.length ? '—' : reserved}</strong>
            </div>
            <div>
              <i className="legend-dot gray" /> Available seats
              <strong>
                {incompleteSeatData && !knownShowtimes.length ? '—' : Math.max(0, totalSeats - reserved)}
              </strong>
            </div>
          </div>
          <button type="button" className="outline-button full" onClick={() => navigate('/seats')}>
            Explore seating layout <ArrowRight size={16} />
          </button>
        </div>
      </div>

      <div className="dashboard-grid lower">
        <div className="panel">
          <div className="panel-heading">
            <div>
              <div className="eyebrow">ACTIVITY</div>
              <h2>Latest reservations</h2>
              <p>Recent booking activity</p>
            </div>
            <button type="button" className="text-button" onClick={() => navigate('/reservations')}>
              All bookings <ArrowUpRight size={16} />
            </button>
          </div>
          <div className="table-scroll">
            <table className="simple-table compact responsive-table">
              <thead>
                <tr>
                  <th>Customer</th>
                  <th>Movie</th>
                  <th>Status</th>
                  <th>Amount</th>
                </tr>
              </thead>
              <tbody>
                {latestReservations.map((r) => (
                  <tr key={r.id || r.reservationId}>
                    <td data-label="Customer">
                      <strong className="table-strong">{r.customerName || 'Guest'}</strong>
                    </td>
                    <td data-label="Movie">{r.movieTitle || `Showtime #${r.showtimeId}`}</td>
                    <td data-label="Status">
                      <Badge status={r.status}>
                        {String(r.status).toLowerCase().replace(/^./, (c) => c.toUpperCase())}
                      </Badge>
                    </td>
                    <td data-label="Amount" className="td-price">{money(r.totalAmount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!latestReservations.length && (
              <p className="placeholder-text">
                {reservationsAvailable
                  ? (normalizedQuery ? 'No bookings match your filter.' : 'No bookings yet.')
                  : 'Unable to load reservations right now.'}
              </p>
            )}
          </div>
        </div>

        <div className="panel quick-panel">
          <div className="panel-heading">
            <div>
              <div className="eyebrow">SHORTCUTS</div>
              <h2>Quick actions</h2>
              <p>Everything one click away</p>
            </div>
          </div>
          <button type="button" className="quick-action" onClick={() => navigate('/movies?new=1')}>
            <span className="quick-icon violet"><Plus size={20} /></span>
            <span><strong>Add a movie</strong><small>Grow your cinema catalog</small></span>
            <ArrowUpRight size={18} />
          </button>
          <button type="button" className="quick-action" onClick={() => navigate('/showtimes?new=1')}>
            <span className="quick-icon blue"><CalendarDays size={19} /></span>
            <span><strong>Schedule a show</strong><small>Plan your next screening</small></span>
            <ArrowUpRight size={18} />
          </button>
          <button type="button" className="quick-action" onClick={() => navigate('/reservations')}>
            <span className="quick-icon peach"><Ticket size={19} /></span>
            <span><strong>Manage bookings</strong><small>Review customer reservations</small></span>
            <ArrowUpRight size={18} />
          </button>
        </div>
      </div>
    </>
  );
}
