/**
 * React SSR & component behavior tests verifying all eight pages, authentication routes,
 * registration submission flows, read-only seat maps, error/retry states, and absence
 * of development/preview banners in production UI.
 */
import fs from 'node:fs';
import test from 'node:test';
import assert from 'node:assert/strict';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import esbuild from 'esbuild';
import React from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { StaticRouter } from 'react-router';
import { ApiError } from './api.js';

const sampleMovies = [
  {
    id: 1,
    title: 'Avengers: Endgame',
    genre: 'Action',
    description: 'The Avengers assemble one final time.',
    durationMinutes: 181,
    rating: 'PG-13',
  },
];

const sampleShowtimes = [
  {
    id: 6,
    showtimeId: 6,
    movieId: 1,
    title: 'Avengers: Endgame',
    showDate: '2027-01-15',
    showTime: '10:00:00',
    endTime: '13:01:00',
    price: 1500,
    totalSeats: 60,
    seatsPerRow: 10,
    reservedSeats: [1, 2, 5],
    availableSeats: 57,
    active: true,
    lifecycleStatus: 'UPCOMING',
    bookable: true,
  },
];

const sampleReservations = [
  {
    id: '550e8400-e29b-41d4-a716-446655440000',
    reservationId: '550e8400-e29b-41d4-a716-446655440000',
    showtimeId: 6,
    movieTitle: 'Avengers: Endgame',
    customerId: 25,
    customerName: 'John Silva',
    seatNumbers: [1, 2],
    totalAmount: 3000,
    status: 'CONFIRMED',
    reason: null,
    createdAt: '2027-01-14T12:00:00',
  },
];

const sampleProfile = {
  id: 1,
  name: 'Cine Cinema',
  address: '42 Galle Road, Colombo 03',
  email: 'manager@cinecinema.lk',
};

async function loadComponent(relPath) {
  const cacheDir = path.resolve('node_modules/.cache/cine-ssr-test');
  fs.mkdirSync(cacheDir, { recursive: true });
  const outfile = path.join(cacheDir, `${path.basename(relPath)}.mjs`);
  await esbuild.build({
    entryPoints: [path.resolve(relPath)],
    outfile,
    bundle: true,
    format: 'esm',
    platform: 'node',
    jsx: 'automatic',
    external: ['react', 'react-dom', 'react-router', 'lucide-react'],
  });
  return import(`${pathToFileURL(outfile).href}?t=${Date.now()}`);
}

const FORBIDDEN_DEV_TEXT = /Preview mode|Sample data only|Connect backend|Live backend connected|Back to preview|Sign out to Preview|Demo mode/i;

test('All Cinema Manager pages render cleanly with StaticRouter and zero dev/preview UI', async () => {
  const [
    { default: Dashboard },
    { default: Movies },
    { default: Showtimes },
    { default: Seats },
    { default: Reservations },
    { default: Profile },
    { default: Login },
    { default: Register },
    { default: Layout },
    { AssistantSidebarCard, AssistantSeamModal },
  ] = await Promise.all([
    loadComponent('src/pages/Dashboard.jsx'),
    loadComponent('src/pages/Movies.jsx'),
    loadComponent('src/pages/Showtimes.jsx'),
    loadComponent('src/pages/Seats.jsx'),
    loadComponent('src/pages/Reservations.jsx'),
    loadComponent('src/pages/Profile.jsx'),
    loadComponent('src/pages/Login.jsx'),
    loadComponent('src/pages/Register.jsx'),
    loadComponent('src/components/Layout.jsx'),
    loadComponent('src/components/N8nAssistantSeam.jsx'),
  ]);

  const wrap = (route, element) => renderToStaticMarkup(
    React.createElement(StaticRouter, { location: route }, element)
  );

  // 1. Login page & navigation link to Register
  const loginHtml = wrap('/login', React.createElement(Login, {
    onLogin: () => {},
    notice: () => {},
  }));
  assert.match(loginHtml, /Sign in to your/);
  assert.match(loginHtml, /href="\/register"/);
  assert.match(loginHtml, /Create manager account/);
  assert.doesNotMatch(loginHtml, FORBIDDEN_DEV_TEXT);

  // Post-registration redirect banner on /login with prefilled email
  const loginAfterRegHtml = wrap(
    { pathname: '/login', state: { registeredEmail: 'new@cinecinema.lk' } },
    React.createElement(Login, { onLogin: () => {}, notice: () => {} })
  );
  assert.match(loginAfterRegHtml, /Account created/);
  assert.match(loginAfterRegHtml, /value="new@cinecinema\.lk"/);

  // 2. Register page rendering, fields, toggles, Login link, and disabled submitting state
  const registerHtml = wrap('/register', React.createElement(Register, { notice: () => {} }));
  assert.match(registerHtml, /Create your/);
  assert.match(registerHtml, /name="name"/);
  assert.match(registerHtml, /name="address"/);
  assert.match(registerHtml, /name="email"/);
  assert.match(registerHtml, /name="password"/);
  assert.match(registerHtml, /name="confirmPassword"/);
  assert.match(registerHtml, /aria-label="Show password"/);
  assert.match(registerHtml, /aria-label="Show confirm password"/);
  assert.match(registerHtml, /href="\/login"/);
  assert.match(registerHtml, /Shared Single-Hall Workspace/);
  assert.doesNotMatch(registerHtml, FORBIDDEN_DEV_TEXT);

  const registerBusyHtml = wrap('/register', React.createElement(Register, {
    notice: () => {},
    isSubmitting: true,
  }));
  assert.match(registerBusyHtml, /<button[^>]*disabled=""[^>]*>Creating account/);

  const loginBusyHtml = wrap('/login', React.createElement(Login, {
    onLogin: () => {},
    notice: () => {},
    isSubmitting: true,
  }));
  assert.match(loginBusyHtml, /<button[^>]*disabled=""[^>]*>Signing in/);

  // 3. Layout shell + authenticated workspace pages without preview banners or connection buttons
  const layoutHtml = wrap('/', React.createElement(
    Layout,
    {
      logout: () => {},
      query: '',
      setQuery: () => {},
      notice: () => {},
      refresh: () => {},
      refreshing: false,
      cinemaName: sampleProfile.name,
      cinemaEmail: sampleProfile.email,
    },
    React.createElement(Dashboard, {
      movies: sampleMovies,
      showtimes: sampleShowtimes,
      reservations: sampleReservations,
      reservationsAvailable: true,
      query: '',
    })
  ));
  assert.match(layoutHtml, /Upcoming screenings/);
  assert.match(layoutHtml, /Seat occupancy/);
  assert.match(layoutHtml, /Refresh workspace data/);
  assert.doesNotMatch(layoutHtml, FORBIDDEN_DEV_TEXT);

  const moviesHtml = wrap('/movies', React.createElement(Movies, {
    movies: sampleMovies,
    query: '',
    onSave: () => {},
    onDelete: () => {},
    onArchive: () => {},
    onPurge: () => {},
    onPoster: () => {},
    notice: () => {},
  }));
  assert.match(moviesHtml, /Avengers: Endgame/);
  assert.match(moviesHtml, /Archived movies/);
  assert.doesNotMatch(moviesHtml, FORBIDDEN_DEV_TEXT);

  const showtimesHtml = wrap('/showtimes', React.createElement(Showtimes, {
    showtimes: sampleShowtimes,
    movies: sampleMovies,
    query: '',
    onSave: () => {},
    onToggle: () => {},
    onUpdatePrice: () => {},
    onDelete: () => {},
    notice: () => {},
  }));
  assert.match(showtimesHtml, /Filter by date/);
  assert.match(showtimesHtml, /10:00 – 13:01/);
  assert.match(showtimesHtml, /Upcoming/);
  assert.doesNotMatch(showtimesHtml, FORBIDDEN_DEV_TEXT);

  // Seats: normal read-only layout + edge states
  const seatsHtml = wrap('/seats?showtime=6', React.createElement(Seats, {
    showtimes: sampleShowtimes,
    movies: sampleMovies,
  }));
  assert.match(seatsHtml, /Read-only manager view/);
  assert.match(seatsHtml, /R1/);
  assert.doesNotMatch(seatsHtml, FORBIDDEN_DEV_TEXT);

  const unknownSeatsHtml = wrap('/seats?showtime=99', React.createElement(Seats, {
    showtimes: [{ id: 99, showtimeId: 99, movieId: 1, title: 'Test', showDate: '2027-01-15', showTime: '10:00', price: 1000, totalSeats: 50, seatsPerRow: 10, reservedSeats: null, active: true }],
    movies: sampleMovies,
  }));
  assert.match(unknownSeatsHtml, /Exact seat availability/);

  const zeroSeatsHtml = wrap('/seats?showtime=98', React.createElement(Seats, {
    showtimes: [{ id: 98, showtimeId: 98, movieId: 1, title: 'Zero', showDate: '2027-01-15', showTime: '10:00', price: 1000, totalSeats: 0, seatsPerRow: 10, reservedSeats: [], active: true }],
    movies: sampleMovies,
  }));
  assert.match(zeroSeatsHtml, /Invalid or zero hall capacity/);

  const hugeSeatsHtml = wrap('/seats?showtime=97', React.createElement(Seats, {
    showtimes: [{ id: 97, showtimeId: 97, movieId: 1, title: 'IMAX', showDate: '2027-01-15', showTime: '10:00', price: 2000, totalSeats: 600, seatsPerRow: 10, reservedSeats: [1, 599], active: true }],
    movies: sampleMovies,
  }));
  assert.match(hugeSeatsHtml, /Large hall \(600 seats\)/);
  assert.doesNotMatch(hugeSeatsHtml, /Seat 599,/);

  // Reservations normal & error+Retry state
  const resHtml = wrap('/reservations', React.createElement(Reservations, {
    reservations: sampleReservations,
    archivedReservations: [],
    showtimes: sampleShowtimes,
    onPay: () => {},
    onCancel: () => {},
  }));
  assert.match(resHtml, /John Silva/);
  assert.match(resHtml, /Mark paid/);
  assert.match(resHtml, /Cancel/);
  assert.match(resHtml, /View Booking &amp; Payment History/);
  assert.match(resHtml, /href="\/history"/);
  assert.doesNotMatch(resHtml, FORBIDDEN_DEV_TEXT);

  const resUnavailableHtml = wrap('/reservations', React.createElement(Reservations, {
    reservations: [],
    showtimes: [],
    hasLoadError: true,
    onRetry: () => {},
  }));
  assert.match(resUnavailableHtml, /Unable to load reservations/);
  assert.match(resUnavailableHtml, /Retry/);

  // Profile & live AI assistant modal
  const profileHtml = wrap('/profile', React.createElement(Profile, {
    profile: sampleProfile,
    onSaveProfile: () => {},
    notice: () => {},
  }));
  assert.match(profileHtml, /Cine Cinema/);
  assert.match(profileHtml, /Workspace overview/);
  assert.doesNotMatch(profileHtml, /Coming soon/);
  assert.doesNotMatch(profileHtml, FORBIDDEN_DEV_TEXT);

  const seamHtml = wrap('/', React.createElement(React.Fragment, null,
    React.createElement(AssistantSidebarCard, { onOpen: () => {} }),
    React.createElement(AssistantSeamModal, {
      onClose: () => {},
      onSendChat: async () => ({ reply: 'OK', intent: 'general', actionId: null }),
      onNewChat: () => {},
      onNavigate: () => {},
      messages: [
        { role: 'assistant', text: 'Hello Manager!', actionId: 'OPEN_RESERVATIONS', isGreeting: true },
      ],
      setMessages: () => {},
    })
  ));
  assert.match(seamHtml, /AI ASSISTANT/);
  assert.match(seamHtml, /Cine Cinema AI Assistant/);
  assert.match(seamHtml, /New Chat/);
  assert.match(seamHtml, /Open Reservations/);
  assert.doesNotMatch(seamHtml, FORBIDDEN_DEV_TEXT);

  // Defensive check: modal still renders cleanly if messages prop is omitted
  assert.doesNotThrow(() => wrap('/', React.createElement(AssistantSeamModal, { onClose: () => {} })));
});

test('History page renders read-only tabs, error/loading/empty states, filters, and CSV specs', async () => {
  const {
    default: History,
    filterAndSortHistoryRecords,
    buildHistoryCsvSpec,
  } = await loadComponent('src/pages/History.jsx');
  const { default: Layout } = await loadComponent('src/components/Layout.jsx');

  const wrap = (route, element) => renderToStaticMarkup(
    React.createElement(StaticRouter, { location: route }, element)
  );

  // Sidebar & mobile drawer include History link at /history
  const layoutHistoryHtml = wrap('/history', React.createElement(
    Layout,
    {
      logout: () => {},
      query: '',
      setQuery: () => {},
      notice: () => {},
      refresh: () => {},
      refreshing: false,
      cinemaName: sampleProfile.name,
      cinemaEmail: sampleProfile.email,
    },
    React.createElement('div', null, 'History slot')
  ));
  assert.match(layoutHistoryHtml, /href="\/history"/);
  assert.match(layoutHistoryHtml, /History/);

  const settledReservations = [
    ...sampleReservations, // CONFIRMED (should be excluded from Reservation History table)
    {
      id: '77777777-2222-4333-8444-555555555555',
      reservationId: '77777777-2222-4333-8444-555555555555',
      showtimeId: 6,
      movieTitle: 'Avengers: Endgame',
      customerId: 30,
      customerName: 'Amaya Fernando',
      seatNumbers: [3, 4],
      totalAmount: 3000,
      status: 'PAID',
      reason: null,
      createdAt: '2026-11-30T14:20:00',
    },
    {
      id: '88888888-2222-4333-8444-555555555555',
      reservationId: '88888888-2222-4333-8444-555555555555',
      showtimeId: 6,
      movieTitle: 'Avengers: Endgame',
      customerId: 31,
      customerName: 'Kasun Perera',
      seatNumbers: [8],
      totalAmount: 1500,
      status: 'CANCELLED',
      reason: 'Customer requested',
      createdAt: '2026-11-29T10:00:00',
      cancelledAt: '2026-11-29T11:00:00',
    },
  ];

  const sampleArchive = [
    {
      reservationId: '99999999-2222-4333-8444-555555555555',
      showtimeId: 2,
      movieId: 1,
      movieTitle: 'Dune: Part Two',
      showDate: '2026-11-20',
      showTime: '18:30:00',
      customerId: 40,
      customerName: 'Nimali Silva',
      seatNumbers: '10,11',
      totalAmount: 3600,
      status: 'PAID',
      reason: null,
      originalCreatedAt: '2026-11-19T09:00:00',
      cancelledAt: null,
      archivedAt: '2026-11-25T20:00:00',
    },
  ];

  // Tab 1: Reservation History excludes unpaid CONFIRMED John Silva and renders no mutation controls
  const currentHistoryHtml = wrap('/history', React.createElement(History, {
    reservations: settledReservations,
    archivedReservations: sampleArchive,
    showtimes: sampleShowtimes,
    initialTab: 'current',
    onRefresh: () => {},
  }));
  assert.match(currentHistoryHtml, /Booking &amp; Payment History/);
  assert.match(currentHistoryHtml, /Read-only view/);
  assert.match(currentHistoryHtml, /Amaya Fernando/);
  assert.match(currentHistoryHtml, /Kasun Perera/);
  assert.doesNotMatch(currentHistoryHtml, /John Silva/);
  assert.doesNotMatch(currentHistoryHtml, /Mark paid/);
  assert.doesNotMatch(currentHistoryHtml, /Cancel booking/);
  assert.doesNotMatch(currentHistoryHtml, /Go to active Reservations.*Mark paid/);

  // Tab 2: Populated archive renders CSV-parsed seats and archived record details
  const populatedArchiveHtml = wrap('/history', React.createElement(History, {
    reservations: settledReservations,
    archivedReservations: sampleArchive,
    showtimes: sampleShowtimes,
    initialTab: 'archived',
  }));
  assert.match(populatedArchiveHtml, /Dune: Part Two/);
  assert.match(populatedArchiveHtml, /Nimali Silva/);
  assert.match(populatedArchiveHtml, /10, 11/);

  // Tab 2: Empty archive explains archival workflow cleanly
  const emptyArchiveHtml = wrap('/history', React.createElement(History, {
    reservations: settledReservations,
    archivedReservations: [],
    showtimes: sampleShowtimes,
    initialTab: 'archived',
  }));
  assert.match(emptyArchiveHtml, /No archived reservations yet\./);

  // Tab 2: Failed archive API MUST show retry error panel, NEVER "No archived reservations yet"
  const errorArchiveHtml = wrap('/history', React.createElement(History, {
    reservations: settledReservations,
    archivedReservations: [],
    archiveError: 'Unable to reach the server.',
    showtimes: sampleShowtimes,
    initialTab: 'archived',
    onRetryArchive: () => {},
  }));
  assert.match(errorArchiveHtml, /Unable to load archived history\./);
  assert.match(errorArchiveHtml, /Retry/);
  assert.doesNotMatch(errorArchiveHtml, /No archived reservations yet/);

  // Tab 2: Loading archive renders Spinner rather than empty notice
  const loadingArchiveHtml = wrap('/history', React.createElement(History, {
    reservations: [],
    archivedReservations: [],
    archiveLoading: true,
    hasLoadedArchive: false,
    initialTab: 'archived',
  }));
  assert.match(loadingArchiveHtml, /Loading archived history/);
  assert.doesNotMatch(loadingArchiveHtml, /No archived reservations yet/);

  // Pure filtering, sorting, and CSV spec validation
  const sortableArchive = [
    ...sampleArchive,
    {
      source: 'ARCHIVED',
      reservationId: 'aaaaaaaa-2222-4333-8444-555555555555',
      showtimeId: 3,
      movieId: 2,
      movieTitle: 'Interstellar',
      showDate: '2026-11-21',
      showTime: '15:00:00',
      customerId: 41,
      customerName: 'Rohan Dias',
      seatNumbers: [1],
      seatNumbersRaw: '1',
      totalAmount: 1200,
      status: 'CANCELLED',
      reason: 'Cancelled',
      originalCreatedAt: '2026-11-20T08:00:00',
      cancelledAt: '2026-11-20T09:00:00',
      archivedAt: '2026-11-28T22:00:00',
    },
  ];
  const normalizedSample = [
    { ...sampleArchive[0], source: 'ARCHIVED', seatNumbers: [10, 11], seatNumbersRaw: '10,11' },
    sortableArchive[1],
  ];
  assert.equal(
    filterAndSortHistoryRecords(normalizedSample, { tab: 'archived', statusFilter: 'CANCELLED' }).length,
    1
  );
  assert.equal(
    filterAndSortHistoryRecords(normalizedSample, { tab: 'archived', search: 'dune' })[0].movieTitle,
    'Dune: Part Two'
  );
  assert.equal(
    filterAndSortHistoryRecords(normalizedSample, {
      tab: 'archived',
      search: 'Nimali',
      globalQuery: 'Dune',
    }).length,
    1
  );
  assert.equal(
    filterAndSortHistoryRecords(normalizedSample, {
      tab: 'archived',
      dateField: 'archivedAt',
      dateValue: '2026-11-28',
    }).length,
    1
  );
  assert.equal(
    filterAndSortHistoryRecords(normalizedSample, { tab: 'archived', sort: 'amount_asc' })[0].customerName,
    'Rohan Dias'
  );
  assert.equal(
    filterAndSortHistoryRecords(normalizedSample, { tab: 'archived', sort: 'newest' })[0].archivedAt,
    '2026-11-28T22:00:00'
  );

  const archCsv = buildHistoryCsvSpec('archived', normalizedSample.slice(0, 1), '2026-12-01');
  assert.equal(archCsv.filename, 'cine-cinema-archived-history-2026-12-01.csv');
  assert.equal(archCsv.rows.length, 1);
  assert.ok(archCsv.columns.includes('archivedAt'));

  const curCsv = buildHistoryCsvSpec('current', [], '2026-12-01');
  assert.equal(curCsv.filename, 'cine-cinema-reservation-history-2026-12-01.csv');
  assert.ok(curCsv.columns.includes('createdAt'));
});

test('Register and Login submission workflows manage loading, validation, 409, and navigation', async () => {
  const [{ executeRegistration }, { executeLogin }] = await Promise.all([
    loadComponent('src/pages/Register.jsx'),
    loadComponent('src/pages/Login.jsx'),
  ]);

  // Password mismatch aborts before calling registerFn
  let err = '';
  let workingStates = [];
  let called = false;
  const mismatchOk = await executeRegistration({
    form: {
      name: 'Cine',
      address: '',
      email: 'mgr@cine.lk',
      password: 'Password123',
      confirmPassword: 'DifferentPassword',
    },
    registerFn: async () => { called = true; },
    setErrorMessage: (v) => { err = v; },
    setWorking: (v) => { workingStates.push(v); },
    notice: () => {},
    navigate: () => {},
  });
  assert.equal(mismatchOk, false);
  assert.equal(called, false);
  assert.match(err, /do not match/i);
  assert.deepEqual(workingStates, []);

  // Successful registration toggles working true -> false and redirects to /login with email state
  workingStates = [];
  let navArgs = null;
  let noticeArgs = null;
  const successOk = await executeRegistration({
    form: {
      name: 'Cine Cinema',
      address: 'Colombo',
      email: 'NewMgr@Cine.lk',
      password: 'Password123',
      confirmPassword: 'Password123',
    },
    registerFn: async () => ({ id: 4, name: 'Cine Cinema', email: 'newmgr@cine.lk' }),
    setErrorMessage: (v) => { err = v; },
    setWorking: (v) => { workingStates.push(v); },
    notice: (msg, type) => { noticeArgs = { msg, type }; },
    navigate: (to, opts) => { navArgs = { to, opts }; },
  });
  assert.equal(successOk, true);
  assert.deepEqual(workingStates, [true, false]);
  assert.equal(navArgs.to, '/login');
  assert.equal(navArgs.opts.replace, true);
  assert.equal(navArgs.opts.state.registeredEmail, 'newmgr@cine.lk');
  assert.equal(noticeArgs.type, 'success');

  // 409 duplicate email surfaces message cleanly and resets working -> false
  workingStates = [];
  const dupOk = await executeRegistration({
    form: {
      name: 'Cine Cinema',
      address: '',
      email: 'dup@cine.lk',
      password: 'Password123',
      confirmPassword: 'Password123',
    },
    registerFn: async () => { throw new ApiError('This email is already registered', 409); },
    setErrorMessage: (v) => { err = v; },
    setWorking: (v) => { workingStates.push(v); },
    notice: () => {},
    navigate: () => { throw new Error('Should not navigate on 409'); },
  });
  assert.equal(dupOk, false);
  assert.equal(err, 'This email is already registered');
  assert.deepEqual(workingStates, [true, false]);

  // Login failure & success
  workingStates = [];
  let savedToken = '';
  let loginNav = null;
  const loginOk = await executeLogin({
    email: 'newmgr@cine.lk',
    password: 'Password123',
    loginFn: async () => ({ token: 'signed-jwt-token' }),
    onLogin: (tok) => { savedToken = tok; },
    notice: () => {},
    navigate: (to, opts) => { loginNav = { to, opts }; },
    redirectTarget: '/reservations',
    setErrorMessage: () => {},
    setWorking: (v) => { workingStates.push(v); },
  });
  assert.equal(loginOk, true);
  assert.equal(savedToken, 'signed-jwt-token');
  assert.equal(loginNav.to, '/reservations');
  assert.deepEqual(workingStates, [true, false]);
});

test('App Workspace enforces route protection and authenticated redirects away from /login and /register', async () => {
  const { Workspace, resolveRouteRedirect } = await loadComponent('src/App.jsx');

  // Route policy checks
  assert.equal(resolveRouteRedirect(false, '/'), '/login');
  assert.equal(resolveRouteRedirect(false, '/movies'), '/login');
  assert.equal(resolveRouteRedirect(false, '/history'), '/login');
  assert.equal(resolveRouteRedirect(false, '/login'), null);
  assert.equal(resolveRouteRedirect(false, '/register'), null);
  assert.equal(resolveRouteRedirect(true, '/login'), '/');
  assert.equal(resolveRouteRedirect(true, '/register'), '/');
  assert.equal(resolveRouteRedirect(true, '/movies'), null);
  assert.equal(resolveRouteRedirect(true, '/history'), null);

  const originalStorage = globalThis.sessionStorage;
  const store = new Map();
  globalThis.sessionStorage = {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
    removeItem: (k) => store.delete(k),
  };

  try {
    const renderWorkspace = (route) => renderToStaticMarkup(
      React.createElement(StaticRouter, { location: route }, React.createElement(Workspace))
    );

    // Unauthenticated user on '/' or '/history' must NOT see workspace layout; '/login' & '/register' render auth forms
    store.clear();
    assert.equal(renderWorkspace('/'), '');
    assert.equal(renderWorkspace('/history'), '');
    assert.match(renderWorkspace('/login'), /Sign in to your/);
    assert.match(renderWorkspace('/register'), /Create your/);

    // Authenticated user on '/login' or '/register' must NOT render Login/Register forms; '/' renders workspace shell
    store.set('cine_token', 'valid.jwt.token');
    assert.doesNotMatch(renderWorkspace('/login'), /Sign in to your/);
    assert.doesNotMatch(renderWorkspace('/register'), /Create your/);
    const authedHome = renderWorkspace('/');
    assert.match(authedHome, /Loading cinema workspace/);
    assert.doesNotMatch(authedHome, FORBIDDEN_DEV_TEXT);
  } finally {
    globalThis.sessionStorage = originalStorage;
  }
});
