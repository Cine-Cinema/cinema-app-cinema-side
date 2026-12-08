/**
 * Centralized Cinema REST API client and domain normalization helpers.
 *
 * Every endpoint path below was verified directly against the Spring Boot controllers
 * in backend/src/main/java/com/cinemaapp/cinema/controller/ (and chatbot/automation):
 *   - AuthController:           POST /api/auth/register | POST /api/auth/verify-email
 *                               POST /api/auth/resend-verification | POST /api/auth/forgot-password
 *                               POST /api/auth/reset-password | POST /api/auth/login
 *                               POST /api/auth/verify-otp | POST /api/auth/logout
 *   - CinemaProfileController:  GET, PUT /api/cinema/profile
 *   - MovieController:          GET, POST /api/movies | GET, PUT, DELETE /api/movies/{id}
 *                               PATCH /api/movies/{id}/archive | POST /api/movies/{id}/purge
 *   - MoviePosterController:    GET, POST, PUT, DELETE /api/movies/{movieId}/poster
 *   - ShowtimeController:       GET, POST /api/showtimes | GET, PUT, DELETE /api/showtimes/{id}
 *                               PATCH /api/showtimes/{id}/status | PATCH /api/showtimes/{id}/price
 *                               GET /api/showtimes/{id}/seats
 *   - ReservationController:    GET /api/reservations | GET /api/reservations/{id}
 *                               PUT /api/reservations/{id}/paid | POST /api/reservations/{id}/cancel
 *                               GET /api/reservations/archive
 *   - ChatbotController:        POST /api/chatbot/message
 *
 * In development, Vite proxies /api/* to Spring Boot on port 8082.
 * React never connects directly to Kafka, gRPC, n8n, or PostgreSQL.
 */

const CINEMA_TIME_ZONE = 'Asia/Colombo';
const UUID_REGEX = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const OTP_REGEX = /^\d{6}$/;
const CHALLENGE_TOKEN_REGEX = /^[A-Za-z0-9_-]{43}$/;
const MAX_BCRYPT_UTF8_BYTES = 72;

/**
 * Allows optional environment path overrides only if they are safe relative /api paths,
 * preventing JWT tokens from ever being sent to an external or arbitrary host.
 */
function configuredApiPath(input) {
  const path = String(input || '').trim();
  return /^\/api\/[A-Za-z0-9/_-]+$/.test(path) ? path : null;
}

function configuredPaidPath(template, reservationId) {
  const path = String(template || '').trim();
  if (!/^\/api\/[A-Za-z0-9/_{}-]+$/.test(path) ||
      (path.match(/\{id\}/g) || []).length !== 1 ||
      !UUID_REGEX.test(String(reservationId || '').trim())) {
    return null;
  }
  return path.replace('{id}', encodeURIComponent(String(reservationId).trim()));
}

const metaEnv = import.meta.env ?? {};

export const API_PATHS = Object.freeze({
  register: '/api/auth/register',
  login: '/api/auth/login',
  verifyOtp: '/api/auth/verify-otp',
  verifyEmail: '/api/auth/verify-email',
  resendVerification: '/api/auth/resend-verification',
  forgotPassword: '/api/auth/forgot-password',
  resetPassword: '/api/auth/reset-password',
  logout: '/api/auth/logout',
  movies: '/api/movies',
  chatbotMessage: '/api/chatbot/message',
  refresh: '/api/auth/refresh',
  movieArchive: (id) => `/api/movies/${encodeURIComponent(id)}/archive`,
  moviePurge: (id) => `/api/movies/${encodeURIComponent(id)}/purge`,
  showtimes: '/api/showtimes',
  showtimeById: (id) => `/api/showtimes/${encodeURIComponent(id)}`,
  profile: '/api/cinema/profile',
  moviePoster: (id) => `/api/movies/${encodeURIComponent(id)}/poster`,
  showtimeSeats: (id) => `/api/showtimes/${encodeURIComponent(id)}/seats`,
  showtimeStatus: (id) => `/api/showtimes/${encodeURIComponent(id)}/status`,
  showtimePrice: (id) => `/api/showtimes/${encodeURIComponent(id)}/price`,
  reservations: configuredApiPath(metaEnv.VITE_RESERVATIONS_LIST_PATH) || '/api/reservations',
  archivedReservations: '/api/reservations/archive',
  markPaid: (id) => configuredPaidPath(
    metaEnv.VITE_RESERVATION_PAID_PATH_TEMPLATE || '/api/reservations/{id}/paid',
    id
  ),
  cancelReservation: (id) => configuredPaidPath('/api/reservations/{id}/cancel', id),
  markPaidMethod: ['PUT', 'PATCH', 'POST'].includes(metaEnv.VITE_RESERVATION_PAID_METHOD)
    ? metaEnv.VITE_RESERVATION_PAID_METHOD
    : 'PUT',
});

const origin = (metaEnv.VITE_API_BASE_URL || '').replace(/\/$/, '');

/**
 * Computes UTF-8 byte length for BCrypt's 72-byte password limit.
 */
export function utf8ByteLength(value) {
  return new TextEncoder().encode(String(value || '')).length;
}

export function getPasswordRequirements(password = '') {
  return [
    {
      label: 'At least 8 characters',
      valid: [...password].length >= 8,
    },
    {
      label: 'Maximum 72 UTF-8 bytes',
      valid: utf8ByteLength(password) <= MAX_BCRYPT_UTF8_BYTES,
    },
    {
      label: 'At least one uppercase letter (A-Z)',
      valid: /[A-Z]/.test(password),
    },
    {
      label: 'At least one lowercase letter (a-z)',
      valid: /[a-z]/.test(password),
    },
    {
      label: 'At least one number (0-9)',
      valid: /[0-9]/.test(password),
    },
    {
      label: 'At least one special character',
      valid: /[\x21-\x2F\x3A-\x40\x5B-\x60\x7B-\x7E]/.test(password),
    },
  ];
}
/**
 * Performs a client-side structural check on a stored JWT string.
 * Rejects malformed tokens, expired tokens, legacy tokens missing `ver`, and
 * pre-OTP tokens missing `otp_verified === true`.
 *
 * Note: This is strictly a UX guard so stale tokens are cleared immediately on refresh;
 * Spring Boot's JwtService remains authoritative for signature and auth_version checks.
 */
export function isValidStoredJwtPayload(token, nowMs = Date.now()) {
  if (typeof token !== 'string' || !token.trim()) return false;
  const parts = token.trim().split('.');
  if (parts.length !== 3 || parts.some((part) => !part)) return false;

  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const jsonText = typeof atob === 'function'
      ? atob(padded)
      : Buffer.from(padded, 'base64').toString('utf8');
    const payload = JSON.parse(jsonText);

    if (!payload || typeof payload !== 'object') return false;
    if (!payload.sub) return false;
    if (payload.otp_verified !== true) return false;
    if (typeof payload.ver !== 'number' || !Number.isInteger(payload.ver)) return false;
    if (typeof payload.exp !== 'number' || payload.exp * 1000 <= nowMs) return false;

    return true;
  } catch {
    return false;
  }
}

/**
 * Standardized API error carrying HTTP status and optional Bean Validation field errors.
 */
export class ApiError extends Error {
  constructor(message, status = 0, fieldErrors = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

/**
 * Extracts a human-readable error message from Spring Boot responses.
 * Handles both ApiErrorResponse ({ message, status, error, path }) and
 * MethodArgumentNotValidException maps ({ fieldName: "validation message" }).
 */
function extractErrorDetails(result, status) {
  if (typeof result === 'string' && result.trim()) {
    return { message: result.trim(), fieldErrors: null };
  }

  if (result && typeof result === 'object' && !Array.isArray(result)) {
    const directMessage = result.message || result.detail || result.reason || result.error;
    if (typeof directMessage === 'string' && directMessage.trim()) {
      return { message: directMessage.trim(), fieldErrors: null };
    }

    // Spring's GlobalExceptionHandler.handleValidationErrors returns { field: errorText }
    const fieldMessages = Object.entries(result)
      .filter(([, value]) => typeof value === 'string' && value.trim())
      .map(([, value]) => value.trim());

    if (fieldMessages.length > 0) {
      return {
        message: fieldMessages.join(' · '),
        fieldErrors: result,
      };
    }
  }

  return {
    message: `Request failed (HTTP ${status}).`,
    fieldErrors: null,
  };
}

/**
 * Executes an authenticated or public REST request against the Cinema backend.
 * Supports JSON payloads, multipart FormData uploads, and empty 204 responses.
 */
async function rawRequest(path, { token, method = 'GET', body, headers: custom = {}, signal } = {}) {
  if (!path) {
    throw new ApiError('Requested service endpoint is unavailable.');
  }

  const headers = { ...custom };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  // Never set Content-Type manually for FormData: the browser adds the multipart boundary.
  if (body !== undefined && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json';
  }

  let response;
  try {
    response = await fetch(`${origin}${path}`, {
      method,
      headers,
      signal,
      credentials: 'same-origin',
      body: body === undefined ? undefined : body instanceof FormData ? body : JSON.stringify(body),
    });
  } catch (error) {
    if (error?.name === 'AbortError') throw error;
    throw new ApiError('Unable to reach the server. Please check your connection and try again.');
  }

  const raw = await response.text();
  let result = raw;
  try {
    result = raw ? JSON.parse(raw) : null;
  } catch {
    // Plain text responses stay as raw strings.
  }

  if (!response.ok) {
    const { message, fieldErrors } = extractErrorDetails(result, response.status);
    throw new ApiError(message, response.status, fieldErrors);
  }

  return result;
}

/**
 * Unwraps array responses or common paginated wrapper shapes.
 * An unexpected shape raises an error rather than pretending records are empty.
 */
export function getList(value, label = 'Records') {
  if (Array.isArray(value)) return value;
  for (const data of [value?.content, value?.data, value?.items, value?.results]) {
    if (Array.isArray(data)) return data;
  }
  throw new ApiError(`${label}: unexpected response format received from the server.`);
}

/**
 * Validates RegisterRequest fields client-side before calling POST /api/auth/register.
 * Confirms password match, enforces BCrypt's 72-byte limit, requires the sensitive
 * manager enrollment key, and excludes confirmPassword and enrollmentKey from the JSON body.
 */
export function registerPayload(form) {
  const name = String(form.name || '').trim();
  const address = String(form.address || '').trim();
  const email = String(form.email || '').trim().toLowerCase();
  const password = String(form.password || '');
  const confirmPassword = String(form.confirmPassword || '');
  const enrollmentKey = String(form.enrollmentKey || '').trim();

  if (!name) throw new Error('Cinema or workspace name is required.');
  if (name.length > 100) throw new Error('Name cannot exceed 100 characters.');
  if (address.length > 200) throw new Error('Address cannot exceed 200 characters.');
  if (!email) throw new Error('Email address is required.');
  if (email.length > 100) throw new Error('Email cannot exceed 100 characters.');
  if (!EMAIL_REGEX.test(email)) throw new Error('Please provide a valid email address.');
  if (!enrollmentKey) throw new Error('Manager enrollment key is required.');
  validateNewPassword(password, confirmPassword);

  return {
    name,
    address: address || null,
    email,
    password,
  };
}

/**
 * Registers a manager account via POST /api/auth/register.
 * Sends the user-entered enrollment key exclusively via the X-Cine-Enrollment-Key header.
 * Backend returns CinemaResponse (id, name, address, email) without a JWT and emails a
 * verification link via n8n Gmail.
 */
export async function register(form) {
  const payload = registerPayload(form);
  const enrollmentKey = String(form.enrollmentKey || '').trim();
  return request(API_PATHS.register, {
    method: 'POST',
    headers: {
      'X-Cine-Enrollment-Key': enrollmentKey,
    },
    body: payload,
  });
}

/**
 * Step 1 of manager login: sends email & password to POST /api/auth/login.
 * Expects LoginChallengeResponse ({ status: "OTP_REQUIRED", challengeId, expiresAt, expiresInSeconds })
 * and rejects any response that tries to return a premature JWT.
 */
export async function login(email, password) {
  const cleanEmail = String(email || '').trim().toLowerCase();
  if (!cleanEmail || !EMAIL_REGEX.test(cleanEmail)) {
    throw new Error('Please enter a valid email address.');
  }
  if (!password) {
    throw new Error('Please enter your password.');
  }

  const data = await request(API_PATHS.login, {
    method: 'POST',
    body: { email: cleanEmail, password },
  });

  if (data && typeof data === 'object' && (data.accessToken || data.token || data.jwt)) {
    throw new ApiError('Unexpected token received before OTP verification.');
  }

  if (!data || data.status !== 'OTP_REQUIRED' || !UUID_REGEX.test(String(data.challengeId || ''))) {
    throw new ApiError('Authentication response did not return a valid OTP challenge.');
  }

  return {
    status: data.status,
    challengeId: data.challengeId,
    expiresAt: data.expiresAt || null,
    expiresInSeconds: Number(data.expiresInSeconds) > 0 ? Number(data.expiresInSeconds) : 300,
    email: cleanEmail,
  };
}

/**
 * Step 2 of manager login: verifies the 6-digit OTP via POST /api/auth/verify-otp
 * and returns the signed Bearer JWT only after OTP verification succeeds.
 * Preserves leading zeros by keeping otp strictly as a string.
 */
export async function verifyOtp(challengeId, otp) {
  const cleanChallengeId = String(challengeId || '').trim();
  const cleanOtp = String(otp || '').trim();

  if (!UUID_REGEX.test(cleanChallengeId)) {
    throw new Error('Your verification session is missing or invalid. Please sign in again.');
  }
  if (!OTP_REGEX.test(cleanOtp)) {
    throw new Error('Please enter the 6-digit verification code sent to your email.');
  }

  const data = await request(API_PATHS.verifyOtp, {
    method: 'POST',
    body: {
      challengeId: cleanChallengeId,
      otp: cleanOtp,
    },
  });

  const token = data?.accessToken;
  if (typeof token !== 'string' || !token.trim()) {
    throw new ApiError('OTP verification response did not contain a valid access token.');
  }

  return {
    token,
    tokenType: data.tokenType || 'Bearer',
    result: data,
  };
}

/**
 * Parses #challengeId=<uuid>&token=<43-char-token> from an email link fragment
 * without throwing on malformed input.
 */
export function parseAuthFragment(hash) {
  const rawHash = String(hash || '').replace(/^#/, '').trim();
  if (!rawHash) {
    return {
      challengeId: '',
      token: '',
      hasParams: false,
      isValidFormat: false,
    };
  }

  const params = new URLSearchParams(rawHash);
  const challengeId = String(params.get('challengeId') || '').trim();
  const token = String(params.get('token') || '').trim();
  const hasParams = Boolean(challengeId || token);
  const isValidFormat = UUID_REGEX.test(challengeId) && CHALLENGE_TOKEN_REGEX.test(token);

  return {
    challengeId,
    token,
    hasParams,
    isValidFormat,
  };
}

/**
 * Explicitly consumes a single-use email verification link via POST /api/auth/verify-email.
 */
export async function verifyEmail(challengeId, token) {
  const cleanChallengeId = String(challengeId || '').trim();
  const cleanToken = String(token || '').trim();

  if (!UUID_REGEX.test(cleanChallengeId) || !CHALLENGE_TOKEN_REGEX.test(cleanToken)) {
    throw new Error('This verification link is missing required details or has an invalid format.');
  }

  return request(API_PATHS.verifyEmail, {
    method: 'POST',
    body: {
      challengeId: cleanChallengeId,
      token: cleanToken,
    },
  });
}

/**
 * Requests a replacement email verification link via POST /api/auth/resend-verification.
 * Backend requires both the manager's email and password.
 */
export async function resendVerification(email, password) {
  const cleanEmail = String(email || '').trim().toLowerCase();
  if (!cleanEmail || !EMAIL_REGEX.test(cleanEmail)) {
    throw new Error('Please enter a valid email address.');
  }
  if (!password) {
    throw new Error('Please enter your password to request a verification email.');
  }

  return request(API_PATHS.resendVerification, {
    method: 'POST',
    body: {
      email: cleanEmail,
      password,
    },
  });
}

/**
 * Submits a password recovery request via POST /api/auth/forgot-password.
 * Backend always responds HTTP 202 with a generic message without revealing registration status.
 */
export async function forgotPassword(email) {
  const cleanEmail = String(email || '').trim().toLowerCase();
  if (!cleanEmail || !EMAIL_REGEX.test(cleanEmail)) {
    throw new Error('Please enter a valid email address.');
  }
  if (cleanEmail.length > 100) {
    throw new Error('Email cannot exceed 100 characters.');
  }

  return request(API_PATHS.forgotPassword, {
    method: 'POST',
    body: { email: cleanEmail },
  });
}

/**
 * Validates new password rules (8..72 chars and <=72 UTF-8 bytes) and password match
 * before calling POST /api/auth/reset-password.
 */
export function validateNewPassword(
  newPassword,
  confirmPassword
) {
  const pwd = String(newPassword || '');
  const confirm = String(confirmPassword || '');

  if (!pwd) {
    throw new Error('Password is required.');
  }

  const requirements = getPasswordRequirements(pwd);

  const failedRequirements = requirements.filter(
    (requirement) => !requirement.valid
  );

  if (failedRequirements.length > 0) {
    throw new Error(
      'Password requirements not met: ' +
      failedRequirements
        .map((requirement) => requirement.label)
        .join(', ') +
      '.'
    );
  }

  if (pwd !== confirm) {
    throw new Error('Passwords do not match.');
  }

  return pwd;
}


/**
 * Consumes a single-use password reset token and sets a new password via POST /api/auth/reset-password.
 */
export async function resetPassword(challengeId, token, newPassword, confirmPassword) {
  const cleanChallengeId = String(challengeId || '').trim();
  const cleanToken = String(token || '').trim();

  if (!UUID_REGEX.test(cleanChallengeId) || !CHALLENGE_TOKEN_REGEX.test(cleanToken)) {
    throw new Error('This password reset link is missing required details or has an invalid format.');
  }

  const validPassword = validateNewPassword(newPassword, confirmPassword);

  return request(API_PATHS.resetPassword, {
    method: 'POST',
    body: {
      challengeId: cleanChallengeId,
      token: cleanToken,
      newPassword: validPassword,
    },
  });
}

/**
 * Revokes all active JWT sessions for the current manager account via POST /api/auth/logout.
 */
export async function logoutSession(token) {

  if (refreshPromise) {

    await refreshPromise;
  }

  if (!token) return null;

  return request(API_PATHS.logout, {

    token,

    method: 'POST',

  });
}

/**
 * Validates MovieRequest fields before sending POST/PUT /api/movies.
 */
export function moviePayload(form) {
  const title = String(form.title || '').trim();
  const description = String(form.description || '').trim();
  const durationMinutes = Number(form.durationMinutes);

  if (!title) throw new Error('Movie title is required.');
  if (title.length > 150) throw new Error('Movie title cannot exceed 150 characters.');
  if (description.length > 500) throw new Error('Description cannot exceed 500 characters.');
  if (!Number.isInteger(durationMinutes) || durationMinutes <= 0) {
    throw new Error('Movie duration must be a positive whole number of minutes.');
  }

  return { title, description, durationMinutes };
}

/**
 * Validates UpdateCinemaProfileRequest fields before sending PUT /api/cinema/profile.
 * Email remains read-only on the Profile screen and is echoed back unchanged to match the DTO.
 */
export function profilePayload(form) {
  const name = String(form.name || '').trim();
  const address = String(form.address || '').trim();
  const email = String(form.email || '').trim();

  if (!name) throw new Error('Cinema name is required.');
  if (name.length > 100) throw new Error('Cinema name cannot exceed 100 characters.');
  if (address.length > 200) throw new Error('Address cannot exceed 200 characters.');
  if (!email) throw new Error('Email is required.');
  if (email.length > 100) throw new Error('Email cannot exceed 100 characters.');
  if (!EMAIL_REGEX.test(email)) {
    throw new Error('Please provide a valid email address.');
  }

  return { name, address, email };
}

/**
 * Builds and validates the exact ShowtimeRequest JSON payload expected by Spring Boot.
 * ShowtimeService enforces future-time checks (Asia/Colombo) and single-hall overlap rules.
 */
export function showtimePayload(form) {
  const payload = {
    movieId: Number(form.movieId),
    showDate: String(form.showDate || '').trim(),
    showTime: String(form.showTime || '').slice(0, 5),
    price: Number(form.price),
    totalSeats: Number(form.totalSeats),
    seatsPerRow: Number(form.seatsPerRow),
  };

  if (!Number.isInteger(payload.movieId) || payload.movieId <= 0) {
    throw new Error('Choose a valid movie.');
  }
  if (!/^\d{4}-\d\d-\d\d$/.test(payload.showDate)) {
    throw new Error('Choose a valid date (YYYY-MM-DD).');
  }
  if (!/^\d\d:\d\d$/.test(payload.showTime)) {
    throw new Error('Choose a valid start time (HH:mm).');
  }
  if (!Number.isFinite(payload.price) || payload.price <= 0 || payload.price > 99999999.99) {
    throw new Error('Ticket price must be greater than zero and within 8 integer digits.');
  }
  if (Math.round(payload.price * 100) !== payload.price * 100) {
    throw new Error('Ticket price can have at most 2 decimal places.');
  }
  if (!Number.isInteger(payload.totalSeats) || payload.totalSeats <= 0) {
    throw new Error('Total seats must be a positive integer.');
  }
  if (!Number.isInteger(payload.seatsPerRow) || payload.seatsPerRow <= 0 || payload.seatsPerRow > payload.totalSeats) {
    throw new Error('Seats per row must be positive and cannot exceed total seats.');
  }

  return payload;
}

/**
 * Validates UpdateShowtimePriceRequest payload for PATCH /api/showtimes/{id}/price.
 */
export function pricePayload(rawPrice) {
  const price = Number(rawPrice);
  if (!Number.isFinite(price) || price <= 0 || price > 99999999.99) {
    throw new Error('Ticket price must be greater than zero and within 8 integer digits.');
  }
  if (Math.round(price * 100) !== price * 100) {
    throw new Error('Ticket price can have at most 2 decimal places.');
  }
  return { price };
}

/**
 * Performs fast client-side poster checks before uploading.
 * MoviePosterService still validates real image bytes and dimensions server-side.
 */
export function validatePosterFile(file) {
  if (!file) throw new Error('Choose an image first.');
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    throw new Error('Only JPEG, PNG, or WebP posters are accepted.');
  }
  if (file.size > 2 * 1024 * 1024) {
    throw new Error('Poster must be no larger than 2 MB.');
  }
}

export function money(value) {
  if (value == null || value === '' || Number.isNaN(Number(value))) return '—';
  return `Rs. ${Number(value).toLocaleString('en-LK', { maximumFractionDigits: 2 })}`;
}

/**
 * Returns today's ISO date (YYYY-MM-DD) in Asia/Colombo instead of UTC.
 */
export function todayInColombo() {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: CINEMA_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date());
}

/**
 * Formats an ISO date string (YYYY-MM-DD) in Asia/Colombo without UTC day-shift bugs.
 */
export function niceDate(value) {
  if (!value) return '—';
  const isoDay = String(value).slice(0, 10);
  if (!/^\d{4}-\d\d-\d\d$/.test(isoDay)) return String(value);
  const date = new Date(`${isoDay}T12:00:00+05:30`);
  return Number.isNaN(date.getTime())
    ? String(value)
    : date.toLocaleDateString('en-US', {
        timeZone: CINEMA_TIME_ZONE,
        month: 'short',
        day: 'numeric',
        year: 'numeric',
      });
}

/**
 * Returns day and uppercase month parts for Dashboard screening badges in Asia/Colombo.
 */
export function niceDateParts(value) {
  const isoDay = String(value || '').slice(0, 10);
  if (!/^\d{4}-\d\d-\d\d$/.test(isoDay)) return { day: '—', month: '' };
  const date = new Date(`${isoDay}T12:00:00+05:30`);
  if (Number.isNaN(date.getTime())) return { day: '—', month: '' };
  return {
    day: date.toLocaleDateString('en-US', { timeZone: CINEMA_TIME_ZONE, day: '2-digit' }),
    month: date.toLocaleDateString('en-US', { timeZone: CINEMA_TIME_ZONE, month: 'short' }).toUpperCase(),
  };
}

/**
 * Formats LocalDateTime strings emitted by Spring Boot in Asia/Colombo.
 * Offset-less ISO timestamps from PostgreSQL/Java LocalDateTime are treated as +05:30.
 */
export function niceDateTime(value) {
  if (!value) return '—';
  const raw = String(value).trim();
  const hasZone = /([zZ]|[+-]\d\d:\d\d)$/.test(raw);
  const date = new Date(hasZone ? raw : `${raw}+05:30`);
  if (Number.isNaN(date.getTime())) return raw;
  return date.toLocaleString('en-LK', {
    timeZone: CINEMA_TIME_ZONE,
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export const shortTime = (value) => String(value || '').slice(0, 5) || '—';

/**
 * Checks whether a showtime start (showDate + showTime in Asia/Colombo) is still in the future.
 */
export function isUpcomingShowtime(showDate, showTime, nowMs = Date.now()) {
  const day = String(showDate || '').slice(0, 10);
  const time = String(showTime || '00:00').slice(0, 5);
  if (!/^\d{4}-\d\d-\d\d$/.test(day) || !/^\d\d:\d\d$/.test(time)) return false;
  const timestamp = Date.parse(`${day}T${time}:00+05:30`);
  return !Number.isNaN(timestamp) && timestamp > nowMs;
}

/**
 * Derives ShowtimeLifecycleStatus (UPCOMING, IN_PROGRESS, COMPLETED) in Asia/Colombo
 * using backend-provided lifecycleStatus when available or showDate/showTime/endDate/endTime.
 */
export function deriveLifecycleStatus(showtime, nowMs = Date.now()) {
  if (showtime?.lifecycleStatus) {
    return String(showtime.lifecycleStatus).toUpperCase();
  }
  const day = String(showtime?.showDate || '').slice(0, 10);
  const time = String(showtime?.showTime || '').slice(0, 5);
  if (!/^\d{4}-\d\d-\d\d$/.test(day) || !/^\d\d:\d\d$/.test(time)) return 'UPCOMING';
  const startMs = Date.parse(`${day}T${time}:00+05:30`);
  if (Number.isNaN(startMs)) return 'UPCOMING';
  if (nowMs < startMs) return 'UPCOMING';

  const endDay = String(showtime?.endDate || day).slice(0, 10);
  const endTime = String(showtime?.endTime || '').slice(0, 5);
  if (/^\d{4}-\d\d-\d\d$/.test(endDay) && /^\d\d:\d\d$/.test(endTime)) {
    const endMs = Date.parse(`${endDay}T${endTime}:00+05:30`);
    if (!Number.isNaN(endMs) && nowMs >= endMs) {
      return 'COMPLETED';
    }
  }
  return 'IN_PROGRESS';
}

/**
 * Normalizes a ShowtimeResponse DTO for consistent display across pages.
 * Never invents missing reservedSeats numbers.
 */
export function normalizeShowtime(s, movies = []) {
  const movieId = s.movieId ?? s.movie?.id;
  const movie = movies.find((m) => String(m.id) === String(movieId));
  const totalSeats = s.totalSeats == null ? null : Number(s.totalSeats);
  const reservedSeats = Array.isArray(s.reservedSeats) ? s.reservedSeats.map(Number) : null;
  const active = s.active ?? true;
  const lifecycleStatus = deriveLifecycleStatus(s);
  const bookable = s.bookable != null
    ? Boolean(s.bookable)
    : Boolean(active) && !movie?.archived && lifecycleStatus === 'UPCOMING';

  return {
    ...s,
    id: s.id ?? s.showtimeId,
    showtimeId: s.showtimeId ?? s.id,
    movieId,
    movieArchived: Boolean(movie?.archived),
    title: s.title || s.movieTitle || s.movie?.title || movie?.title || 'Untitled movie',
    totalSeats,
    reservedSeats,
    seatsPerRow: s.seatsPerRow == null ? null : Number(s.seatsPerRow),
    price: s.price == null ? null : Number(s.price),
    availableSeats: s.availableSeats != null
      ? Number(s.availableSeats)
      : reservedSeats && totalSeats != null
        ? totalSeats - reservedSeats.length
        : null,
    active,
    lifecycleStatus,
    bookable,
  };
}

/**
 * Merges GET /api/showtimes/{id}/seats into a normalized showtime object.
 * If seat numbers are unrecognized or invalid, keeps reservedSeats as null
 * so the seat map shows an explicit warning instead of coloring seats green.
 */
export function mergeSeatAvailability(showtime, seats) {
  if (!seats || typeof seats !== 'object') {
    throw new ApiError('Seat availability response format is invalid.');
  }

  let reserved = Array.isArray(seats.reservedSeats) ? seats.reservedSeats.map(Number) : null;
  if (!reserved && Array.isArray(seats.seats)) {
    const entries = seats.seats;
    const hasStatus = entries.every(
      (item) => item && typeof item === 'object' && (item.status != null || item.reserved != null)
    );
    if (hasStatus) {
      reserved = entries
        .filter((item) => item.reserved === true ||
          ['RESERVED', 'BOOKED', 'PAID', 'OCCUPIED'].includes(String(item.status || '').toUpperCase()))
        .map((item) => Number(item.seatNumber ?? item.number));
    }
  }

  if (reserved && reserved.some((n) => !Number.isInteger(n) || n < 1)) {
    reserved = null;
  }

  const totalSeats = Number(seats.totalSeats ?? showtime.totalSeats);
  const seatsPerRow = Number(seats.seatsPerRow ?? showtime.seatsPerRow);

  return {
    ...showtime,
    reservedSeats: reserved,
    totalSeats: Number.isFinite(totalSeats) ? totalSeats : showtime.totalSeats,
    seatsPerRow: Number.isFinite(seatsPerRow) ? seatsPerRow : showtime.seatsPerRow,
    availableSeats: seats.availableSeats != null
      ? Number(seats.availableSeats)
      : reserved && Number.isFinite(totalSeats)
        ? totalSeats - reserved.length
        : null,
    active: seats.active != null ? Boolean(seats.active) : showtime.active,
    lifecycleStatus: seats.lifecycleStatus ? String(seats.lifecycleStatus).toUpperCase() : showtime.lifecycleStatus,
    bookable: seats.bookable != null ? Boolean(seats.bookable) : showtime.bookable,
  };
}

/**
 * Escapes CSV cell values and prefixes leading spreadsheet formula triggers (=, +, -, @)
 * so customer-supplied strings cannot execute formulas when opened in Excel or LibreOffice.
 */
export function safeCsvCell(value) {
  const text = String(value ?? '');
  const escaped = /^[\s]*[=+@-]/.test(text) ? `'${text}` : text;
  return `"${escaped.replace(/"/g, '""')}"`;
}

/**
 * Generates and triggers download of a UTF-8 BOM CSV file from explicit column keys and row values.
 */
export function downloadCsv({ columns, rows, filename }) {
  const csv = [
    columns.join(','),
    ...rows.map((row) => columns.map((column) => safeCsvCell(row[column])).join(',')),
  ].join('\r\n');

  const url = URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 500);
}

/**
 * Extracts an Asia/Colombo YYYY-MM-DD day string from ISO dates or backend timestamps.
 * Returns empty string when missing or unparseable so date filters never invent values.
 */
export function toColomboIsoDate(value) {
  if (!value) return '';
  const raw = String(value).trim();
  if (/^\d{4}-\d\d-\d\d$/.test(raw)) return raw;
  const hasZone = /([zZ]|[+-]\d\d:\d\d)$/.test(raw);
  const date = new Date(hasZone ? raw : `${raw}+05:30`);
  if (Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: CINEMA_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(date);
}

/**
 * Converts a backend LocalDateTime or ISO date+time string into epoch milliseconds in Asia/Colombo.
 * Returns null when missing or invalid so sorting handles missing timestamps safely.
 */
export function toColomboTimestampMs(value) {
  if (!value) return null;
  const raw = String(value).trim();
  const normalized = /^\d{4}-\d\d-\d\d$/.test(raw) ? `${raw}T00:00:00` : raw;
  const hasZone = /([zZ]|[+-]\d\d:\d\d)$/.test(normalized);
  const ms = Date.parse(hasZone ? normalized : `${normalized}+05:30`);
  return Number.isNaN(ms) ? null : ms;
}

/**
 * Normalizes ManagerReservationResponse records from GET /api/reservations.
 */
export function normalizeReservation(r) {
  if (!r || typeof r !== 'object') {
    throw new ApiError('Reservation record is not a valid object.');
  }
  const source = r.seatNumbers ?? r.seats ?? r.reservationSeats;
  const seatNumbers = Array.isArray(source)
    ? source
        .map((s) => (typeof s === 'object' ? s.seatNumber : s))
        .map(Number)
        .filter((n) => Number.isInteger(n) && n > 0)
    : null;

  return {
    ...r,
    id: r.id ?? r.reservationId,
    reservationId: r.reservationId ?? r.id,
    seatNumbers,
    totalAmount: r.totalAmount ?? r.total_amount ?? null,
    status: String(r.status ?? 'UNKNOWN').toUpperCase(),
    reason: r.reason ?? null,
    cancelledAt: r.cancelledAt ?? null,
  };
}

/**
 * Normalizes ReservationArchive records returned by GET /api/reservations/archive.
 * Specifically handles comma-separated seatNumbers strings from reservation_archive
 * alongside showDate, showTime, originalCreatedAt, cancelledAt, and archivedAt.
 */
export function normalizeArchivedReservation(record) {
  if (!record || typeof record !== 'object') {
    throw new ApiError('Archived reservation record is not a valid object.');
  }

  const rawSeats = record.seatNumbers;
  let seatList = [];
  let seatsKnown = false;

  if (Array.isArray(rawSeats)) {
    seatsKnown = true;
    seatList = rawSeats
      .map((s) => (typeof s === 'object' ? s.seatNumber : s))
      .map(Number)
      .filter((n) => Number.isInteger(n) && n > 0);
  } else if (typeof rawSeats === 'string') {
    seatsKnown = true;
    const trimmed = rawSeats.trim();
    seatList = trimmed
      ? trimmed
          .split(',')
          .map((part) => Number(part.trim()))
          .filter((n) => Number.isInteger(n) && n > 0)
      : [];
  }

  return {
    ...record,
    reservationId: record.reservationId ?? record.id ?? null,
    showtimeId: record.showtimeId ?? null,
    movieId: record.movieId ?? null,
    movieTitle: record.movieTitle || null,
    showDate: record.showDate ?? null,
    showTime: record.showTime ?? null,
    customerId: record.customerId ?? null,
    customerName: record.customerName || null,
    seatNumbersRaw: typeof rawSeats === 'string' ? rawSeats : seatList.join(','),
    seatNumbers: seatsKnown ? seatList : null,
    totalAmount: record.totalAmount ?? record.total_amount ?? null,
    status: String(record.status ?? 'UNKNOWN').toUpperCase(),
    reason: record.reason ?? null,
    originalCreatedAt: record.originalCreatedAt ?? null,
    cancelledAt: record.cancelledAt ?? null,
    archivedAt: record.archivedAt ?? null,
  };
}

let currentAccessToken = '';

let refreshPromise = null;

let sessionGeneration = 0;


export function setSessionToken(token) {

  sessionGeneration++;

  currentAccessToken = token;
}


export function clearSessionToken() {

  sessionGeneration++;

  currentAccessToken = '';
}

export async function refreshAccessToken() {

  if (refreshPromise) {

    return refreshPromise;
  }

  const generation = sessionGeneration;

  const executeRefresh = async () => {

    if (generation !== sessionGeneration) {
      throw new ApiError('Session changed.');
    }

    const data = await rawRequest(API_PATHS.refresh, {

      method: 'POST',

      headers: {
        'X-Cine-Refresh': '1',
      },

    });

    if (generation !== sessionGeneration) {
      throw new ApiError('Session changed.');
    }

    if (!isValidStoredJwtPayload(data?.accessToken)) {

      throw new ApiError(
        'Invalid refresh response.',
        401
      );
    }

    currentAccessToken = data.accessToken;

    return currentAccessToken;
  };

  refreshPromise = (

    globalThis.navigator?.locks

      ? globalThis.navigator.locks.request(
          'cine-refresh-token',
          executeRefresh
        )

      : executeRefresh()

  ).finally(() => {

    refreshPromise = null;
  });

  return refreshPromise;
}

export async function request(path, options = {}) {

  // Public API requests
  if (!options.token) {
    return rawRequest(path, options);
  }

  const generation = sessionGeneration;
  const usedToken = currentAccessToken;

  if (!usedToken) {
    throw new ApiError(
      'Authentication required.',
      401
    );
  }

  try {

    return await rawRequest(path, {
      ...options,
      token: usedToken,
    });

  } catch (error) {

    // Refresh only when authentication fails
    if (
      !(error instanceof ApiError) ||
      error.status !== 401
    ) {
      throw error;
    }

    if (generation !== sessionGeneration) {
      throw new ApiError('Session changed.');
    }

    // Check whether another request already refreshed the token
    const newToken =
      currentAccessToken !== usedToken
        ? currentAccessToken
        : await refreshAccessToken();

    if (generation !== sessionGeneration) {
      throw new ApiError('Session changed.');
    }

    // Retry the original request once
    return rawRequest(path, {
      ...options,
      token: newToken,
    });
  }
}


