# `frontend/src/App.jsx` — Application Coordinator & Auth Route Guard

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/App.jsx`
- **විසඳන ගැටලුව:** JWT authentication session (`cine_token`), strict public/protected routing, සියලු REST data loading (`reload`), API mutations + `401` expiry guard, සහ direct error/retry UI මධ්‍යගතව පාලනය කරයි. Preview/demo fallback නොමැත.

## 2. Imports / Exports & Linked Files
- Imports: `react-router` (`BrowserRouter`, `Routes`, `Route`, `Navigate`, `useLocation`, `useNavigate`), `Layout`, සියලු පිටු (`Login`, `Register`, `Dashboard`, `Movies`, `Showtimes`, `Seats`, `Reservations`, `Profile`), `api.js`.
- Exports: default `App` (`<BrowserRouter><Workspace/></BrowserRouter>`) සහ named exports `Workspace`, `resolveRouteRedirect`.

## 3. ප්‍රධාන State & Route Protection (`resolveRouteRedirect`)
- `token` (`string`): Safe `readStoredToken()` (`cine_token`); `isAuthenticated = Boolean(token)`
- `movies`, `showtimes`, `reservations`, `reservationsFailed`, `cinemaProfile`, `posterVersion`
- `apiErrors` (`string[]`), `refreshing` (`boolean`), `hasLoaded` (`boolean`), `toast`, `payingReservationId`
- **Route Protection Rules:**
  - `/login` සහ `/register`: Sign in වී ඇත්නම් (`isAuthenticated`) `<Navigate to="/" replace />` මඟින් Dashboard වෙත යවයි.
  - Protected routes (`/`, `/movies`, `/showtimes`, `/seats`, `/reservations`, `/profile`): `!isAuthenticated` නම් `<Navigate to="/login" replace state={{ from: pathname + search }} />` මඟින් Login වෙත යවයි.

## 4. User Interaction & API Flow
1. **Login (`connect(newToken)`):** `sessionStorage` හි JWT තබා state reset කර (`setMovies([])`, `setHasLoaded(false)`) `reload(token)` අමතයි.
2. **Data Load (`reload()`):**
```js
const [moviesResult, showtimesResult, reservationsResult, profileResult] =
  await Promise.allSettled([ ... ]);
```
   - ඉන්පසු සෑම showtime එකකටම `API_PATHS.showtimeSeats(id)` call කර `mergeSeatAvailability()` යොදයි.
   - `reservationsResult` fail වුවහොත් `reservationsFailed = true` කර `Reservations` හි Retry alert පෙන්වයි.
   - ඕනෑම request එකකින් `401` ආවොත් `disconnect()` + `/login` redirect වේ.
3. **Protected Actions (`guard()`):** `saveMovie`, `deleteMovie`, `changePoster`, `saveShowtime`, `toggleShowtime`, `saveProfile`, `payReservation` සියල්ල `guard()` තුළ run වී `401` catch කරයි; සාර්ථක write එකකින් පසු `await reload()` මඟින් committed DB records නැවත load කරයි.
4. **Sign Out (`disconnect()`):** `cine_token` සහ සියලු arrays/profile (`[]`/`null`) ඉවත් කර `/login` වෙත යොමු වේ.

## 5. Non-Obvious Decisions
- `Promise.allSettled` භාවිතා කරන්නේ එක් API endpoint එකක් fail වුවද අනෙක් කොටස් සහ සම්පූර්ණ `apiErrors` list එක Retry බොත්තම සමඟ පෙන්වීමටයි.
- SSR tests වල crash නොවී run වීමට `readStoredToken` / `writeStoredToken` `sessionStorage` existence check කරයි.

## 6. Sample Transition
Unauthenticated -> opens `/reservations` -> redirects `/login` (`state.from`) -> signs in -> `connect(jwt)` -> returns `/reservations` & `reload()` loads real records.

## 7. Run & Debug
- `render.test.js` හි `<Workspace />` + `resolveRouteRedirect` tests මඟින් unauthenticated `/` හා authenticated `/login`, `/register` ආරක්ෂාව ස්වයංක්‍රීයව පරීක්ෂා කෙරේ (`npm test`).

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `App.jsx` හි `state.from` query string (`${pathname}${search}`) රැකගන්නේ ඇයි? (2) `guard()` function එකේ `401` check එක කියවන්න.
- **Q1:** Preview/sample mode ඉවත් කළේ ඇයි? **A:** Production workspace එකේ fake data සත්‍ය දත්ත ලෙස පැටලීම වැළැක්වීමට හා සෘජුවම Spring Boot API භාවිත කිරීමටය.
- **Q2:** Already logged-in manager කෙනෙක් `/register` URL එක browser හි type කළහොත් කුමක් වේද? **A:** Dashboard (`/`) වෙත redirect වේ.
- **Q3:** `disconnect()` call කළ විට arrays clear කරන්නේ ඇයි? **A:** Sign out වූ පසු පෙර manager ගේ දත්ත memory තුළ ඉතිරි නොවීමටය.
