# `frontend/src/lib/api.test.js` — API Helper Unit Tests

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/lib/api.test.js`
- **විසඳන ගැටලුව:** Browser හෝ backend server start නොකර `api.js` හි route paths, registration validation (`confirmPassword` ඉවත් කිරීම ඇතුළුව), duplicate-email `409`/network error handling, `login()` validation, Colombo date math, සහ Spring error parsing නිවැරදිව වැඩ කරන බව ස්වයංක්‍රීයව තහවුරු කරයි.

## 2. Imports & Linked Files
- `node:test`, `node:assert/strict` (Node.js built-in test framework)
- Imports functions from `./api.js`

## 3. Test Cases (9 Tests in `api.test.js`)
1. `API_PATHS` verified paths (`register`, `login`, `movies`, `showtimes`, `profile`, `reservations`, `markPaid`) සහ invalid UUID rejection (`'not-a-uuid'` -> `null`).
2. `registerPayload`: Required fields (`name`, `email`, `password`), blank `address -> null`, valid email/length limits, password mismatch rejection, සහ outgoing JSON හි `confirmPassword` **නොමැති බව** තහවුරු කිරීම.
3. `register()`: Mocked `fetch` මඟින් `201 Created`, `409 Conflict` (`"This email is already registered"`), සහ network failure cleanly handle කිරීම.
4. `login()`: Email/password client validation + `200` JWT extraction.
5. `request()`: Spring `MethodArgumentNotValidException` map (`{ title: ..., durationMinutes: ... }`) parse කිරීම.
6. `mergeSeatAvailability`: Unknown seats `null` ලෙස තබාගැනීම.
7. `moviePayload`, `showtimePayload`, `profilePayload`: DTO validation errors throw කිරීම.
8. `niceDate`, `isUpcomingShowtime`: `+05:30` `Asia/Colombo` comparisons.
9. `getList`, `normalizeReservation`: DTO mapping සහ invalid shape rejection.

## 4. Flow
`globalThis.fetch` mock කර `register()` / `login()` / `request()` run කර, `finally` block එකේදී original `fetch` restore කරයි.

## 5. Non-Obvious Decisions
- Heavy testing frameworks (`jest`, `vitest`) install නොකර Node v26 built-in `node:test` භාවිතා කර ඇත.

## 6. Sample Assertion
`assert.equal('confirmPassword' in sentBody, false);`

## 7. Run & Debug
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/frontend
npm test
```
Expected: 9 tests pass in `api.test.js` (මුළු `npm test` = 12/12 tests).

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `validatePosterFile` සඳහා mock `{ type: 'application/pdf', size: 100 }` fail වන test එකක් ලියා බලන්න.
- **Q1:** `finally { globalThis.fetch = originalFetch; }` අවශ්‍ය ඇයි? **A:** Test fail වුවද අනෙක් tests සඳහා `fetch` restore වීමට.
- **Q2:** Mocked unit test එකකින් backend server connection verify වේද? **A:** නැත, එය frontend validation හා error parsing logic පමණක් test කරයි; integration testing සඳහා real backend run කළ යුතුය.
- **Q3:** `api.js` හි `import.meta.env ?? {}` දැමුවේ ඇයි? **A:** Vite නොමැතිව Node.js වලින් `api.js` import කරන විට crash නොවීමට.
