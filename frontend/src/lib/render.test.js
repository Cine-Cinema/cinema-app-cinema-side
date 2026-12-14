/**
 * React SSR & component behavior tests verifying all Cinema Manager pages,
 * two-step OTP login, enrollment-key registration, explicit POST email verification,
 * resend verification, forgot/reset password flows, read-only profile email,
 * protected + recovery routing, and absence of development/preview banners.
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

const SAMPLE_UUID = '550e8400-e29b-41d4-a716-446655440000';
const SAMPLE_TOKEN_43 = 'A'.repeat(43);

function buildValidStoredJwt(overrides = {}) {
  const futureExp = Math.floor((Date.now() + 3600_000) / 1000);
  const b64 = (obj) => Buffer.from(JSON.stringify(obj), 'utf8').toString('base64url');
  const header = b64({ alg: 'HS256', typ: 'JWT' });
  const payload = b64({
    sub: '1',
    ver: 0,
    otp_verified: true,
    exp: futureExp,
    ...overrides,
  });
  return `${header}.${payload}.test-sig`;
}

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
    id: SAMPLE_UUID,
    reservationId: SAMPLE_UUID,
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
    { default: VerifyEmail },
    { default: ResendVerification },
    { default: ForgotPassword },
    { default: ResetPassword },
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
    loadComponent('src/pages/VerifyEmail.jsx'),
    loadComponent('src/pages/ResendVerification.jsx'),
    loadComponent('src/pages/ForgotPassword.jsx'),
    loadComponent('src/pages/ResetPassword.jsx'),
    loadComponent('src/components/Layout.jsx'),
    loadComponent('src/components/N8nAssistantSeam.jsx'),
  ]);

  const wrap = (route, element) => renderToStaticMarkup(
    React.createElement(StaticRouter, { location: route }, element)
  );

  // 1. Login page Step 1 & Step 2 OTP interface + links
  const loginHtml = wrap('/login', React.createElement(Login, {
    onLogin: () => {},
    notice: () => {},
  }));
  assert.match(loginHtml, /Sign in to your/);
  assert.match(loginHtml, /Continue with OTP/);
  assert.match(loginHtml, /href="\/forgot-password"/);
  assert.match(loginHtml, /href="\/resend-verification"/);
  assert.match(loginHtml, /href="\/register"/);
  assert.match(loginHtml, /Create manager account/);
  assert.doesNotMatch(loginHtml, FORBIDDEN_DEV_TEXT);

  const loginAfterRegHtml = wrap(
    { pathname: '/login', state: { registeredEmail: 'new@cinecinema.lk' } },
    React.createElement(Login, { onLogin: () => {}, notice: () => {} })
  );
  assert.match(loginAfterRegHtml, /Account created/);
  assert.match(loginAfterRegHtml, /value="new@cinecinema\.lk"/);

  const loginBusyHtml = wrap('/login', React.createElement(Login, {
    onLogin: () => {},
    notice: () => {},
    isSubmitting: true,
  }));
  assert.match(loginBusyHtml, /<button[^>]*disabled=""[^>]*>Sending login code/);

  const loginOtpHtml = wrap('/login', React.createElement(Login, {
    onLogin: () => {},
    notice: () => {},
    initialChallenge: {
      status: 'OTP_REQUIRED',
      challengeId: SAMPLE_UUID,
      expiresInSeconds: 300,
      email: 'manager@cinecinema.lk',
    },
  }));
  assert.match(loginOtpHtml, /6-digit code/);
  assert.match(loginOtpHtml, /inputmode="numeric"/i);
  assert.match(loginOtpHtml, /autocomplete="one-time-code"/i);
  assert.match(loginOtpHtml, /Verify &amp; sign in/);
  assert.match(loginOtpHtml, /Request replacement code/);
  assert.match(loginOtpHtml, /Return to login/);
  assert.match(loginOtpHtml, /requires re-entering your manager password/i);
  assert.doesNotMatch(loginOtpHtml, FORBIDDEN_DEV_TEXT);

  // 2. Register page rendering, enrollmentKey field, toggles, Login link, and busy state
  const registerHtml = wrap('/register', React.createElement(Register, { notice: () => {} }));
  assert.match(registerHtml, /Create your/);
  assert.match(registerHtml, /name="name"/);
  assert.match(registerHtml, /name="address"/);
  assert.match(registerHtml, /name="email"/);
  assert.match(registerHtml, /name="enrollmentKey"/);
  assert.match(registerHtml, /name="password"/);
  assert.match(registerHtml, /name="confirmPassword"/);
  assert.match(registerHtml, /aria-label="Show enrollment key"/);
  assert.match(registerHtml, /aria-label="Show password"/);
  assert.match(registerHtml, /aria-label="Show confirm password"/);
  assert.match(registerHtml, /X-Cine-Enrollment-Key/);
  assert.match(registerHtml, /href="\/login"/);
  assert.match(registerHtml, /href="\/resend-verification"/);
  assert.match(registerHtml, /Shared Single-Hall Workspace/);
  assert.doesNotMatch(registerHtml, FORBIDDEN_DEV_TEXT);

  const registerBusyHtml = wrap('/register', React.createElement(Register, {
    notice: () => {},
    isSubmitting: true,
  }));
  assert.match(registerBusyHtml, /<button[^>]*disabled=""[^>]*>Creating account/);

  // 3. VerifyEmail, ResendVerification, ForgotPassword, ResetPassword pages
  const verifyReadyHtml = wrap(
    `/verify-email#challengeId=${SAMPLE_UUID}&token=${SAMPLE_TOKEN_43}`,
    React.createElement(VerifyEmail, { notice: () => {} })
  );
  assert.match(verifyReadyHtml, /Verify your/);
  assert.match(verifyReadyHtml, /Verify email address/);
  assert.match(verifyReadyHtml, /never consumed automatically on page load/i);
  assert.doesNotMatch(verifyReadyHtml, FORBIDDEN_DEV_TEXT);

  const verifyMissingHtml = wrap('/verify-email', React.createElement(VerifyEmail, { notice: () => {} }));
  assert.match(verifyMissingHtml, /Verification link/);
  assert.match(verifyMissingHtml, /No verification link details were found/);
  assert.match(verifyMissingHtml, /href="\/resend-verification"/);

  const resendHtml = wrap('/resend-verification', React.createElement(ResendVerification, { notice: () => {} }));
  assert.match(resendHtml, /Resend verification/);
  assert.match(resendHtml, /Send verification link/);
  assert.match(resendHtml, /href="\/login"/);
  assert.doesNotMatch(resendHtml, FORBIDDEN_DEV_TEXT);

  const forgotHtml = wrap('/forgot-password', React.createElement(ForgotPassword, { notice: () => {} }));
  assert.match(forgotHtml, /Forgot your/);
  assert.match(forgotHtml, /Send reset instructions/);
  assert.match(forgotHtml, /href="\/login"/);
  assert.doesNotMatch(forgotHtml, FORBIDDEN_DEV_TEXT);

  const resetReadyHtml = wrap(
    `/reset-password#challengeId=${SAMPLE_UUID}&token=${SAMPLE_TOKEN_43}`,
    React.createElement(ResetPassword, { notice: () => {}, onPasswordResetSuccess: () => {} })
  );
  assert.match(resetReadyHtml, /Choose a new/);
  assert.match(resetReadyHtml, /name="newPassword"/);
  assert.match(resetReadyHtml, /name="confirmPassword"/);
  assert.match(resetReadyHtml, /Update password/);
  assert.match(resetReadyHtml, /72 UTF-8 bytes/i);

  const resetMissingHtml = wrap('/reset-password', React.createElement(ResetPassword, { notice: () => {} }));
  assert.match(resetMissingHtml, /Reset link/);
  assert.match(resetMissingHtml, /href="\/forgot-password"/);

  // 4. Layout shell + authenticated workspace pages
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

  // Profile (email locked) & live AI assistant modal
  const profileHtml = wrap('/profile', React.createElement(Profile, {
    profile: sampleProfile,
    onSaveProfile: () => {},
    notice: () => {},
  }));
  assert.match(profileHtml, /Cine Cinema/);
  assert.match(profileHtml, /Workspace overview/);
  assert.match(profileHtml, /login email addresses are locked after registration/i);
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
    ...sampleReservations,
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

  const populatedArchiveHtml = wrap('/history', React.createElement(History, {
    reservations: settledReservations,
    archivedReservations: sampleArchive,
    showtimes: sampleShowtimes,
    initialTab: 'archived',
  }));
  assert.match(populatedArchiveHtml, /Dune: Part Two/);
  assert.match(populatedArchiveHtml, /Nimali Silva/);
  assert.match(populatedArchiveHtml, /10, 11/);

  const emptyArchiveHtml = wrap('/history', React.createElement(History, {
    reservations: settledReservations,
    archivedReservations: [],
    showtimes: sampleShowtimes,
    initialTab: 'archived',
  }));
  assert.match(emptyArchiveHtml, /No archived reservations yet\./);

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

  const loadingArchiveHtml = wrap('/history', React.createElement(History, {
    reservations: [],
    archivedReservations: [],
    archiveLoading: true,
    hasLoadedArchive: false,
    initialTab: 'archived',
  }));
  assert.match(loadingArchiveHtml, /Loading archived history/);
  assert.doesNotMatch(loadingArchiveHtml, /No archived reservations yet/);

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

test('Auth submission workflows handle OTP login, enrollment registration, verification, and recovery', async () => {
  const [
    { executeRegistration },
    { executeLoginChallenge, executeOtpVerification },
    { executeEmailVerification },
    { executeResendVerification },
    { executeForgotPassword },
    { executePasswordReset },
  ] = await Promise.all([
    loadComponent('src/pages/Register.jsx'),
    loadComponent('src/pages/Login.jsx'),
    loadComponent('src/pages/VerifyEmail.jsx'),
    loadComponent('src/pages/ResendVerification.jsx'),
    loadComponent('src/pages/ForgotPassword.jsx'),
    loadComponent('src/pages/ResetPassword.jsx'),
  ]);

  // 1. Registration: missing enrollmentKey blocks request client-side
  let err = '';
  let workingStates = [];
  let called = false;
  const noKeyOk = await executeRegistration({
    form: {
      name: 'Cine',
      address: '',
      email: 'mgr@cine.lk',
      enrollmentKey: '',
      password: 'Password123',
      confirmPassword: 'Password123',
    },
    registerFn: async () => { called = true; },
    setErrorMessage: (v) => { err = v; },
    setResultState: () => {},
    setWorking: (v) => { workingStates.push(v); },
    setForm: () => {},
    notice: () => {},
  });
  assert.equal(noKeyOk, false);
  assert.equal(called, false);
  assert.match(err, /enrollment key/i);
  assert.deepEqual(workingStates, []);

  // Registration 201 displays verified_pending confirmation and clears secrets from state
  workingStates = [];
  let resultState = null;
  let clearedForm = { enrollmentKey: 'secret', password: 'Password123', confirmPassword: 'Password123' };
  const regSuccessOk = await executeRegistration({
    form: {
      name: 'Cine Cinema',
      address: 'Colombo',
      email: 'NewMgr@Cine.lk',
      enrollmentKey: 'valid-enrollment-key',
      password: 'Password123',
      confirmPassword: 'Password123',
    },
    registerFn: async () => ({ id: 4, name: 'Cine Cinema', email: 'newmgr@cine.lk' }),
    setErrorMessage: (v) => { err = v; },
    setResultState: (v) => { resultState = v; },
    setWorking: (v) => { workingStates.push(v); },
    setForm: (updater) => { clearedForm = updater(clearedForm); },
    notice: () => {},
  });
  assert.equal(regSuccessOk, true);
  assert.deepEqual(workingStates, [true, false]);
  assert.equal(resultState.type, 'verified_pending');
  assert.equal(resultState.email, 'newmgr@cine.lk');
  assert.equal(clearedForm.enrollmentKey, '');
  assert.equal(clearedForm.password, '');
  assert.equal(clearedForm.confirmPassword, '');

  // Registration 503 after save transitions to delivery_failed resend guidance
  workingStates = [];
  let deliveryState = null;
  const reg503Ok = await executeRegistration({
    form: {
      name: 'Cine Cinema',
      address: '',
      email: 'saved@cine.lk',
      enrollmentKey: 'valid-enrollment-key',
      password: 'Password123',
      confirmPassword: 'Password123',
    },
    registerFn: async () => { throw new ApiError('Account saved, but verification email could not be sent.', 503); },
    setErrorMessage: (v) => { err = v; },
    setResultState: (v) => { deliveryState = v; },
    setWorking: (v) => { workingStates.push(v); },
    setForm: () => {},
    notice: () => {},
  });
  assert.equal(reg503Ok, false);
  assert.equal(deliveryState.type, 'delivery_failed');
  assert.match(deliveryState.message, /Resend Verification/i);
  assert.deepEqual(workingStates, [true, false]);

  // 2. Login Step 1 stores challenge, clears password, never logs in early
  workingStates = [];
  let storedChallenge = null;
  let clearedPassword = 'Password123';
  let needsVerificationFlag = false;
  const step1Ok = await executeLoginChallenge({
    email: 'newmgr@cine.lk',
    password: 'Password123',
    loginFn: async () => ({
      status: 'OTP_REQUIRED',
      challengeId: SAMPLE_UUID,
      expiresAt: '2026-12-04T10:05:00Z',
      expiresInSeconds: 300,
      email: 'newmgr@cine.lk',
    }),
    setChallenge: (v) => { storedChallenge = v; },
    setPassword: (v) => { clearedPassword = v; },
    setOtpDigits: () => {},
    setNeedsVerification: (v) => { needsVerificationFlag = v; },
    setErrorMessage: (v) => { err = v; },
    setWorking: (v) => { workingStates.push(v); },
    notice: () => {},
  });
  assert.equal(step1Ok, true);
  assert.equal(storedChallenge.challengeId, SAMPLE_UUID);
  assert.equal(clearedPassword, '');
  assert.equal(needsVerificationFlag, false);
  assert.deepEqual(workingStates, [true, false]);

  // Login Step 1 HTTP 403 activates needsVerification prompt
  const step1Unverified = await executeLoginChallenge({
    email: 'unverified@cine.lk',
    password: 'Password123',
    loginFn: async () => { throw new ApiError('Email address not verified', 403); },
    setChallenge: () => { throw new Error('Must not issue challenge on 403'); },
    setNeedsVerification: (v) => { needsVerificationFlag = v; },
    setErrorMessage: (v) => { err = v; },
    setWorking: () => {},
    notice: () => {},
  });
  assert.equal(step1Unverified, false);
  assert.equal(needsVerificationFlag, true);
  assert.match(err, /verify your email/i);

  // 3. Login Step 2 verifies OTP and only then calls onLogin(token) + navigate
  workingStates = [];
  let savedToken = '';
  let loginNav = null;
  const step2Ok = await executeOtpVerification({
    challengeId: SAMPLE_UUID,
    otp: '048291',
    verifyOtpFn: async (cid, otp) => {
      assert.strictEqual(cid, SAMPLE_UUID);
      assert.strictEqual(otp, '048291');
      return { token: 'signed-otp-jwt' };
    },
    onLogin: (tok) => { savedToken = tok; },
    notice: () => {},
    navigate: (to, opts) => { loginNav = { to, opts }; },
    redirectTarget: '/reservations',
    setErrorMessage: () => {},
    setWorking: (v) => { workingStates.push(v); },
  });
  assert.equal(step2Ok, true);
  assert.equal(savedToken, 'signed-otp-jwt');
  assert.equal(loginNav.to, '/reservations');
  assert.deepEqual(workingStates, [true, false]);

  // 4. VerifyEmail transitions cleanly
  let verifyStatus = 'ready';
  const verifyOk = await executeEmailVerification({
    challengeId: SAMPLE_UUID,
    token: SAMPLE_TOKEN_43,
    verifyEmailFn: async () => ({ message: 'Email verified' }),
    setStatus: (s) => { verifyStatus = s; },
    setErrorMessage: (v) => { err = v; },
    setWorking: () => {},
    notice: () => {},
  });
  assert.equal(verifyOk, true);
  assert.equal(verifyStatus, 'success');

  // Verify temporary server error handling.
  const retryableVerify = await executeEmailVerification({
    challengeId: SAMPLE_UUID,
    token: SAMPLE_TOKEN_43,

    verifyEmailFn: async () => {
      throw new ApiError('Service unavailable', 503);
    },

    setStatus: (s) => { verifyStatus = s; },
    setErrorMessage: (v) => { err = v; },
    setWorking: () => {},
    notice: () => {}
  });

  assert.equal(retryableVerify, false);
  assert.equal(verifyStatus, 'retryable');


  // 5. ResendVerification clears password and handles success
  let resendPwd = 'Password123';
  let resendMsg = '';
  const resendOk = await executeResendVerification({
    email: 'legacy@cine.lk',
    password: 'Password123',
    resendFn: async () => ({ message: 'Verification email requested.' }),
    setPassword: (v) => { resendPwd = v; },
    setSuccessMessage: (v) => { resendMsg = v; },
    setErrorMessage: () => {},
    setWorking: () => {},
    notice: () => {},
  });
  assert.equal(resendOk, true);
  assert.equal(resendPwd, '');
  assert.match(resendMsg, /Verification email requested/);

  // 6. ForgotPassword sets generic 202 acceptance state
  let forgotMsg = '';
  const forgotOk = await executeForgotPassword({
    email: 'anyone@cine.lk',
    forgotPasswordFn: async () => ({ message: 'Request queued.' }),
    setSuccessMessage: (v) => { forgotMsg = v; },
    setErrorMessage: () => {},
    setWorking: () => {},
    notice: () => {},
  });
  assert.equal(forgotOk, true);
  assert.equal(forgotMsg, 'Request queued.');

  // 7. ResetPassword invokes onPasswordResetSuccess without auto-logging in
  let resetStatus = 'ready';
  let clearedSessionCalled = false;
  const resetOk = await executePasswordReset({
    challengeId: SAMPLE_UUID,
    token: SAMPLE_TOKEN_43,
    newPassword: 'UpdatedPassword123',
    confirmPassword: 'UpdatedPassword123',
    resetPasswordFn: async () => ({ message: 'Password updated' }),
    onPasswordResetSuccess: () => { clearedSessionCalled = true; },
    setStatus: (s) => { resetStatus = s; },
    setNewPassword: () => {},
    setConfirmPassword: () => {},
    setErrorMessage: () => {},
    setWorking: () => {},
    notice: () => {},
  });
  assert.equal(resetOk, true);
  assert.equal(resetStatus, 'success');
  assert.equal(clearedSessionCalled, true);
});

test('App Workspace protects cinema routes, allows verification/recovery links, and rejects stale/legacy JWTs', async () => {
  const { Workspace, resolveRouteRedirect } = await loadComponent('src/App.jsx');

  // Unauthenticated route checks
  assert.equal(resolveRouteRedirect(false, '/'), '/login');
  assert.equal(resolveRouteRedirect(false, '/movies'), '/login');
  assert.equal(resolveRouteRedirect(false, '/history'), '/login');
  assert.equal(resolveRouteRedirect(false, '/login'), null);
  assert.equal(resolveRouteRedirect(false, '/register'), null);
  assert.equal(resolveRouteRedirect(false, '/verify-email'), null);
  assert.equal(resolveRouteRedirect(false, '/resend-verification'), null);
  assert.equal(resolveRouteRedirect(false, '/forgot-password'), null);
  assert.equal(resolveRouteRedirect(false, '/reset-password'), null);

  // Authenticated route checks: login/register redirect to '/', but email links stay accessible
  assert.equal(resolveRouteRedirect(true, '/login'), '/');
  assert.equal(resolveRouteRedirect(true, '/register'), '/');
  assert.equal(resolveRouteRedirect(true, '/verify-email'), null);
  assert.equal(resolveRouteRedirect(true, '/resend-verification'), null);
  assert.equal(resolveRouteRedirect(true, '/forgot-password'), null);
  assert.equal(resolveRouteRedirect(true, '/reset-password'), null);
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

    // 1. Unauthenticated session: '/' & '/history' blocked; public auth/recovery routes render
    store.clear();
    assert.equal(renderWorkspace('/'), '');
    assert.equal(renderWorkspace('/history'), '');
    assert.match(renderWorkspace('/login'), /Sign in to your/);
    assert.match(renderWorkspace('/register'), /Create your/);
    assert.match(renderWorkspace('/forgot-password'), /Forgot your/);

    // 2. Legacy JWT missing otp_verified claim must NOT authenticate workspace
    store.set('cine_token', buildValidStoredJwt({ otp_verified: undefined }));
    assert.equal(renderWorkspace('/'), '');
    assert.match(renderWorkspace('/login'), /Sign in to your/);

    // 3. Valid OTP-verified JWT authenticates workspace and redirects /login away,
    //    while still rendering /reset-password cleanly when opening an email link.
    store.set('cine_token', buildValidStoredJwt());
    assert.doesNotMatch(renderWorkspace('/login'), /Sign in to your/);
    assert.doesNotMatch(renderWorkspace('/register'), /Create your/);
    assert.match(
      renderWorkspace(`/reset-password#challengeId=${SAMPLE_UUID}&token=${SAMPLE_TOKEN_43}`),
      /Choose a new/
    );
    const authedHome = renderWorkspace('/');
    assert.match(authedHome, /Loading cinema workspace/);
    assert.doesNotMatch(authedHome, FORBIDDEN_DEV_TEXT);
  } finally {
    globalThis.sessionStorage = originalStorage;
  }
});
