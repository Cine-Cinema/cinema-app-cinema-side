/**
 * Focused unit tests for centralized API helpers, auth/registration validation,
 * Spring validation parsing, Asia/Colombo date helpers, and seat availability normalization.
 * Run with: npm test
 */
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  API_PATHS,
  ApiError,
  deriveLifecycleStatus,
  getList,
  isUpcomingShowtime,
  login,
  mergeSeatAvailability,
  moviePayload,
  niceDate,
  normalizeArchivedReservation,
  normalizeReservation,
  normalizeShowtime,
  pricePayload,
  profilePayload,
  register,
  registerPayload,
  request,
  safeCsvCell,
  showtimePayload,
  toColomboIsoDate,
  toColomboTimestampMs,
} from './api.js';

test('API_PATHS exposes verified Cinema REST endpoints', () => {
  assert.equal(API_PATHS.register, '/api/auth/register');
  assert.equal(API_PATHS.login, '/api/auth/login');
  assert.equal(API_PATHS.movies, '/api/movies');
  assert.equal(API_PATHS.movieArchive(5), '/api/movies/5/archive');
  assert.equal(API_PATHS.moviePurge(5), '/api/movies/5/purge');
  assert.equal(API_PATHS.showtimes, '/api/showtimes');
  assert.equal(API_PATHS.showtimePrice(6), '/api/showtimes/6/price');
  assert.equal(API_PATHS.profile, '/api/cinema/profile');
  assert.equal(API_PATHS.reservations, '/api/reservations');
  assert.equal(API_PATHS.archivedReservations, '/api/reservations/archive');
  assert.equal(
    API_PATHS.markPaid('550e8400-e29b-41d4-a716-446655440000'),
    '/api/reservations/550e8400-e29b-41d4-a716-446655440000/paid'
  );
  assert.equal(
    API_PATHS.cancelReservation('550e8400-e29b-41d4-a716-446655440000'),
    '/api/reservations/550e8400-e29b-41d4-a716-446655440000/cancel'
  );
  assert.equal(API_PATHS.markPaid('not-a-uuid'), null);
  assert.equal(API_PATHS.markPaidMethod, 'PUT');
});

test('registerPayload enforces RegisterRequest rules and omits confirmPassword', () => {
  const valid = registerPayload({
    name: '  Cine Cinema  ',
    address: '  42 Galle Road  ',
    email: ' Manager@CineCinema.LK ',
    password: 'Password123',
    confirmPassword: 'Password123',
  });

  assert.deepEqual(valid, {
    name: 'Cine Cinema',
    address: '42 Galle Road',
    email: 'manager@cinecinema.lk',
    password: 'Password123',
  });
  assert.equal('confirmPassword' in valid, false);

  const optionalAddress = registerPayload({
    name: 'Cine Cinema',
    address: '   ',
    email: 'manager@cinecinema.lk',
    password: 'Password123',
    confirmPassword: 'Password123',
  });
  assert.equal(optionalAddress.address, null);

  assert.throws(
    () => registerPayload({ name: '', email: 'a@b.com', password: 'Password123', confirmPassword: 'Password123' }),
    /name is required/i
  );
  assert.throws(
    () => registerPayload({ name: 'Cine', email: '', password: 'Password123', confirmPassword: 'Password123' }),
    /email address is required/i
  );
  assert.throws(
    () => registerPayload({ name: 'Cine', email: 'bad-email', password: 'Password123', confirmPassword: 'Password123' }),
    /valid email/i
  );
  assert.throws(
    () => registerPayload({ name: 'Cine', email: 'a@b.com', password: 'short', confirmPassword: 'short' }),
    /between 8 and 100 characters/i
  );
  assert.throws(
    () => registerPayload({ name: 'Cine', email: 'a@b.com', password: 'Password123', confirmPassword: 'Mismatch123' }),
    /do not match/i
  );
});

test('register() posts clean RegisterRequest JSON and handles 201, 409 duplicate email, and network errors', async () => {
  const originalFetch = globalThis.fetch;
  let capturedUrl = '';
  let capturedInit = null;

  try {
    // 1. 201 Created success without confirmPassword in request body
    globalThis.fetch = async (url, init) => {
      capturedUrl = url;
      capturedInit = init;
      return new Response(
        JSON.stringify({
          id: 3,
          name: 'Cine Cinema',
          address: '42 Galle Road',
          email: 'newmanager@cinecinema.lk',
        }),
        { status: 201, headers: { 'Content-Type': 'application/json' } }
      );
    };

    const created = await register({
      name: 'Cine Cinema',
      address: '42 Galle Road',
      email: 'NewManager@CineCinema.lk',
      password: 'Password123',
      confirmPassword: 'Password123',
    });

    assert.equal(capturedUrl, '/api/auth/register');
    assert.equal(capturedInit.method, 'POST');
    const sentBody = JSON.parse(capturedInit.body);
    assert.equal(sentBody.email, 'newmanager@cinecinema.lk');
    assert.equal('confirmPassword' in sentBody, false);
    assert.equal(created.id, 3);

    // 2. 409 Conflict duplicate email
    globalThis.fetch = async () => new Response(
      JSON.stringify({ message: 'This email is already registered' }),
      { status: 409, headers: { 'Content-Type': 'application/json' } }
    );

    await assert.rejects(
      () => register({
        name: 'Cine Cinema',
        address: '',
        email: 'existing@cinecinema.lk',
        password: 'Password123',
        confirmPassword: 'Password123',
      }),
      (err) => err instanceof ApiError && err.status === 409 && /already registered/i.test(err.message)
    );

    // 3. Network failure surfaces user-friendly message without crashing
    globalThis.fetch = async () => {
      throw new TypeError('Failed to fetch');
    };

    await assert.rejects(
      () => register({
        name: 'Cine Cinema',
        address: '',
        email: 'offline@cinecinema.lk',
        password: 'Password123',
        confirmPassword: 'Password123',
      }),
      (err) => err instanceof ApiError && /Unable to reach the server/i.test(err.message)
    );
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('login() validates credentials and returns JWT Bearer token', async () => {
  await assert.rejects(() => login('bad', 'Password123'), /valid email/i);
  await assert.rejects(() => login('manager@cinecinema.lk', ''), /enter your password/i);

  const originalFetch = globalThis.fetch;
  try {
    globalThis.fetch = async () => new Response(
      JSON.stringify({ token: 'jwt-header.payload.sig' }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
    const session = await login('manager@cinecinema.lk', 'Password123');
    assert.equal(session.token, 'jwt-header.payload.sig');
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('request() surfaces Spring Bean Validation field-error maps cleanly', async () => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () => new Response(
    JSON.stringify({
      title: 'Movie title is required',
      durationMinutes: 'Movie duration must be greater than zero',
    }),
    { status: 400, headers: { 'Content-Type': 'application/json' } }
  );

  try {
    await assert.rejects(
      () => request('/api/movies', { method: 'POST', body: {} }),
      (error) => {
        assert.ok(error instanceof ApiError);
        assert.equal(error.status, 400);
        assert.match(error.message, /Movie title is required/);
        assert.match(error.message, /Movie duration must be greater than zero/);
        assert.equal(error.fieldErrors.title, 'Movie title is required');
        return true;
      }
    );
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('mergeSeatAvailability preserves authoritative reservedSeats and rejects missing arrays', () => {
  const base = normalizeShowtime({
    id: 6,
    movieId: 1,
    movieTitle: 'Avengers: Endgame',
    showDate: '2027-01-15',
    showTime: '10:00:00',
    price: 1500,
    totalSeats: 60,
    seatsPerRow: 10,
    active: true,
  });

  const merged = mergeSeatAvailability(base, {
    showtimeId: 6,
    totalSeats: 60,
    seatsPerRow: 10,
    reservedSeats: [1, 2, 5],
    availableSeats: 57,
    active: true,
  });

  assert.deepEqual(merged.reservedSeats, [1, 2, 5]);
  assert.equal(merged.availableSeats, 57);

  const missingSeats = mergeSeatAvailability(base, {
    showtimeId: 6,
    totalSeats: 60,
    seatsPerRow: 10,
  });
  assert.equal(missingSeats.reservedSeats, null);
  assert.equal(missingSeats.availableSeats, null);
});

test('Payload validators enforce backend DTO constraints', () => {
  assert.throws(() => moviePayload({ title: '', durationMinutes: 120 }), /title is required/i);
  assert.throws(() => moviePayload({ title: 'Test', description: 'a'.repeat(501), durationMinutes: 90 }), /500/);
  assert.throws(() => showtimePayload({
    movieId: 1,
    showDate: '2027-01-15',
    showTime: '10:00',
    price: 1500,
    totalSeats: 10,
    seatsPerRow: 20,
  }), /exceed total seats/i);
  assert.throws(() => profilePayload({ name: 'Cine', address: 'Colombo', email: 'bad' }), /valid email/i);
});

test('Asia/Colombo helpers avoid UTC day shifts and compare exact Colombo offset', () => {
  assert.equal(niceDate('2026-11-29'), 'Nov 29, 2026');
  const justBeforeShow = Date.parse('2026-11-29T09:59:00+05:30');
  const afterShowStart = Date.parse('2026-11-29T10:01:00+05:30');
  assert.equal(isUpcomingShowtime('2026-11-29', '10:00', justBeforeShow), true);
  assert.equal(isUpcomingShowtime('2026-11-29', '10:00', afterShowStart), false);
});

test('getList and normalizeReservation handle backend DTO arrays cleanly', () => {
  assert.deepEqual(getList([{ id: 1 }]), [{ id: 1 }]);
  assert.throws(() => getList({ wrong: true }, 'Movies'), /unexpected response format/);

  const normalized = normalizeReservation({
    reservationId: '550e8400-e29b-41d4-a716-446655440000',
    showtimeId: 6,
    movieTitle: 'Avengers: Endgame',
    customerId: 25,
    customerName: 'John Silva',
    seatNumbers: [1, 2],
    totalAmount: 3000,
    status: 'confirmed',
    reason: null,
  });
  assert.equal(normalized.status, 'CONFIRMED');
  assert.deepEqual(normalized.seatNumbers, [1, 2]);
});

test('pricePayload and deriveLifecycleStatus validate pricing and midnight-crossing windows', () => {
  assert.deepEqual(pricePayload('1200.50'), { price: 1200.5 });
  assert.throws(() => pricePayload(0), /greater than zero/i);
  assert.throws(() => pricePayload(-10), /greater than zero/i);

  const lateShow = {
    showDate: '2026-12-01',
    showTime: '23:00',
    endDate: '2026-12-02',
    endTime: '02:00',
  };
  assert.equal(deriveLifecycleStatus(lateShow, Date.parse('2026-12-01T22:59:00+05:30')), 'UPCOMING');
  assert.equal(deriveLifecycleStatus(lateShow, Date.parse('2026-12-02T00:30:00+05:30')), 'IN_PROGRESS');
  assert.equal(deriveLifecycleStatus(lateShow, Date.parse('2026-12-02T02:00:00+05:30')), 'COMPLETED');
});

test('normalizeArchivedReservation parses CSV seats and dates safely without assuming arrays', () => {
  const archived = normalizeArchivedReservation({
    reservationId: '22222222-3333-4444-8555-666666666666',
    showtimeId: 9,
    movieId: 4,
    movieTitle: 'Interstellar',
    showDate: '2026-11-28',
    showTime: '14:00:00',
    customerId: 204,
    customerName: 'Nimali Silva',
    seatNumbers: '10, 11',
    totalAmount: 3000,
    status: 'paid',
    reason: null,
    originalCreatedAt: '2026-11-27T09:10:00',
    cancelledAt: null,
    archivedAt: '2026-12-01T10:00:00',
  });

  assert.equal(archived.status, 'PAID');
  assert.deepEqual(archived.seatNumbers, [10, 11]);
  assert.equal(archived.seatNumbersRaw, '10, 11');
  assert.equal(archived.movieTitle, 'Interstellar');
  assert.equal(archived.archivedAt, '2026-12-01T10:00:00');

  const emptySeatArchive = normalizeArchivedReservation({
    reservationId: '33333333-3333-4444-8555-666666666666',
    seatNumbers: '',
    status: 'REJECTED',
    archivedAt: null,
  });
  assert.deepEqual(emptySeatArchive.seatNumbers, []);
  assert.equal(emptySeatArchive.status, 'REJECTED');
  assert.throws(() => normalizeArchivedReservation(null), /valid object/);
});

test('toColomboIsoDate, toColomboTimestampMs, and safeCsvCell handle edge cases safely', () => {
  assert.equal(toColomboIsoDate('2026-12-01T00:30:00'), '2026-12-01');
  assert.equal(toColomboIsoDate('2026-11-28'), '2026-11-28');
  assert.equal(toColomboIsoDate(null), '');
  assert.equal(toColomboIsoDate('bad-date'), '');

  const t1 = toColomboTimestampMs('2026-12-01T10:00:00');
  const t2 = toColomboTimestampMs('2026-12-01T11:00:00');
  assert.ok(t1 != null && t2 != null && t2 > t1);
  assert.equal(toColomboTimestampMs(undefined), null);

  assert.equal(safeCsvCell('=1+1'), '"\'=1+1"');
  assert.equal(safeCsvCell('+cmd'), '"\'+cmd"');
  assert.equal(safeCsvCell('John "Ace" Silva'), '"John ""Ace"" Silva"');
});
