/**
 * Read-only Booking & Payment History page (/history).
 *
 * Clearly separates two authoritative backend data sources:
 *   1. Reservation History — settled/terminal records (PAID, CANCELLED, REJECTED) still in
 *      the active `reservation` table (GET /api/reservations). Unpaid CONFIRMED bookings remain
 *      on the active Reservations desk (/reservations).
 *   2. Archived Records — immutable snapshots preserved in `reservation_archive`
 *      (GET /api/reservations/archive) after eligible completed showtimes are deleted or
 *      archived movies are purged.
 *
 * No mutations (create, mark paid, cancel, edit, or delete) exist on this page.
 */
import React, { useMemo, useState } from 'react';
import { Link } from 'react-router';
import {
  AlertCircle, Archive, ArrowRight, Ban, CalendarDays, Download, Eye,
  History as HistoryIcon, Info, RefreshCw, Search, ShieldCheck, Wallet, XCircle
} from 'lucide-react';
import { Badge, EmptyState, Modal, Spinner } from '../components/UI';
import {
  downloadCsv,
  money,
  niceDate,
  niceDateTime,
  normalizeArchivedReservation,
  shortTime,
  toColomboIsoDate,
  toColomboTimestampMs,
  todayInColombo,
} from '../lib/api';

const HISTORICAL_STATUSES = new Set(['PAID', 'CANCELLED', 'REJECTED']);

const STATUS_OPTIONS = [
  ['ALL', 'All statuses'],
  ['PAID', 'Paid'],
  ['CANCELLED', 'Cancelled'],
  ['REJECTED', 'Rejected'],
];

const CURRENT_DATE_FIELDS = [
  ['createdAt', 'Creation date'],
  ['showDate', 'Showtime date'],
  ['cancelledAt', 'Cancellation date'],
];

const ARCHIVE_DATE_FIELDS = [
  ['archivedAt', 'Archive date'],
  ['showDate', 'Showtime date'],
  ['originalCreatedAt', 'Original creation date'],
  ['cancelledAt', 'Cancellation date'],
];

const SORT_OPTIONS = [
  ['newest', 'Newest first'],
  ['oldest', 'Oldest first'],
  ['amount_desc', 'Highest amount'],
  ['amount_asc', 'Lowest amount'],
];

/**
 * Normalizes a current reservation entry alongside showtime metadata for History display.
 */
function adaptCurrentRecord(reservation, showtimeLookup) {
  const showtime = showtimeLookup.get(String(reservation.showtimeId));
  const seats = Array.isArray(reservation.seatNumbers) ? reservation.seatNumbers : null;
  const movieTitle = reservation.movieTitle || reservation.title || showtime?.title || null;

  return {
    source: 'CURRENT',
    reservationId: reservation.reservationId ?? reservation.id ?? null,
    showtimeId: reservation.showtimeId ?? null,
    movieId: showtime?.movieId ?? null,
    movieTitle,
    showDate: showtime?.showDate ?? null,
    showTime: showtime?.showTime ?? null,
    customerId: reservation.customerId ?? null,
    customerName: reservation.customerName || null,
    seatNumbers: seats,
    seatNumbersRaw: seats ? seats.join(',') : '',
    totalAmount: reservation.totalAmount ?? null,
    status: String(reservation.status || 'UNKNOWN').toUpperCase(),
    reason: reservation.reason ?? null,
    originalCreatedAt: reservation.createdAt ?? null,
    cancelledAt: reservation.cancelledAt ?? null,
    archivedAt: null,
  };
}

/**
 * Formats seat lists cleanly without assuming seatNumbers is always an array.
 */
function formatSeatsDisplay(record) {
  if (Array.isArray(record.seatNumbers)) {
    if (record.seatNumbers.length === 0) {
      return record.status === 'REJECTED' ? 'None requested/allocated' : 'None';
    }
    return record.seatNumbers.join(', ');
  }
  if (typeof record.seatNumbersRaw === 'string' && record.seatNumbersRaw.trim()) {
    return record.seatNumbersRaw
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean)
      .join(', ');
  }
  return 'Not available';
}

function formatShowtimeSummary(record) {
  if (record.showDate && record.showTime) {
    return `${niceDate(record.showDate)} · ${shortTime(record.showTime)}`;
  }
  if (record.showDate) {
    return niceDate(record.showDate);
  }
  if (record.showtimeId != null) {
    return `Showtime #${record.showtimeId}`;
  }
  return 'Not available';
}

function matchesTextQuery(record, rawQuery) {
  const q = String(rawQuery || '').trim().toLowerCase();
  if (!q) return true;
  const haystack = [
    record.reservationId,
    record.customerName,
    record.movieTitle,
    record.showtimeId != null ? String(record.showtimeId) : '',
  ]
    .filter(Boolean)
    .join(' ')
    .toLowerCase();
  return haystack.includes(q);
}

/**
 * Pure filter and sort function exported for unit verification.
 */
export function filterAndSortHistoryRecords(
  records,
  {
    tab = 'current',
    statusFilter = 'ALL',
    search = '',
    globalQuery = '',
    dateField = tab === 'archived' ? 'archivedAt' : 'createdAt',
    dateValue = '',
    sort = 'newest',
  } = {}
) {
  const normalizedStatus = String(statusFilter || 'ALL').toUpperCase();
  const targetDate = String(dateValue || '').trim();

  return [...records]
    .filter((record) => {
      if (normalizedStatus !== 'ALL' && record.status !== normalizedStatus) {
        return false;
      }

      if (!matchesTextQuery(record, search) || !matchesTextQuery(record, globalQuery)) {
        return false;
      }

      if (targetDate) {
        const rawField = dateField === 'createdAt'
          ? (record.originalCreatedAt ?? record.createdAt)
          : record[dateField];
        const isoDay = toColomboIsoDate(rawField);
        if (isoDay !== targetDate) {
          return false;
        }
      }

      return true;
    })
    .sort((a, b) => {
      if (sort === 'amount_desc') {
        return Number(b.totalAmount ?? -Infinity) - Number(a.totalAmount ?? -Infinity);
      }
      if (sort === 'amount_asc') {
        return Number(a.totalAmount ?? Infinity) - Number(b.totalAmount ?? Infinity);
      }

      const rawA = tab === 'archived'
        ? a.archivedAt
        : (a.originalCreatedAt ?? a.createdAt);
      const rawB = tab === 'archived'
        ? b.archivedAt
        : (b.originalCreatedAt ?? b.createdAt);

      const msA = toColomboTimestampMs(rawA);
      const msB = toColomboTimestampMs(rawB);

      if (msA == null && msB == null) return 0;
      if (msA == null) return 1;
      if (msB == null) return -1;

      return sort === 'oldest' ? msA - msB : msB - msA;
    });
}

/**
 * Builds CSV columns, normalized rows, and Asia/Colombo filename for a given History tab.
 */
export function buildHistoryCsvSpec(tab, filteredRecords, day = todayInColombo()) {
  if (tab === 'archived') {
    const columns = [
      'reservationId',
      'status',
      'movieId',
      'movieTitle',
      'showtimeId',
      'showDate',
      'showTime',
      'customerId',
      'customerName',
      'seatNumbers',
      'totalAmount',
      'reason',
      'originalCreatedAt',
      'cancelledAt',
      'archivedAt',
    ];
    const rows = filteredRecords.map((item) => ({
      reservationId: item.reservationId || '',
      status: item.status || '',
      movieId: item.movieId ?? '',
      movieTitle: item.movieTitle || '',
      showtimeId: item.showtimeId ?? '',
      showDate: item.showDate || '',
      showTime: item.showTime || '',
      customerId: item.customerId ?? '',
      customerName: item.customerName || '',
      seatNumbers: Array.isArray(item.seatNumbers)
        ? item.seatNumbers.join(', ')
        : (item.seatNumbersRaw || ''),
      totalAmount: item.totalAmount ?? '',
      reason: item.reason || '',
      originalCreatedAt: item.originalCreatedAt || '',
      cancelledAt: item.cancelledAt || '',
      archivedAt: item.archivedAt || '',
    }));
    return {
      columns,
      rows,
      filename: `cine-cinema-archived-history-${day}.csv`,
    };
  }

  const columns = [
    'reservationId',
    'status',
    'customerId',
    'customerName',
    'showtimeId',
    'movieTitle',
    'showDate',
    'showTime',
    'seatNumbers',
    'totalAmount',
    'createdAt',
    'cancelledAt',
    'reason',
  ];
  const rows = filteredRecords.map((item) => ({
    reservationId: item.reservationId || '',
    status: item.status || '',
    customerId: item.customerId ?? '',
    customerName: item.customerName || '',
    showtimeId: item.showtimeId ?? '',
    movieTitle: item.movieTitle || '',
    showDate: item.showDate || '',
    showTime: item.showTime || '',
    seatNumbers: Array.isArray(item.seatNumbers) ? item.seatNumbers.join(', ') : '',
    totalAmount: item.totalAmount ?? '',
    createdAt: item.originalCreatedAt || '',
    cancelledAt: item.cancelledAt || '',
    reason: item.reason || '',
  }));
  return {
    columns,
    rows,
    filename: `cine-cinema-reservation-history-${day}.csv`,
  };
}

export default function History({
  reservations = [],
  archivedReservations = [],
  showtimes = [],
  query = '',
  reservationsError = '',
  archiveError = '',
  archiveLoading = false,
  hasLoadedArchive = true,
  refreshing = false,
  onRefresh,
  onRetryArchive,
  initialTab = 'current',
}) {
  const [activeTab, setActiveTab] = useState(
    initialTab === 'archived' ? 'archived' : 'current'
  );
  const [localSearch, setLocalSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [dateField, setDateField] = useState(
    initialTab === 'archived' ? 'archivedAt' : 'createdAt'
  );
  const [dateValue, setDateValue] = useState('');
  const [sort, setSort] = useState('newest');
  const [selectedRecord, setSelectedRecord] = useState(null);

  const showtimeLookup = useMemo(
    () => new Map(showtimes.map((s) => [String(s.showtimeId ?? s.id), s])),
    [showtimes]
  );

  // Tab 1 records: settled/terminal bookings still present in `reservation` (excludes CONFIRMED).
  const currentHistoryRecords = useMemo(() => {
    if (reservationsError) return [];
    return reservations
      .filter((r) => HISTORICAL_STATUSES.has(String(r?.status || '').toUpperCase()))
      .map((r) => adaptCurrentRecord(r, showtimeLookup));
  }, [reservations, reservationsError, showtimeLookup]);

  // Tab 2 records: snapshots from `reservation_archive`, normalized via dedicated helper.
  const archivedHistoryRecords = useMemo(() => {
    if (archiveError) return [];
    return archivedReservations.map((item) => ({
      ...normalizeArchivedReservation(item),
      source: 'ARCHIVED',
    }));
  }, [archivedReservations, archiveError]);

  const currentCounts = useMemo(() => ({
    PAID: currentHistoryRecords.filter((r) => r.status === 'PAID').length,
    CANCELLED: currentHistoryRecords.filter((r) => r.status === 'CANCELLED').length,
    REJECTED: currentHistoryRecords.filter((r) => r.status === 'REJECTED').length,
  }), [currentHistoryRecords]);

  const activeRecords = activeTab === 'archived' ? archivedHistoryRecords : currentHistoryRecords;
  const activeTabError = activeTab === 'archived' ? archiveError : reservationsError;
  const activeDateOptions = activeTab === 'archived' ? ARCHIVE_DATE_FIELDS : CURRENT_DATE_FIELDS;

  const statusCounts = useMemo(() => ({
    ALL: activeRecords.length,
    PAID: activeRecords.filter((r) => r.status === 'PAID').length,
    CANCELLED: activeRecords.filter((r) => r.status === 'CANCELLED').length,
    REJECTED: activeRecords.filter((r) => r.status === 'REJECTED').length,
  }), [activeRecords]);

  const filteredRecords = useMemo(() => {
    if (activeTabError) return [];
    return filterAndSortHistoryRecords(activeRecords, {
      tab: activeTab,
      statusFilter,
      search: localSearch,
      globalQuery: query,
      dateField,
      dateValue,
      sort,
    });
  }, [activeRecords, activeTab, activeTabError, statusFilter, localSearch, query, dateField, dateValue, sort]);

  function switchTab(nextTab) {
    setActiveTab(nextTab);
    setDateValue('');
    setDateField(nextTab === 'archived' ? 'archivedAt' : 'createdAt');
  }

  function resetFilters() {
    setLocalSearch('');
    setStatusFilter('ALL');
    setDateValue('');
    setDateField(activeTab === 'archived' ? 'archivedAt' : 'createdAt');
    setSort('newest');
  }

  function handleExportCsv() {
    const spec = buildHistoryCsvSpec(activeTab, filteredRecords);
    downloadCsv(spec);
  }

  const hasFilters = Boolean(localSearch.trim() || statusFilter !== 'ALL' || dateValue || sort !== 'newest');
  const waitingOnArchive = activeTab === 'archived' && archiveLoading && !archiveError && !hasLoadedArchive;

  return (
    <>
      <div className="page-intro">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> AUDIT &amp; RECORDS</div>
          <h1>Booking &amp; Payment History</h1>
          <p>
            Review previous reservations, cancellations, payments, and permanently archived booking records.
          </p>
        </div>
        <div className="history-header-actions">
          <span className="readonly-pill">
            <ShieldCheck size={16} /> Read-only view
          </span>
          {onRefresh && (
            <button
              type="button"
              className="outline-button"
              onClick={onRefresh}
              disabled={refreshing || archiveLoading}
              aria-label="Refresh booking history"
            >
              <RefreshCw size={15} className={(refreshing || archiveLoading) ? 'spin' : ''} />
              {refreshing || archiveLoading ? 'Refreshing…' : 'Refresh'}
            </button>
          )}
        </div>
      </div>

      {/* Distinct KPI summaries per backend table — never presents missing data as 0 or lifetime totals */}
      <div className="reservation-kpis" aria-label="History summary counts">
        <div>
          <span><Wallet size={17} /> Current paid bookings</span>
          <strong>{reservationsError ? '—' : currentCounts.PAID}</strong>
          <small className="history-kpi-note">Active reservation table</small>
        </div>
        <div>
          <span><Ban size={17} /> Current cancelled bookings</span>
          <strong>{reservationsError ? '—' : currentCounts.CANCELLED}</strong>
          <small className="history-kpi-note">Active reservation table</small>
        </div>
        <div>
          <span><XCircle size={17} /> Current rejected bookings</span>
          <strong>{reservationsError ? '—' : currentCounts.REJECTED}</strong>
          <small className="history-kpi-note">Active reservation table</small>
        </div>
        <div>
          <span><Archive size={17} /> Archived records</span>
          <strong>
            {archiveError ? '—' : waitingOnArchive ? '…' : archivedHistoryRecords.length}
          </strong>
          <small className="history-kpi-note">reservation_archive snapshot</small>
        </div>
      </div>

      <div className="inline-info">
        <Info size={19} />
        <div className="history-info-body">
          <strong>Current history vs permanently archived records</strong>
          <span>
            Paid and cancelled bookings remain in the active reservations ledger until an eligible completed showtime is
            deleted or an archived movie is purged into <code>reservation_archive</code>. Need to collect payment or
            cancel an unpaid <code>CONFIRMED</code> booking?
          </span>
          <div className="archive-history-bar">
            <Link to="/reservations" className="outline-button">
              Go to active Reservations <ArrowRight size={15} />
            </Link>
          </div>
        </div>
      </div>

      {/* Main data source tabs */}
      <div className="filter-tabs" role="tablist" aria-label="History data sources">
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'current'}
          className={activeTab === 'current' ? 'selected' : ''}
          onClick={() => switchTab('current')}
        >
          <HistoryIcon size={15} />
          Reservation History
          <span>{reservationsError ? '—' : currentHistoryRecords.length}</span>
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'archived'}
          className={activeTab === 'archived' ? 'selected' : ''}
          onClick={() => switchTab('archived')}
        >
          <Archive size={15} />
          Archived Records
          <span>{archiveError ? '—' : archivedHistoryRecords.length}</span>
        </button>
      </div>

      {/* Search, status, date-field, sort & export toolbar */}
      <div className="history-toolbar">
        <div className="history-filter-row">
          <div className="history-search-box">
            <Search size={16} aria-hidden="true" />
            <label className="sr-only" htmlFor="history-search-input">Search history records</label>
            <input
              id="history-search-input"
              type="search"
              placeholder="Search UUID, customer, movie, showtime ID…"
              value={localSearch}
              disabled={Boolean(activeTabError)}
              onChange={(e) => setLocalSearch(e.target.value)}
            />
          </div>

          <div className="history-controls-group">
            <label className="filter-control history-compact-control">
              <span>Status</span>
              <select
                aria-label="Filter history by status"
                value={statusFilter}
                disabled={Boolean(activeTabError)}
                onChange={(e) => setStatusFilter(e.target.value)}
              >
                {STATUS_OPTIONS.map(([key, label]) => (
                  <option key={key} value={key}>
                    {label} ({activeTabError ? '—' : statusCounts[key]})
                  </option>
                ))}
              </select>
            </label>

            <label className="filter-control history-compact-control">
              <span>Date field</span>
              <select
                aria-label="Select date field to filter"
                value={dateField}
                disabled={Boolean(activeTabError)}
                onChange={(e) => setDateField(e.target.value)}
              >
                {activeDateOptions.map(([key, label]) => (
                  <option key={key} value={key}>{label}</option>
                ))}
              </select>
            </label>

            <label className="filter-control history-compact-control">
              <span>Match date</span>
              <input
                type="date"
                aria-label="Filter by date"
                value={dateValue}
                disabled={Boolean(activeTabError)}
                onChange={(e) => setDateValue(e.target.value)}
              />
            </label>

            <label className="filter-control history-compact-control">
              <span>Sort order</span>
              <select
                aria-label="Sort history records"
                value={sort}
                disabled={Boolean(activeTabError)}
                onChange={(e) => setSort(e.target.value)}
              >
                {SORT_OPTIONS.map(([key, label]) => (
                  <option key={key} value={key}>{label}</option>
                ))}
              </select>
            </label>
          </div>
        </div>

        <div className="history-toolbar-actions">
          {hasFilters && (
            <button type="button" className="outline-button" onClick={resetFilters}>
              Reset filters
            </button>
          )}
          <button
            type="button"
            className="outline-button reservation-export"
            onClick={handleExportCsv}
            disabled={Boolean(activeTabError) || filteredRecords.length === 0}
            title="Download currently filtered records as CSV."
          >
            <Download size={16} /> Export CSV
          </button>
        </div>
      </div>

      {/* Explicit Error, Loading, Empty, or Responsive Table State */}
      {activeTab === 'archived' && waitingOnArchive ? (
        <section className="panel full-panel">
          <Spinner text="Loading archived history…" />
        </section>
      ) : activeTabError ? (
        <section className="api-error-panel" role="alert">
          <div className="api-error-text">
            <AlertCircle size={20} />
            <div>
              <strong>
                {activeTab === 'archived'
                  ? 'Unable to load archived history.'
                  : 'Unable to load reservation history.'}
              </strong>
              <p>{activeTabError}</p>
            </div>
          </div>
          {(activeTab === 'archived' ? onRetryArchive : onRefresh) && (
            <button
              type="button"
              className="outline-button"
              onClick={activeTab === 'archived' ? onRetryArchive : onRefresh}
            >
              <RefreshCw size={15} /> Retry
            </button>
          )}
        </section>
      ) : (
        <section className="panel full-panel">
          <div className="panel-heading">
            <div>
              <div className="eyebrow">
                {activeTab === 'archived' ? 'PERMANENT ARCHIVE SNAPSHOTS' : 'SETTLED & TERMINAL RESERVATIONS'}
              </div>
              <h2>{activeTab === 'archived' ? 'Archived Records' : 'Reservation History'}</h2>
              <p>
                {filteredRecords.length} record{filteredRecords.length === 1 ? '' : 's'} matching current filters
              </p>
            </div>
          </div>

          {filteredRecords.length ? (
            <div className="table-scroll">
              <table className="simple-table responsive-table">
                <thead>
                  <tr>
                    <th>Reservation ID</th>
                    <th>Customer</th>
                    <th>Movie</th>
                    <th>Showtime</th>
                    <th>Seats</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>{activeTab === 'archived' ? 'Archived On' : 'Created On'}</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredRecords.map((record) => {
                    const timestampValue = activeTab === 'archived'
                      ? record.archivedAt
                      : record.originalCreatedAt;
                    return (
                      <tr key={`${record.source}-${record.reservationId || record.showtimeId}`}>
                        <td data-label="Reservation ID">
                          <span className="history-uuid-cell" title={record.reservationId || ''}>
                            {record.reservationId
                              ? `${String(record.reservationId).slice(0, 14)}…`
                              : 'Not available'}
                          </span>
                        </td>
                        <td data-label="Customer">
                          <strong className="table-strong">
                            {record.customerName || 'Not available'}
                          </strong>
                          {record.customerId != null && (
                            <div className="table-sub">Customer #{record.customerId}</div>
                          )}
                        </td>
                        <td data-label="Movie">
                          <strong className="table-strong">
                            {record.movieTitle || 'Not available'}
                          </strong>
                          {record.showtimeId != null && (
                            <div className="table-sub">Showtime #{record.showtimeId}</div>
                          )}
                        </td>
                        <td data-label="Showtime">{formatShowtimeSummary(record)}</td>
                        <td data-label="Seats" className="history-seats-cell">
                          {formatSeatsDisplay(record)}
                        </td>
                        <td data-label="Amount" className="td-price">{money(record.totalAmount)}</td>
                        <td data-label="Status">
                          <Badge status={record.status}>{record.status}</Badge>
                        </td>
                        <td data-label={activeTab === 'archived' ? 'Archived On' : 'Created On'}>
                          {timestampValue ? niceDateTime(timestampValue) : 'Not available'}
                        </td>
                        <td data-label="Actions" className="reservation-row-actions">
                          <button
                            type="button"
                            className="table-link history-view-btn"
                            onClick={() => setSelectedRecord(record)}
                            aria-label={`View details for ${record.reservationId || 'history record'}`}
                          >
                            <Eye size={14} /> Details
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          ) : activeRecords.length === 0 ? (
            <EmptyState
              title={activeTab === 'archived'
                ? 'No archived reservations yet.'
                : 'No reservation history yet.'}
              icon={activeTab === 'archived' ? Archive : CalendarDays}
              message={activeTab === 'archived'
                ? 'Archived records are created when eligible completed showtimes are deleted or archived movies are purged.'
                : 'Completed payments (PAID), cancelled bookings (CANCELLED), and rejected attempts (REJECTED) will appear here.'}
            />
          ) : (
            <EmptyState
              title="No matching history records"
              icon={Search}
              message="Try clearing your date filter, status filter, or search text."
            />
          )}
        </section>
      )}

      {/* Read-only details modal */}
      {selectedRecord && (
        <Modal
          title={selectedRecord.source === 'ARCHIVED' ? 'Archived reservation details' : 'Reservation history details'}
          subtitle="Read-only historical record"
          onClose={() => setSelectedRecord(null)}
        >
          <div className="reservation-modal-body">
            <div className="reservation-detail-head">
              <span>
                {selectedRecord.source === 'ARCHIVED'
                  ? 'Source: reservation_archive'
                  : 'Source: current reservation table'}
              </span>
              <Badge status={selectedRecord.status}>{selectedRecord.status}</Badge>
            </div>

            <dl className="reservation-dl">
              <div>
                <dt>Reservation UUID</dt>
                <dd className="reservation-id">{selectedRecord.reservationId || 'Not available'}</dd>
              </div>
              <div>
                <dt>Customer</dt>
                <dd>{selectedRecord.customerName || 'Not available'}</dd>
              </div>
              <div>
                <dt>Customer ID</dt>
                <dd>{selectedRecord.customerId != null ? selectedRecord.customerId : 'Not available'}</dd>
              </div>
              <div>
                <dt>Movie</dt>
                <dd>
                  {selectedRecord.movieTitle || 'Not available'}
                  {selectedRecord.movieId != null ? ` (Movie #${selectedRecord.movieId})` : ''}
                </dd>
              </div>
              <div>
                <dt>Showtime ID</dt>
                <dd>{selectedRecord.showtimeId != null ? `#${selectedRecord.showtimeId}` : 'Not available'}</dd>
              </div>
              <div>
                <dt>Showtime date &amp; time</dt>
                <dd>
                  {selectedRecord.showDate && selectedRecord.showTime
                    ? `${niceDate(selectedRecord.showDate)} · ${shortTime(selectedRecord.showTime)}`
                    : selectedRecord.showDate
                      ? niceDate(selectedRecord.showDate)
                      : 'Not available'}
                </dd>
              </div>
              <div>
                <dt>Reserved seat history</dt>
                <dd>{formatSeatsDisplay(selectedRecord)}</dd>
              </div>
              <div>
                <dt>Total amount</dt>
                <dd>{money(selectedRecord.totalAmount)}</dd>
              </div>
              <div>
                <dt>Original creation time</dt>
                <dd>
                  {selectedRecord.originalCreatedAt
                    ? niceDateTime(selectedRecord.originalCreatedAt)
                    : 'Not available'}
                </dd>
              </div>
              <div>
                <dt>Cancellation time</dt>
                <dd>
                  {selectedRecord.status === 'CANCELLED'
                    ? (selectedRecord.cancelledAt ? niceDateTime(selectedRecord.cancelledAt) : 'Not available')
                    : 'Not applicable'}
                </dd>
              </div>
              <div>
                <dt>Archived time</dt>
                <dd>
                  {selectedRecord.source === 'ARCHIVED'
                    ? (selectedRecord.archivedAt ? niceDateTime(selectedRecord.archivedAt) : 'Not available')
                    : 'Not applicable (not archived)'}
                </dd>
              </div>
              <div>
                <dt>Reason / notes</dt>
                <dd>{selectedRecord.reason || 'Not applicable'}</dd>
              </div>
            </dl>

            <div className="modal-actions">
              <button
                type="button"
                className="outline-button"
                onClick={() => setSelectedRecord(null)}
              >
                Close
              </button>
            </div>
          </div>
        </Modal>
      )}
    </>
  );
}
