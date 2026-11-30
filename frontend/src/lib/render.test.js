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
    showtimes: sampleShowtimes,
    onPay: () => {},
    onCancel: () => {},
  }));
  assert.match(resHtml, /John Silva/);
  assert.match(resHtml, /Mark paid/);
  assert.match(resHtml, /Cancel/);
  assert.doesNotMatch(resHtml, FORBIDDEN_DEV_TEXT);

  const resUnavailableHtml = wrap('/reservations', React.createElement(Reservations, {
    reservations: [],
    showtimes: [],
    hasLoadError: true,
    onRetry: () => {},
  }));
  assert.match(resUnavailableHtml, /Unable to load reservations/);
  assert.match(resUnavailableHtml, /Retry/);

  // Profile & isolated assistant seam
  const profileHtml = wrap('/profile', React.createElement(Profile, {
    profile: sampleProfile,
    onSaveProfile: () => {},
    notice: () => {},
  }));
  assert.match(profileHtml, /Cine Cinema/);
  assert.match(profileHtml, /Workspace overview/);
  assert.doesNotMatch(profileHtml, FORBIDDEN_DEV_TEXT);

  const seamHtml = wrap('/', React.createElement(React.Fragment, null,
    React.createElement(AssistantSidebarCard, { onOpen: () => {} }),
    React.createElement(AssistantSeamModal, { onClose: () => {} })
  ));
  assert.match(seamHtml, /AI Assistant/);
  assert.match(seamHtml, /Not connected yet/);
  assert.doesNotMatch(seamHtml, FORBIDDEN_DEV_TEXT);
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
  assert.equal(resolveRouteRedirect(false, '/login'), null);
  assert.equal(resolveRouteRedirect(false, '/register'), null);
  assert.equal(resolveRouteRedirect(true, '/login'), '/');
  assert.equal(resolveRouteRedirect(true, '/register'), '/');
  assert.equal(resolveRouteRedirect(true, '/movies'), null);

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

    // Unauthenticated user on '/' must NOT see workspace layout; '/login' & '/register' render auth forms
    store.clear();
    assert.equal(renderWorkspace('/'), '');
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
