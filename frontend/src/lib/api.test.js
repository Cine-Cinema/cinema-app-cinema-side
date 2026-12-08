/**
 * Focused unit tests for centralized API helpers, two-step auth/OTP helpers,
 * email verification & password recovery validators, JWT payload guards,
 * Spring validation parsing, Asia/Colombo date helpers, and seat availability normalization.
 * Run with: npm test
 */
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  API_PATHS,
  ApiError,
  deriveLifecycleStatus,
  forgotPassword,
  getList,
  isUpcomingShowtime,
  isValidStoredJwtPayload,
  login,
  logoutSession,
  mergeSeatAvailability,
  moviePayload,
  niceDate,
  normalizeArchivedReservation,
  normalizeReservation,
  normalizeShowtime,
  parseAuthFragment,
  pricePayload,
  profilePayload,
  register,
  registerPayload,
  request,
  resendVerification,
  resetPassword,
  safeCsvCell,
  showtimePayload,
  toColomboIsoDate,
  toColomboTimestampMs,
  utf8ByteLength,
  validateNewPassword,
  verifyEmail,
  verifyOtp,
  setSessionToken,
clearSessionToken,
} from './api.js';

const SAMPLE_UUID = '550e8400-e29b-41d4-a716-446655440000';
const SAMPLE_TOKEN_43 = 'A'.repeat(43);

function buildFakeJwt(payloadObj) {
  const b64 = (obj) => Buffer.from(JSON.stringify(obj), 'utf8').toString('base64url');
  return `${b64({ alg: 'HS256', typ: 'JWT' })}.${b64(payloadObj)}.fake-signature`;
}

test('API_PATHS exposes verified Cinema REST endpoints including full auth lifecycle', () => {
  assert.equal(API_PATHS.register, '/api/auth/register');
  assert.equal(API_PATHS.login, '/api/auth/login');
  assert.equal(API_PATHS.verifyOtp, '/api/auth/verify-otp');
  assert.equal(API_PATHS.verifyEmail, '/api/auth/verify-email');
  assert.equal(API_PATHS.resendVerification, '/api/auth/resend-verification');
  assert.equal(API_PATHS.forgotPassword, '/api/auth/forgot-password');
  assert.equal(API_PATHS.resetPassword, '/api/auth/reset-password');
  assert.equal(API_PATHS.logout, '/api/auth/logout');
  assert.equal(API_PATHS.movies, '/api/movies');
  assert.equal(API_PATHS.movieArchive(5), '/api/movies/5/archive');
  assert.equal(API_PATHS.moviePurge(5), '/api/movies/5/purge');
  assert.equal(API_PATHS.showtimes, '/api/showtimes');
  assert.equal(API_PATHS.showtimePrice(6), '/api/showtimes/6/price');
  assert.equal(API_PATHS.profile, '/api/cinema/profile');
  assert.equal(API_PATHS.reservations, '/api/reservations');
  assert.equal(API_PATHS.archivedReservations, '/api/reservations/archive');
  assert.equal(
    API_PATHS.markPaid(SAMPLE_UUID),
    `/api/reservations/${SAMPLE_UUID}/paid`
  );
  assert.equal(
    API_PATHS.cancelReservation(SAMPLE_UUID),
    `/api/reservations/${SAMPLE_UUID}/cancel`
  );
  assert.equal(API_PATHS.markPaid('not-a-uuid'), null);
  assert.equal(API_PATHS.markPaidMethod, 'PUT');
});

test('isValidStoredJwtPayload enforces structural, otp_verified, auth_version, and exp claims', () => {
  const now = Date.parse('2026-12-04T10:00:00Z');
  const futureExp = Math.floor((now + 3600_000) / 1000);
  const pastExp = Math.floor((now - 10_000) / 1000);

  const validJwt = buildFakeJwt({ sub: '1', ver: 2, otp_verified: true, exp: futureExp });
  assert.equal(isValidStoredJwtPayload(validJwt, now), true);

  // Missing otp_verified (legacy token)
  assert.equal(isValidStoredJwtPayload(buildFakeJwt({ sub: '1', ver: 2, exp: futureExp }), now), false);
  // otp_verified explicitly false
  assert.equal(isValidStoredJwtPayload(buildFakeJwt({ sub: '1', ver: 2, otp_verified: false, exp: futureExp }), now), false);
  // Missing ver claim
  assert.equal(isValidStoredJwtPayload(buildFakeJwt({ sub: '1', otp_verified: true, exp: futureExp }), now), false);
  // Expired JWT
  assert.equal(isValidStoredJwtPayload(buildFakeJwt({ sub: '1', ver: 2, otp_verified: true, exp: pastExp }), now), false);
  // Missing subject
  assert.equal(isValidStoredJwtPayload(buildFakeJwt({ ver: 2, otp_verified: true, exp: futureExp }), now), false);
  // Non-JWT strings
  assert.equal(isValidStoredJwtPayload('not-a-jwt', now), false);
  assert.equal(isValidStoredJwtPayload('', now), false);
  assert.equal(isValidStoredJwtPayload('valid.jwt.token', now), false);
});

test('registerPayload enforces RegisterRequest rules, enrollmentKey, BCrypt 72-byte limit, and excludes secrets', () => {
  const valid = registerPayload({
    name: '  Cine Cinema  ',
    address: '  42 Galle Road  ',
    email: ' Manager@CineCinema.LK ',
    enrollmentKey: '  secret-enrollment-key-value  ',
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
  assert.equal('enrollmentKey' in valid, false);

  const optionalAddress = registerPayload({
    name: 'Cine Cinema',
    address: '   ',
    email: 'manager@cinecinema.lk',
    enrollmentKey: 'secret-enrollment-key-value',
    password: 'Password123',
    confirmPassword: 'Password123',
  });
  assert.equal(optionalAddress.address, null);

  assert.throws(
    () => registerPayload({
      name: '',
      email: 'a@b.com',
      enrollmentKey: 'k',
      password: 'Password123',
      confirmPassword: 'Password123',
    }),
    /name is required/i
  );
  assert.throws(
    () => registerPayload({
      name: 'Cine',
      email: '',
      enrollmentKey: 'k',
      password: 'Password123',
      confirmPassword: 'Password123',
    }),
    /email address is required/i
  );
  assert.throws(
    () => registerPayload({
      name: 'Cine',
      email: 'bad-email',
      enrollmentKey: 'k',
      password: 'Password123',
      confirmPassword: 'Password123',
    }),
    /valid email/i
  );
  assert.throws(
    () => registerPayload({
      name: 'Cine',
      email: 'a@b.com',
      enrollmentKey: '   ',
      password: 'Password123',
      confirmPassword: 'Password123',
    }),
    /enrollment key is required/i
  );
  assert.throws(
    () => registerPayload({
      name: 'Cine',
      email: 'a@b.com',
      enrollmentKey: 'k',
      password: 'short',
      confirmPassword: 'short',
    }),
    /between 8 and 100 characters/i
  );
  // 19 emoji * 4 bytes = 76 UTF-8 bytes even though length is only 19 chars
  const multiBytePwd = '😀'.repeat(19);
  assert.equal(utf8ByteLength(multiBytePwd), 76);
  assert.throws(
    () => registerPayload({
      name: 'Cine',
      email: 'a@b.com',
      enrollmentKey: 'k',
      password: multiBytePwd,
      confirmPassword: multiBytePwd,
    }),
    /72 UTF-8 bytes/i
  );
  assert.throws(
    () => registerPayload({
      name: 'Cine',
      email: 'a@b.com',
      enrollmentKey: 'k',
      password: 'Password123',
      confirmPassword: 'Mismatch123',
    }),
    /do not match/i
  );
});

test('register() sends X-Cine-Enrollment-Key header cleanly and handles 201, 409, 503, and network errors', async () => {
  const originalFetch = globalThis.fetch;
  let capturedUrl = '';
  let capturedInit = null;

  try {
    // 1. 201 Created success without confirmPassword or enrollmentKey in JSON body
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
      enrollmentKey: '  demo-enrollment-key-header-value  ',
      password: 'Password123',
      confirmPassword: 'Password123',
    });

    assert.equal(capturedUrl, '/api/auth/register');
    assert.equal(capturedInit.method, 'POST');
    assert.equal(capturedInit.headers['X-Cine-Enrollment-Key'], 'demo-enrollment-key-header-value');
    const sentBody = JSON.parse(capturedInit.body);
    assert.equal(sentBody.email, 'newmanager@cinecinema.lk');
    assert.equal('confirmPassword' in sentBody, false);
    assert.equal('enrollmentKey' in sentBody, false);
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
        enrollmentKey: 'valid-key',
        password: 'Password123',
        confirmPassword: 'Password123',
      }),
      (err) => err instanceof ApiError && err.status === 409 && /already registered/i.test(err.message)
    );

    // 3. 503 Email delivery failure after account saved
    globalThis.fetch = async () => new Response(
      JSON.stringify({
        message: 'Account saved, but the verification email could not be sent right now.',
      }),
      { status: 503, headers: { 'Content-Type': 'application/json' } }
    );

    await assert.rejects(
      () => register({
        name: 'Cine Cinema',
        address: '',
        email: 'saved@cinecinema.lk',
        enrollmentKey: 'valid-key',
        password: 'Password123',
        confirmPassword: 'Password123',
      }),
      (err) => err instanceof ApiError && err.status === 503 && /Account saved/i.test(err.message)
    );

    // 4. Network failure surfaces user-friendly message without crashing
    globalThis.fetch = async () => {
      throw new TypeError('Failed to fetch');
    };

    await assert.rejects(
      () => register({
        name: 'Cine Cinema',
        address: '',
        email: 'offline@cinecinema.lk',
        enrollmentKey: 'valid-key',
        password: 'Password123',
        confirmPassword: 'Password123',
      }),
      (err) => err instanceof ApiError && /Unable to reach the server/i.test(err.message)
    );
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('login() returns OTP challenge and rejects any premature JWT response', async () => {
  await assert.rejects(() => login('bad', 'Password123'), /valid email/i);
  await assert.rejects(() => login('manager@cinecinema.lk', ''), /enter your password/i);

  const originalFetch = globalThis.fetch;
  try {
    // 1. Expected OTP_REQUIRED challenge response
    globalThis.fetch = async () => new Response(
      JSON.stringify({
        status: 'OTP_REQUIRED',
        challengeId: SAMPLE_UUID,
        expiresAt: '2026-12-04T10:05:00Z',
        expiresInSeconds: 300,
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
    const challenge = await login(' Manager@CineCinema.lk ', 'Password123');
    assert.equal(challenge.status, 'OTP_REQUIRED');
    assert.equal(challenge.challengeId, SAMPLE_UUID);
    assert.equal(challenge.expiresInSeconds, 300);
    assert.equal(challenge.email, 'manager@cinecinema.lk');
    assert.equal('token' in challenge, false);

    // 2. Premature JWT must be rejected rather than logged in
    globalThis.fetch = async () => new Response(
      JSON.stringify({ accessToken: 'premature.jwt.token', tokenType: 'Bearer' }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
    await assert.rejects(
      () => login('manager@cinecinema.lk', 'Password123'),
      (err) => err instanceof ApiError && /before OTP verification/i.test(err.message)
    );

    // 3. HTTP 403 unverified email preserves status for error handling
    globalThis.fetch = async () => new Response(
      JSON.stringify({ message: 'Email address must be verified before signing in.' }),
      { status: 403, headers: { 'Content-Type': 'application/json' } }
    );
    await assert.rejects(
      () => login('unverified@cinecinema.lk', 'Password123'),
      (err) => err instanceof ApiError && err.status === 403
    );
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('verifyOtp() preserves leading zeros in OTP string and returns JWT accessToken', async () => {
  await assert.rejects(() => verifyOtp('not-a-uuid', '048291'), /verification session is missing/i);
  await assert.rejects(() => verifyOtp(SAMPLE_UUID, '12345'), /6-digit verification code/i);

  const originalFetch = globalThis.fetch;
  let capturedUrl = '';
  let capturedBody = null;
  try {
    globalThis.fetch = async (url, init) => {
      capturedUrl = url;
      capturedBody = JSON.parse(init.body);
      return new Response(
        JSON.stringify({ accessToken: 'verified.jwt.token', tokenType: 'Bearer' }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );
    };

    const result = await verifyOtp(SAMPLE_UUID, '048291');
    assert.equal(capturedUrl, '/api/auth/verify-otp');
    assert.equal(capturedBody.challengeId, SAMPLE_UUID);
    assert.strictEqual(capturedBody.otp, '048291');
    assert.equal(result.token, 'verified.jwt.token');
    assert.equal(result.tokenType, 'Bearer');

    // Missing accessToken throws explicit ApiError
    globalThis.fetch = async () => new Response(
      JSON.stringify({ tokenType: 'Bearer' }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
    await assert.rejects(
      () => verifyOtp(SAMPLE_UUID, '048291'),
      (err) => err instanceof ApiError && /valid access token/i.test(err.message)
    );
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('parseAuthFragment, verifyEmail, resendVerification, forgotPassword, resetPassword, and logoutSession enforce contracts', async () => {
  // Fragment parsing
  const validFragment = parseAuthFragment(`#challengeId=${SAMPLE_UUID}&token=${SAMPLE_TOKEN_43}`);
  assert.deepEqual(validFragment, {
    challengeId: SAMPLE_UUID,
    token: SAMPLE_TOKEN_43,
    hasParams: true,
    isValidFormat: true,
  });
  assert.deepEqual(parseAuthFragment(''), {
    challengeId: '',
    token: '',
    hasParams: false,
    isValidFormat: false,
  });
  assert.equal(parseAuthFragment('#challengeId=bad&token=short').isValidFormat, false);
  assert.equal(parseAuthFragment('#challengeId=bad&token=short').hasParams, true);

  // Client validation before hitting fetch
  await assert.rejects(() => verifyEmail('bad', 'short'), /invalid format/i);
  await assert.rejects(() => resendVerification('bad-email', 'Password123'), /valid email/i);
  await assert.rejects(() => resendVerification('mgr@cine.lk', ''), /enter your password/i);
  await assert.rejects(() => forgotPassword('bad-email'), /valid email/i);
  assert.throws(() => validateNewPassword('short', 'short'), /between 8 and 72 characters/i);
  assert.throws(() => validateNewPassword('😀'.repeat(19), '😀'.repeat(19)), /72 UTF-8 bytes/i);
  assert.throws(() => validateNewPassword('NewPassword1', 'Different1'), /do not match/i);
  await assert.rejects(() => resetPassword('bad', SAMPLE_TOKEN_43, 'Password123', 'Password123'), /invalid format/i);

  const originalFetch = globalThis.fetch;
  const calls = [];
  try {
    globalThis.fetch = async (url, init) => {
      calls.push({ url, method: init.method, headers: init.headers, body: init.body ? JSON.parse(init.body) : null });
      return new Response(JSON.stringify({ message: 'OK' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      });
    };

    await verifyEmail(SAMPLE_UUID, SAMPLE_TOKEN_43);
    await resendVerification(' Manager@Cine.lk ', 'Password123');
    await forgotPassword(' Manager@Cine.lk ');
    await resetPassword(SAMPLE_UUID, SAMPLE_TOKEN_43, 'NewStrongPass123', 'NewStrongPass123');
    setSessionToken('jwt-to-revoke');

await logoutSession('jwt-to-revoke');
    assert.equal(await logoutSession(''), null);

    assert.equal(calls.length, 5);
    assert.equal(calls[0].url, '/api/auth/verify-email');
    assert.equal(calls[0].method, 'POST');
    assert.deepEqual(calls[0].body, { challengeId: SAMPLE_UUID, token: SAMPLE_TOKEN_43 });

    assert.equal(calls[1].url, '/api/auth/resend-verification');
    assert.deepEqual(calls[1].body, { email: 'manager@cine.lk', password: 'Password123' });

    assert.equal(calls[2].url, '/api/auth/forgot-password');
    assert.deepEqual(calls[2].body, { email: 'manager@cine.lk' });

    assert.equal(calls[3].url, '/api/auth/reset-password');
    assert.deepEqual(calls[3].body, {
      challengeId: SAMPLE_UUID,
      token: SAMPLE_TOKEN_43,
      newPassword: 'NewStrongPass123',
    });

    assert.equal(calls[4].url, '/api/auth/logout');
    assert.equal(calls[4].method, 'POST');
    assert.equal(calls[4].headers.Authorization, 'Bearer jwt-to-revoke');
  } finally {
  clearSessionToken();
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
    reservationId: SAMPLE_UUID,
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

test('new password complexity validation', () => {
  const valid = 'Cinema@123';

  assert.equal(
    validateNewPassword(valid, valid),
    valid
  );

  assert.throws(
    () => validateNewPassword('Aa1@', 'Aa1@'),
    /at least 8 characters/i
  );

  assert.throws(
    () => validateNewPassword(
      'cinema@123',
      'cinema@123'
    ),
    /uppercase/i
  );

  assert.throws(
    () => validateNewPassword(
      'CINEMA@123',
      'CINEMA@123'
    ),
    /lowercase/i
  );

  assert.throws(
    () => validateNewPassword(
      'Cinema@abc',
      'Cinema@abc'
    ),
    /number/i
  );

  assert.throws(
    () => validateNewPassword(
      'Cinema123',
      'Cinema123'
    ),
    /special character/i
  );

  assert.throws(
    () => validateNewPassword(
      'Cinema@123',
      'Different@123'
    ),
    /do not match/i
  );

  const tooLong = 'Cinema@123' + 'a'.repeat(70);

  assert.throws(
    () => validateNewPassword(tooLong, tooLong),
    /72 UTF-8 bytes/i
  );
});