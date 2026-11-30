# `frontend/src/lib/api.js` — Centralized REST Client & Normalization

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/lib/api.js`
- **විසඳන ගැටලුව:** සියලු HTTP API routes, JWT Authorization header, FormData vs JSON handling, Spring error parsing, DTO validation, සහ `Asia/Colombo` දින/වේලා ගණනය කිරීම් එක් ස්ථානයක තබා ගනී. Pages වල hardcoded `:8082` URLs විසිරී යෑම වළක්වයි.

## 2. Imports / Exports & Linked Files
- **Exports:** `API_PATHS`, `ApiError`, `request`, `getList`, `registerPayload`, `register`, `login`, `moviePayload`, `profilePayload`, `showtimePayload`, `validatePosterFile`, `money`, `todayInColombo`, `niceDate`, `niceDateParts`, `niceDateTime`, `shortTime`, `isUpcomingShowtime`, `normalizeShowtime`, `mergeSeatAvailability`, `normalizeReservation`.
- **Linked Files:** `App.jsx`, `Register.jsx`, `Login.jsx`, `Dashboard.jsx`, `Movies.jsx`, `Showtimes.jsx`, `Seats.jsx`, `Reservations.jsx`, `Profile.jsx`, `UI.jsx`, `api.test.js`.

## 3. ප්‍රධාන Functions, Constants & Data Shapes
- `API_PATHS` (`Object.freeze`): සෑම backend controller endpoint එකටම relative `/api/...` paths (`register: '/api/auth/register'` ඇතුළුව).
- `ApiError(message, status, fieldErrors)`: HTTP status code (`400`, `401`, `404`, `409`) සහ Spring field validation map එක රඳවා ගනී; network fail වූ විට `'Unable to reach the server. Please check your connection and try again.'` පෙන්වයි.
- `request(path, { token, method, body, headers, signal })`: Fetch wrapper.
- `registerPayload`, `register`, `login`, `moviePayload`, `showtimePayload`, `profilePayload`, `validatePosterFile`: Backend DTO නීති වලට ගැලපෙන client-side validators සහ API helpers (`registerPayload` මඟින් `confirmPassword` server වෙත යැවීමෙන් වළක්වයි).

## 4. User Interaction & Error Flow (Code Reference)
```js
if (body !== undefined && !(body instanceof FormData)) {
  headers['Content-Type'] = 'application/json';
}
```
1. Page එකක් form එකක් submit කළ විට `request()` JWT token එක `Authorization: Bearer ...` ලෙස යොදයි.
2. Spring Boot 400 validation error map එකක් (`{ "title": "Movie title is required" }`) එවූ විට `extractErrorDetails()` එම field messages එකතු කර `ApiError` එකක් ලෙස throw කරයි:
```js
const fieldMessages = Object.entries(result)
  .filter(([, value]) => typeof value === 'string' && value.trim())
  .map(([, value]) => value.trim());
```
3. `mergeSeatAvailability(showtime, seats)` මඟින් `GET /api/showtimes/{id}/seats` response එකේ `reservedSeats` array එක නොමැති නම් එය `null` ලෙස තබයි.

## 5. Non-Obvious Decisions (WHY?)
- **FormData `Content-Type` නොදැමීම:** Multipart boundary browser එක ස්වයංක්‍රීයව එක් කරයි; අතින් `multipart/form-data` ලිව්වොත් Spring `MultipartFile` parse fail වේ.
- **Colombo `+05:30` Offset:** Spring `ShowtimeService` සහ `Reservation.onCreate()` `Asia/Colombo` භාවිතා කරන බැවින් `niceDate`, `niceDateTime`, `isUpcomingShowtime` සහ `todayInColombo` browser timezone මත රඳා නොසිට `+05:30` භාවිතා කරයි.
- **`configuredApiPath` regex:** JWT tokens කිසිවිටෙකත් external host එකකට නොයැවීමට `/api/...` relative paths පමණක් අවසර දෙයි.

## 6. Sample Input -> Request -> Response -> Output
- Input: `moviePayload({ title: "Dune", description: "", durationMinutes: "166" })` -> `{ title: "Dune", description: "", durationMinutes: 166 }` -> `POST /api/movies` -> `201 Created` `MovieResponse`.

## 7. Run, Test & Debug
- Unit tests: `cd frontend && npm test` (9 tests in `api.test.js` verify `request`, `API_PATHS`, `registerPayload`, `register` 201/409/network, `login`, validators, Colombo dates).
- Debug: API error ආවොත් DevTools -> Network -> Response JSON බලන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `API_PATHS.markPaid('123')` output කුමක්දැයි `api.js` බලා කියන්න (`null`). (2) `niceDate('2026-11-29')` හි `T12:00:00+05:30` භාවිතා කරන්නේ ඇයි?
- **Q1:** `getList()` unknown object එකකදී `[]` return නොකර error throw කරන්නේ ඇයි? **A:** API contract එක බිඳී ඇති විට database එක හිස් යැයි වැරදියට නොපෙන්වීමට.
- **Q2:** `extractErrorDetails` Spring `GlobalExceptionHandler` සමඟ සම්බන්ධ වන්නේ කෙසේද? **A:** `MethodArgumentNotValidException` `Map<String, String>` return කරන බැවින් එම keys කියවීමටය.
- **Q3:** `mergeSeatAvailability` හි `reservedSeats` නැති විට `[]` නොදමන්නේ ඇයි? **A:** නොදන්නා ආසන හිස් (available) ලෙස පෙන්වීම අවදානම් බැවිනි.
