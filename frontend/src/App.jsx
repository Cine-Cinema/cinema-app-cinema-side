/**
 * Cinema Manager application coordinator.
 *
 * Responsibilities:
 *   - Manages manager JWT authentication state in sessionStorage (stored ONLY after Step 2 OTP).
 *   - Rejects malformed, expired, or legacy JWTs without otp_verified on load/refresh.
 *   - Routes unauthenticated users across /login, /register, /verify-email,
 *     /resend-verification, /forgot-password, and /reset-password without blocking
 *     verification or password-recovery links even if a session exists.
 *   - Coordinates all REST operations through src/lib/api.js and handles HTTP 401 expiry/revocation.
 *   - Calls POST /api/auth/logout on sign-out to revoke all active sessions via auth_version.
 *   - Never falls back to fabricated/demo data when backend calls fail.
 */
import React, { useCallback, useEffect, useState, useRef } from 'react';
import { BrowserRouter, Route, Routes, Navigate, useLocation, useNavigate } from 'react-router';
import { CheckCircle2, AlertCircle, X, RefreshCw } from 'lucide-react';
import Layout from './components/Layout';
import Dashboard from './pages/Dashboard';
import Movies from './pages/Movies';
import Showtimes from './pages/Showtimes';
import Seats from './pages/Seats';
import Reservations from './pages/Reservations';
import History from './pages/History';
import Profile from './pages/Profile';
import Login from './pages/Login';
import Register from './pages/Register';
import VerifyEmail from './pages/VerifyEmail';
import ResendVerification from './pages/ResendVerification';
import ForgotPassword from './pages/ForgotPassword';
import ResetPassword from './pages/ResetPassword';
import {
  API_PATHS, ApiError, getList, refreshAccessToken, setSessionToken, clearSessionToken, logoutSession,
  request, normalizeShowtime, normalizeReservation, normalizeArchivedReservation,
  moviePayload, showtimePayload, pricePayload, profilePayload,
  validatePosterFile, mergeSeatAvailability,
} from './lib/api';


const PUBLIC_ENTRY_PAGES = new Set(['/login', '/register']);
const RECOVERY_AND_VERIFICATION_PAGES = new Set([
  '/verify-email',
  '/resend-verification',
  '/forgot-password',
  '/reset-password',
]);

/**
 * Determines whether the current route requires a redirect for auth, verification,
 * password recovery, or protected workspace routes.
 *
 * Verification and recovery pages remain directly accessible even if a token exists
 * in sessionStorage so managers opening email links are never redirected mid-flow.
 */
export function resolveRouteRedirect(isAuthenticated, pathname) {
  if (RECOVERY_AND_VERIFICATION_PAGES.has(pathname)) {
    return null;
  }
  if (PUBLIC_ENTRY_PAGES.has(pathname)) {
    return isAuthenticated ? '/' : null;
  }
  return isAuthenticated ? null : '/login';
}

export function Workspace() {
  // Temporary, one-time login-to-registration handoff.
// Never persisted in browser storage.

  const registrationDraftRef = useRef(null);
  const [token, setToken] = useState('');
  const [sessionReady, setSessionReady] = useState(false);
  const isAuthenticated = Boolean(token);

  const [movies, setMovies] = useState([]);
  const [showtimes, setShowtimes] = useState([]);
  const [reservations, setReservations] = useState([]);
  const [archivedReservations, setArchivedReservations] = useState([]);
  const [reservationsFailed, setReservationsFailed] = useState(false);
  const [reservationsError, setReservationsError] = useState('');
  const [archiveError, setArchiveError] = useState('');
  const [archiveLoading, setArchiveLoading] = useState(Boolean(token));
  const [hasLoadedArchive, setHasLoadedArchive] = useState(!token);
  const [cinemaProfile, setCinemaProfile] = useState(null);
  const [posterVersion, setPosterVersion] = useState(0);

  const [query, setQuery] = useState('');
  const [refreshing, setRefreshing] = useState(Boolean(token));
  const [hasLoaded, setHasLoaded] = useState(!token);
  const [apiErrors, setApiErrors] = useState([]);
  const [toast, setToast] = useState(null);
  const [payingReservationId, setPayingReservationId] = useState(null);

  const navigate = useNavigate();
  const { pathname, search } = useLocation();

  useEffect(() => {

  if (pathname !== '/register') {
    registrationDraftRef.current = null;
  }

}, [pathname]);

  const notice = useCallback((message, type = 'info') => {
    setToast({ id: Date.now(), message, type });
  }, []);

  useEffect(() => {

  let cancelled = false;

  // Remove tokens saved by the old implementation.

  sessionStorage.removeItem('cine_token');

  async function restoreSession() {

    try {

      const restoredToken =
        await refreshAccessToken();

      if (!cancelled) {

        setHasLoaded(false);
        setHasLoadedArchive(false);
        setToken(restoredToken);
      }

    } catch (error) {

      if (!cancelled) {

        setToken('');

        if (
          !(error instanceof ApiError) ||
          error.status !== 401
        ) {

          notice(
            'Unable to restore your session.',
            'error'
          );
        }
      }

    } finally {

      if (!cancelled) {

        setSessionReady(true);
      }
    }
  }

  restoreSession();

  return () => {

    cancelled = true;
  };

}, [notice]);

  useEffect(() => {
    setQuery('');
  }, [pathname]);

  useEffect(() => {
    if (!toast) return undefined;
    const timeout = setTimeout(() => setToast(null), 5600);
    return () => clearTimeout(timeout);
  }, [toast]);

  const disconnect = useCallback((message, type = 'info') => {
    clearSessionToken();
    setToken('');
    setMovies([]);
    setShowtimes([]);
    setReservations([]);
    setArchivedReservations([]);
    setReservationsFailed(false);
    setReservationsError('');
    setArchiveError('');
    setArchiveLoading(false);
    setHasLoadedArchive(true);
    setCinemaProfile(null);
    setApiErrors([]);
    setHasLoaded(true);
    if (message) notice(message, type);
  }, [notice]);

  /**
   * Signs out via POST /api/auth/logout so the server increments auth_version and revokes
   * all active JWT sessions for this manager account, then clears local browser state.
   */
const signOut = useCallback(async (

  message = 'Signed out. All active sessions for your manager account have been invalidated.',

  type = 'info',

) => {

  try {

    if (token) {
      await logoutSession(token);
    }

    disconnect(message, type);

    navigate('/login', {
      replace: true
    });

  } catch (error) {

    notice(
      'Unable to sign out. Please try again.',
      'error'
    );
  }

}, [token, disconnect, navigate, notice]);

  /**
   * Wraps any authenticated API write/read so an expired/rejected JWT (401)
   * clears session state and redirects the manager to /login.
   */
  const guard = useCallback(async (operation) => {
    try {
      return await operation();
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        disconnect('Your session expired or was revoked. Please sign in again.', 'error');
        navigate('/login', { replace: true });
      }
      throw error;
    }
  }, [disconnect, navigate]);


  /**
   * Sends a chatbot request for the signed-in manager.
   *
   * React -> Spring Boot -> n8n -> AI
   *
   * Uses the existing guard() function to handle expired JWT errors.
   *
   * message - Current user question.
   * history - Last conversation messages.
   */
const sendChatMessage = useCallback(
  async (message, history = []) => {

    return guard(() =>
      request(API_PATHS.chatbotMessage, {
        token,
        method: 'POST',
        body: {
          message,
          history
        },
      })
    );

  },
  [guard, token]
);

  /**
   * Reloads cinema data from Spring Boot REST endpoints:
   *   1. Movies, showtimes, reservations, and manager profile in parallel.
   *   2. Authoritative seat availability for each showtime.
   */
  const reload = useCallback(async (authToken = token) => {
    if (!authToken) return;
    setRefreshing(true);
    setArchiveLoading(true);
    setArchiveError('');
    setReservationsError('');
    setApiErrors([]);

    try {
      const [moviesResult, showtimesResult, reservationsResult, profileResult, archiveResult] =
        await Promise.allSettled([
          request(API_PATHS.movies, { token: authToken }),
          request(API_PATHS.showtimes, { token: authToken }),
          request(API_PATHS.reservations, { token: authToken }),
          request(API_PATHS.profile, { token: authToken }),
          request(API_PATHS.archivedReservations, { token: authToken }),
        ]);

      // Any 401 means the JWT is invalid or expired; abort before rendering partial state.
      for (const settled of [moviesResult, showtimesResult, reservationsResult, profileResult, archiveResult]) {
        if (settled.status === 'rejected' &&
            settled.reason instanceof ApiError &&
            settled.reason.status === 401) {
          throw settled.reason;
        }
      }

      const errors = [];
      let loadedMovies = [];

      if (moviesResult.status === 'fulfilled') {
        try {
          loadedMovies = getList(moviesResult.value, 'Movies');
          setMovies(loadedMovies);
        } catch (error) {
          setMovies([]);
          errors.push(`Movies: ${error.message}`);
        }
      } else {
        setMovies([]);
        errors.push(`Movies: ${moviesResult.reason.message}`);
      }

      if (showtimesResult.status === 'fulfilled') {
        try {
          const normalized = getList(showtimesResult.value, 'Showtimes')
            .map((item) => normalizeShowtime(item, loadedMovies));

          const enriched = await Promise.all(normalized.map(async (showtime) => {
            const id = showtime.showtimeId;
            try {
              const seats = await request(API_PATHS.showtimeSeats(id), { token: authToken });
              return mergeSeatAvailability(showtime, seats);
            } catch (error) {
              if (error instanceof ApiError && error.status === 401) throw error;
              errors.push(`Seats for showtime #${id}: ${error.message}`);
              return { ...showtime, reservedSeats: null, availableSeats: null };
            }
          }));
          setShowtimes(enriched);
        } catch (error) {
          setShowtimes([]);
          errors.push(`Showtimes: ${error.message}`);
        }
      } else {
        setShowtimes([]);
        errors.push(`Showtimes: ${showtimesResult.reason.message}`);
      }

      if (reservationsResult.status === 'fulfilled') {
        try {
          setReservations(
            getList(reservationsResult.value, 'Reservations').map(normalizeReservation)
          );
          setReservationsFailed(false);
          setReservationsError('');
        } catch (error) {
          setReservations([]);
          setReservationsFailed(true);
          setReservationsError(error.message);
          errors.push(`Reservations: ${error.message}`);
        }
      } else {
        setReservations([]);
        setReservationsFailed(true);
        setReservationsError(reservationsResult.reason.message);
        errors.push(`Reservations: ${reservationsResult.reason.message}`);
      }

      if (profileResult.status === 'fulfilled') {
        if (profileResult.value && typeof profileResult.value === 'object') {
          setCinemaProfile(profileResult.value);
        } else {
          setCinemaProfile(null);
          errors.push('Profile: unexpected response format.');
        }
      } else {
        setCinemaProfile(null);
        errors.push(`Profile: ${profileResult.reason.message}`);
      }

      if (archiveResult.status === 'fulfilled') {
        try {
          setArchivedReservations(
            getList(archiveResult.value, 'Archived reservations').map(normalizeArchivedReservation)
          );
          setArchiveError('');
        } catch (error) {
          setArchivedReservations([]);
          setArchiveError(error.message);
          errors.push(`Archived history: ${error.message}`);
        }
      } else {
        const archiveMessage = archiveResult.reason?.message || 'Unable to load archived history.';
        setArchivedReservations([]);
        setArchiveError(archiveMessage);
        errors.push(`Archived history: ${archiveMessage}`);
      }

      setApiErrors(errors);
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        disconnect('Session expired or was revoked. Please sign in again.', 'error');
        navigate('/login', { replace: true });
      } else {
        setApiErrors([error.message]);
      }
    } finally {
      setRefreshing(false);
      setArchiveLoading(false);
      setHasLoadedArchive(true);
      setHasLoaded(true);
    }
  }, [token, disconnect, navigate]);

  useEffect(() => {
    if (token) reload(token);
  }, [token, reload]);

  function connect(newToken) {
    setSessionToken(newToken);
    setMovies([]);
    setShowtimes([]);
    setReservations([]);
    setArchivedReservations([]);
    setReservationsFailed(false);
    setReservationsError('');
    setArchiveError('');
    setArchiveLoading(true);
    setHasLoadedArchive(false);
    setCinemaProfile(null);
    setApiErrors([]);
    setHasLoaded(false);
    setToken(newToken);
  }

  /**
   * Dedicated retry action for archived reservations on /history without masking errors as empty.
   */
  async function reloadArchive() {
    if (!token || archiveLoading) return;
    setArchiveLoading(true);
    setArchiveError('');
    try {
      const payload = await guard(() =>
        request(API_PATHS.archivedReservations, { token })
      );
      setArchivedReservations(
        getList(payload, 'Archived reservations').map(normalizeArchivedReservation)
      );
      setApiErrors((prev) => prev.filter((item) => !item.startsWith('Archived history:')));
    } catch (error) {
      if (!(error instanceof ApiError && error.status === 401)) {
        setArchivedReservations([]);
        setArchiveError(error.message || 'Unable to load archived history.');
      }
    } finally {
      setArchiveLoading(false);
      setHasLoadedArchive(true);
    }
  }

  /**
   * Refreshes seat availability for a single showtime on demand from the Seats page.
   */
  async function refreshShowtimeSeats(showtimeId) {
    const seats = await guard(() =>
      request(API_PATHS.showtimeSeats(showtimeId), { token })
    );
    setShowtimes((rows) => rows.map((row) =>
      String(row.showtimeId) === String(showtimeId)
        ? mergeSeatAvailability(row, seats)
        : row
    ));
    notice(`Seat availability refreshed for showtime #${showtimeId}.`, 'success');
  }

  async function saveMovie(form, existing) {
    const payload = moviePayload(form);
    await guard(() => request(
      existing ? `${API_PATHS.movies}/${existing.id}` : API_PATHS.movies,
      { token, method: existing ? 'PUT' : 'POST', body: payload }
    ));
    await reload();
    notice(existing ? 'Movie updated successfully.' : 'Movie created successfully.', 'success');
  }

  async function deleteMovie(movie) {
    await guard(() => request(`${API_PATHS.movies}/${movie.id}`, {
      token,
      method: 'DELETE',
    }));
    await reload();
    notice('Movie deleted.', 'success');
  }

  async function archiveMovie(movie, archived) {
    await guard(() => request(API_PATHS.movieArchive(movie.id), {
      token,
      method: 'PATCH',
      body: { archived },
    }));
    await reload();
    notice(
      archived
        ? 'Movie archived. Future active showtimes were deactivated without cancelling bookings.'
        : 'Movie restored to active catalog.',
      'success'
    );
  }

  async function purgeMovie(movie) {
    const result = await guard(() => request(API_PATHS.moviePurge(movie.id), {
      token,
      method: 'POST',
    }));
    await reload();
    notice(
      `Movie purged permanently (${result?.deletedShowtimesCount ?? 0} showtimes removed, ${result?.archivedReservationsCount ?? 0} historical bookings preserved).`,
      'success'
    );
  }

  async function changePoster(movie, action, file) {
    if (action !== 'delete') {
      validatePosterFile(file);
    }

    const body = action === 'delete' ? undefined : new FormData();
    // MoviePosterController expects multipart form part named "file".
    if (body) body.append('file', file);

    await guard(() => request(API_PATHS.moviePoster(movie.id), {
      token,
      method: action === 'delete' ? 'DELETE' : action === 'replace' ? 'PUT' : 'POST',
      body,
    }));

    // Increment revision so <img> URLs bust the browser cache after replace/delete.
    setPosterVersion((v) => v + 1);
    await reload();
    notice(action === 'delete' ? 'Poster removed.' : 'Poster saved.', 'success');
  }

  async function saveShowtime(form, existing) {
    const payload = showtimePayload(form);
    await guard(() => request(
      existing ? `${API_PATHS.showtimes}/${existing.showtimeId}` : API_PATHS.showtimes,
      { token, method: existing ? 'PUT' : 'POST', body: payload }
    ));
    await reload();
    notice(existing ? 'Showtime updated successfully.' : 'Showtime scheduled successfully.', 'success');
  }

  async function toggleShowtime(showtime) {
    const id = showtime.showtimeId;
    const active = !showtime.active;
    await guard(() => request(API_PATHS.showtimeStatus(id), {
      token,
      method: 'PATCH',
      body: { active },
    }));
    await reload();
    notice(`Showtime ${active ? 'activated' : 'deactivated'}.`, 'success');
  }

  async function updateShowtimePrice(showtime, rawPrice) {
    const id = showtime.showtimeId;
    const payload = pricePayload(rawPrice);
    await guard(() => request(API_PATHS.showtimePrice(id), {
      token,
      method: 'PATCH',
      body: payload,
    }));
    await reload();
    notice('Ticket price updated for future bookings. Existing booking totals remain unchanged.', 'success');
  }

  async function deleteShowtime(showtime) {
    const id = showtime.showtimeId;
    await guard(() => request(API_PATHS.showtimeById(id), {
      token,
      method: 'DELETE',
    }));
    await reload();
    notice('Completed showtime permanently deleted (historical records preserved).', 'success');
  }

  async function saveProfile(form) {
    const payload = profilePayload(form);
    const updated = await guard(() => request(API_PATHS.profile, {
      token,
      method: 'PUT',
      body: payload,
    }));
    setCinemaProfile(updated);
    notice('Cinema profile updated.', 'success');
    return updated;
  }

  /**
   * Marks a CONFIRMED reservation as PAID through PUT /api/reservations/{id}/paid.
   * Always reloads committed state from the backend rather than mutating locally.
   */
  async function payReservation(reservation) {
    const id = reservation.reservationId ?? reservation.id;
    if (String(reservation.status).toUpperCase() !== 'CONFIRMED') {
      throw new Error('Only confirmed reservations can be marked paid.');
    }
    if (payingReservationId) {
      throw new Error('Another payment update is already in progress.');
    }

    const path = API_PATHS.markPaid(id);
    if (!path || !API_PATHS.markPaidMethod) {
      throw new Error('Invalid reservation identifier.');
    }

    setPayingReservationId(id);
    try {
      await guard(() => request(path, { token, method: API_PATHS.markPaidMethod }));
      await reload();
      notice('Reservation marked as paid.', 'success');
    } catch (error) {
      notice(`Payment not updated: ${error.message}`, 'error');
      throw error;
    } finally {
      setPayingReservationId(null);
    }
  }

  async function cancelReservation(reservation, reason) {
    const id = reservation.reservationId ?? reservation.id;
    if (String(reservation.status).toUpperCase() !== 'CONFIRMED') {
      throw new Error('Only unpaid CONFIRMED reservations can be cancelled.');
    }
    const path = API_PATHS.cancelReservation(id);
    if (!path) {
      throw new Error('Invalid reservation identifier.');
    }
    setPayingReservationId(id);
    try {
      await guard(() => request(path, {
        token,
        method: 'POST',
        body: { reason: reason || null },
      }));
      await reload();
      notice('Reservation cancelled and seats released.', 'success');
    } catch (error) {
      notice(`Cancellation failed: ${error.message}`, 'error');
      throw error;
    } finally {
      setPayingReservationId(null);
    }
  }

  if (!sessionReady) {

  return (

    <div className="min-h-screen flex items-center justify-center">

      <p>Restoring your session...</p>

    </div>

  );
}

  return (
    <>
      <Routes>
        <Route
          path="/login"
          element={
            isAuthenticated
              ? <Navigate to="/" replace />
              : <Login
                  onLogin={connect}
                  notice={notice}
                  registrationDraftRef={registrationDraftRef}
                />
          }
        />
        <Route
          path="/register"
          element={
            isAuthenticated
              ? <Navigate to="/" replace />
              : <Register
                notice={notice}
                registrationDraftRef={registrationDraftRef}
              />
          }
        />
        <Route path="/verify-email" element={<VerifyEmail notice={notice} />} />
        <Route path="/resend-verification" element={<ResendVerification notice={notice} />} />
        <Route path="/forgot-password" element={<ForgotPassword notice={notice} />} />
        <Route
          path="/reset-password"
          element={
            <ResetPassword
              notice={notice}
              onPasswordResetSuccess={() => disconnect()}
            />
          }
        />
        <Route
          path="/*"
          element={
            !isAuthenticated ? (
              <Navigate to="/login" replace state={{ from: `${pathname}${search || ''}` }} />
            ) : (
              <Layout
                onSendChat={sendChatMessage}
                logout={signOut}
                query={query}
                setQuery={setQuery}
                notice={notice}
                refresh={() => reload()}
                refreshing={refreshing}
                cinemaName={cinemaProfile?.name}
                cinemaEmail={cinemaProfile?.email}
              >
                {apiErrors.length > 0 && (
                  <section className="api-error-panel" role="alert">
                    <div className="api-error-text">
                      <AlertCircle size={20} />
                      <div>
                        <strong>Some cinema data could not be loaded</strong>
                        <ul>{apiErrors.map((err, i) => <li key={i}>{err}</li>)}</ul>
                      </div>
                    </div>
                    <button
                      type="button"
                      className="outline-button"
                      onClick={() => reload()}
                      disabled={refreshing}
                    >
                      <RefreshCw size={16} className={refreshing ? 'spin' : ''} /> Retry
                    </button>
                  </section>
                )}

                {!hasLoaded ? (
                  <div className="api-loading-state" role="status">
                    <RefreshCw size={22} className="spin" /> Loading cinema workspace…
                  </div>
                ) : (
                  <Routes>
                    <Route
                      path="/"
                      element={
                        <Dashboard
                          movies={movies}
                          showtimes={showtimes}
                          reservations={reservations}
                          reservationsAvailable={!reservationsFailed}
                          query={query}
                        />
                      }
                    />
                    <Route
                      path="/movies"
                      element={
                        <Movies
                          movies={movies}
                          query={query}
                          posterVersion={posterVersion}
                          onSave={saveMovie}
                          onDelete={deleteMovie}
                          onArchive={archiveMovie}
                          onPurge={purgeMovie}
                          onPoster={changePoster}
                          notice={notice}
                        />
                      }
                    />
                    <Route
                      path="/showtimes"
                      element={
                        <Showtimes
                          showtimes={showtimes}
                          movies={movies}
                          query={query}
                          onSave={saveShowtime}
                          onToggle={toggleShowtime}
                          onUpdatePrice={updateShowtimePrice}
                          onDelete={deleteShowtime}
                          notice={notice}
                        />
                      }
                    />
                    <Route
                      path="/seats"
                      element={
                        <Seats
                          showtimes={showtimes}
                          movies={movies}
                          query={query}
                          onRefreshSeats={refreshShowtimeSeats}
                        />
                      }
                    />
                    <Route
                      path="/reservations"
                      element={
                        <Reservations
                          reservations={reservations}
                          archivedReservations={archivedReservations}
                          archiveError={archiveError}
                          archiveLoading={archiveLoading}
                          showtimes={showtimes}
                          query={query}
                          onPay={payReservation}
                          onCancel={cancelReservation}
                          hasLoadError={reservationsFailed}
                          onRetry={() => reload()}
                          payingReservationId={payingReservationId}
                        />
                      }
                    />
                    <Route
                      path="/history"
                      element={
                        <History
                          reservations={reservations}
                          archivedReservations={archivedReservations}
                          showtimes={showtimes}
                          query={query}
                          reservationsError={reservationsError}
                          archiveError={archiveError}
                          archiveLoading={archiveLoading}
                          hasLoadedArchive={hasLoadedArchive}
                          refreshing={refreshing}
                          onRefresh={() => reload()}
                          onRetryArchive={reloadArchive}
                        />
                      }
                    />
                    <Route
                      path="/profile"
                      element={
                        <Profile
                          profile={cinemaProfile}
                          loading={refreshing && !cinemaProfile}
                          onSaveProfile={saveProfile}
                          onReload={() => reload()}
                          notice={notice}
                        />
                      }
                    />
                    <Route path="*" element={<Navigate to="/" replace />} />
                  </Routes>
                )}
              </Layout>
            )
          }
        />
      </Routes>

      {toast && (
        <div className={`toast ${toast.type}`} role="status" aria-live="polite">
          <span>
            {toast.type === 'error' ? <AlertCircle size={20} /> : <CheckCircle2 size={20} />}
          </span>
          <p>{toast.message}</p>
          <button type="button" onClick={() => setToast(null)} aria-label="Dismiss notification">
            <X size={18} />
          </button>
        </div>
      )}
    </>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <Workspace />
    </BrowserRouter>
  );
}
