# 07 — ප්‍රායෝගික පාඩම් 15 (Workflow-First Hands-On Lessons)

මෙම පාඩම් 15 සැලසුම් කර ඇත්තේ **කේතය කටපාඩම් නොකර**, සෑම පාඩමකදීම එක් සැබෑ පරිශීලක ක්‍රියාවක් (User Action) ඔස්සේ React, API, Spring Boot, PostgreSQL, Kafka සහ gRPC ගමන් මග trace කර ඉගෙන ගැනීමටය.

---

## පාඩම 1 — සමස්ත පද්ධතිය, Manager Registration සහ Login ප්‍රවාහය
- **Big Picture:** Cinema Manager app (`:5173` -> `:8082`) vs Fan Customer app. Cinema DB තනි hall එකක (Screen 01) සත්‍ය මූලාශ්‍රයයි; Manager ගිණුම් කිහිපයක්ම එකම hall එක පරිපාලනය කරයි.
- **User Story:** නව Manager `/register` හි account සාදා (`confirmPassword` backend වෙත නොයවයි), `/login` හි prefilled email + password ගසා Sign in වී workspace වෙත ඇතුළු වෙයි.
- **Trace:** `Register.jsx` (`executeRegistration`) -> `api.js` (`registerPayload`, `register`) -> `POST /api/auth/register` -> `AuthController` -> `AuthService` (`cinema` table) -> `/login` -> `POST /api/auth/login` -> `JwtService` -> `App.jsx` (`connect`, `reload`).
- **කියවිය යුතු ගොනු:** [Workflow 12](./workflows/12_MANAGER_REGISTRATION_SI.md), [Workflow 01](./workflows/01_MANAGER_LOGIN_LOGOUT_SI.md), [Register.jsx Guide](./files/src_pages_Register_jsx_SI.md), [Login.jsx Guide](./files/src_pages_Login_jsx_SI.md), [App.jsx Guide](./files/src_App_jsx_SI.md).
- **Run & Observe:** `npm run dev` -> `/register` fill කර submit -> Network tab හි `POST /api/auth/register` payload (no `confirmPassword`, `201`) සහ පසුව `/login` `200 { accessToken }` + `sessionStorage['cine_token']` බලන්න.
- **Safe Micro-Exercise:** `Register.jsx` හි button text `"Create manager account"` කියවා, browser හි අක්ෂර 6ක password එකක් ගසා client-side check trigger වන හැටි බලන්න.
- **Quiz:** (1) `POST /api/auth/register` JWT token එකක් දෙයිද? **පිළිතුර:** නැත, `CinemaResponse` පමණක් දෙන බැවින් `/login` කළ යුතුය. (2) JWT token තබන්නේ කොහේද? **පිළිතුර:** `sessionStorage` (`cine_token`).

## පාඩම 2 — Protected Route Guards, Error Retry සහ 401 Session Expiry
- **Big Picture:** Unauthenticated visitor කෙනෙක් `/login` හා `/register` වලට පමණක් සීමා වන අතර, backend offline විට කිසිවිටෙකත් fake/demo data නොපෙන්වා Retry UI පෙන්වයි.
- **User Story:** JWT expired වූ පසු Manager Movie button එකක් click කරයි; app එක auto logout වී `/login` වෙත යවයි.
- **Trace:** `App.jsx` (`guard`) -> `api.js` (`request` throws `ApiError(..., 401)`) -> `disconnect()` -> `navigate('/login')`.
- **ගොනු:** [05_API_AND_AUTH_SI.md](./05_API_AND_AUTH_SI.md), [api.js Guide](./files/src_lib_api_js_SI.md).
- **Micro-Exercise:** Browser DevTools Storage හි `cine_token` අගය `"badtoken"` ලෙස edit කර Refresh icon click කර 401 redirect නිරීක්ෂණය කරන්න.
- **Quiz:** 401 ආවිට token සහ cinema state clear වන්නේ කුමන function එකෙන්ද? **පිළිතුර:** `App.jsx` හි `disconnect()`.

## පාඩම 3 — Dashboard Metrics සහ `Asia/Colombo` Timezone නිරවද්‍යතාව
- **Big Picture:** Server හි `Asia/Colombo` (+05:30) භාවිතා වන බැවින් browser timezone වෙනස් වුවද දින shift නොවීම.
- **User Story:** Manager Dashboard open කර "Upcoming screenings" සහ "Seat occupancy %" බලයි.
- **Trace:** `Dashboard.jsx` (`knownShowtimes`, `isUpcomingShowtime`, `niceDateParts`) -> `api.js`.
- **ගොනු:** [Dashboard.jsx Guide](./files/src_pages_Dashboard_jsx_SI.md), [api.test.js](./files/src_lib_api_test_js_SI.md).
- **Micro-Exercise:** `api.test.js` හි `Asia/Colombo` test එක run කර (`npm test`) pass වන හැටි බලන්න.
- **Quiz:** `/seats` API fail වුවහොත් Dashboard Reserved Seats කුමක් පෙන්වයිද? **පිළිතුර:** `"—"` (`0` නොවේ).

## පාඩම 4 — Movie Create & Validation Errors (`Map<String, String>`)
- **Big Picture:** Spring Boot `@Valid` field errors UI එකේ නිවැරදිව පෙන්වීම.
- **User Story:** Manager Title හිස්ව හෝ description අකුරු 500ට වැඩියෙන් දමා movie save කිරීමට උත්සාහ කරයි.
- **Trace:** `Movies.jsx` (`save`) -> `App.jsx` (`saveMovie`) -> `moviePayload` -> `POST /api/movies` -> `MovieController` -> `GlobalExceptionHandler.handleValidationErrors` -> `api.js` (`extractErrorDetails`).
- **ගොනු:** [Workflow 02](./workflows/02_MOVIE_CREATE_EDIT_POSTER_SI.md), [Movies.jsx Guide](./files/src_pages_Movies_jsx_SI.md).
- **Micro-Exercise:** `Movies.jsx` හි description box එකේ text type කරන විට live `(N/500)` counter වැඩ කරන ආකාරය බලන්න.
- **Quiz:** `MovieRequest.java` හි `title` උපරිම දිග කීයද? **පිළිතුර:** `150`.

## පාඩම 5 — Movie Poster Upload, Replace, Delete & Browser Cache Busting
- **Big Picture:** Binary images (`BYTEA`) PostgreSQL `movie_image` table එකේ තබා public URL `/api/movies/{id}/poster` මඟින් serve කිරීම.
- **User Story:** Manager movie card එකේ "Poster" click කර JPEG file එකක් preview බලා upload කරයි; පසුව replace කරයි.
- **Trace:** `Movies.jsx` (`savePoster`) -> `FormData.append('file', file)` -> `MoviePosterController` -> `MoviePosterService` (`ImageIO`) -> `MovieCatalogRefreshService` -> `App.jsx` (`setPosterVersion(v+1)`).
- **ගොනු:** [UI.jsx Guide](./files/src_components_UI_jsx_SI.md), [Workflow 02](./workflows/02_MOVIE_CREATE_EDIT_POSTER_SI.md).
- **Micro-Exercise:** Poster modal එකේ PDF file එකක් select කර client-side check trigger වන ආකාරය බලන්න.
- **Quiz:** Multipart form part නම කුමක් විය යුතුද? **පිළිතුර:** `"file"`.

## පාඩම 6 — Movie Delete සහ PostgreSQL Foreign Key (`409 Conflict`)
- **Big Picture:** Showtime හෝ poster එකක් ඇති movie එකක් අත්වැරදීමකින් delete වීම database මට්ටමෙන් වැළැක්වීම.
- **User Story:** Manager movie delete button click කර `ConfirmModal` confirm කරයි.
- **Trace:** `Movies.jsx` (`confirmDeleteMovie`) -> `DELETE /api/movies/{id}` -> `MovieService.deleteMovie` -> `GlobalExceptionHandler.handleDatabaseConflict` (`409`).
- **ගොනු:** [Movies.jsx Guide](./files/src_pages_Movies_jsx_SI.md).
- **Quiz:** Poster ඇති movie එකක් delete කිරීමට පෙර කළ යුත්තේ කුමක්ද? **පිළිතුර:** පළමුව poster remove කිරීම (`DELETE /api/movies/{id}/poster`).

## පාඩම 7 — Showtime Schedule, Filters & Single-Hall Overlap Prevention
- **Big Picture:** එක hall එකක් පමණක් ඇති නිසා `[start, end)` කාල පරාස ගැටීම `ShowtimeService` නවත්වයි.
- **User Story:** Manager date සහ movie filters භාවිතා කර නව screening එකක් create කිරීමට උත්සාහ කරයි.
- **Trace:** `Showtimes.jsx` -> `showtimePayload` -> `POST /api/showtimes` -> `ShowtimeService.validateNoOverlap` (`409`) -> `CatalogAfterCommitListener`.
- **ගොනු:** [Workflow 03](./workflows/03_SHOWTIME_CREATE_UPDATE_STATUS_SI.md), [Showtimes.jsx Guide](./files/src_pages_Showtimes_jsx_SI.md).
- **Micro-Exercise:** `Showtimes` filter bar එකෙන් movie එකක් තෝරා table update වන හැටි බලන්න.
- **Quiz:** Back-to-back showtimes (13:00 අවසන් වී 13:00 ආරම්භ) overlap ලෙස සලකයිද? **පිළිතුර:** නැත, `newStart.isBefore(existingEnd) && newEnd.isAfter(existingStart)` අනුව back-to-back වලට අවසර ඇත.

## පාඩම 8 — Showtime Edit Locks & Active Status Toggle (`PATCH`)
- **Big Picture:** Ticket book කළ පසු customer ගේ මිල හෝ වේලාව වෙනස් නොවීමට backend guard කිරීම.
- **User Story:** Confirmed tickets ඇති showtime එකක් edit කිරීමට හෝ deactivate කිරීමට උත්සාහ කරයි.
- **Trace:** `Showtimes.jsx` (`editingHasCommittedSeats`, `ConfirmModal`) -> `PUT /api/showtimes/{id}` or `PATCH /api/showtimes/{id}/status`.
- **ගොනු:** [Showtimes.jsx Guide](./files/src_pages_Showtimes_jsx_SI.md).
- **Quiz:** Booked showtime එකක `totalSeats` වෙනස් කළ හැකි සීමාව කුමක්ද? **පිළිතුර:** `highestReservedSeat` ට අඩු නොවිය යුතුය.

## පාඩම 9 — Read-Only Seat Grid & Large Hall Pagination
- **Big Picture:** Cinema Manager view-only; Fan app interactive selection.
- **User Story:** Manager `/seats?showtime=1` හි ආසන තත්ත්වය බලා "Refresh seats" click කරයි.
- **Trace:** `Seats.jsx` (`visibleRows`, `booked` `Set`) -> `App.jsx` (`refreshShowtimeSeats`) -> `GET /api/showtimes/{id}/seats`.
- **ගොනු:** [Workflow 04](./workflows/04_VIEW_SEATS_SI.md), [Seats.jsx Guide](./files/src_pages_Seats_jsx_SI.md).
- **Micro-Exercise:** `render.test.js` හි `totalSeats: 600` test case කියවා `npm test` run කරන්න.
- **Quiz:** `reservedSeats` array නොමැති නම් UI කුමක් කරයිද? **පිළිතුර:** Warning message පෙන්වයි (කොළ පාටින් available ලෙස නොපෙන්වයි).

## පාඩම 10 — Customer Reservation End-to-End (Fan -> Kafka -> Cinema DB)
- **Big Picture:** Async Kafka topics `reservation.requests` & `reservation.results` සහ Pessimistic DB Locking.
- **User Story:** Fan app එකෙන් customer කෙනෙක් seat 5, 6 book කරයි.
- **Trace:** Fan Backend (Intended) -> Kafka `reservation.requests` -> `ReservationKafkaConsumer` -> `ReservationService.processReservation` -> `reservation.results` + `cinema.catalog`.
- **ගොනු:** [Workflow 05](./workflows/05_CUSTOMER_RESERVATION_END_TO_END_SI.md).
- **Quiz:** `ReservationService` ticket price ගන්නේ Fan request එකෙන්ද? **පිළිතුර:** නැත, Cinema PostgreSQL `showtime.price` වලින්ම ගණනය කරයි.

## පාඩම 11 — Manager Reservations & `CONFIRMED -> PAID` Transaction
- **Big Picture:** අලුතින් එක් කළ `ReservationController` + `ManagerReservationService` හා CSV injection ආරක්ෂාව.
- **User Story:** Manager `/reservations` හි `CONFIRMED` booking එකක් "Mark paid" කර CSV download කරයි.
- **Trace:** `Reservations.jsx` -> `App.jsx` (`payReservation`) -> `PUT /api/reservations/{id}/paid` -> `ManagerReservationService.markAsPaid` (`findByIdForUpdate`) -> `reload()`.
- **ගොනු:** [Workflow 06](./workflows/06_MANAGER_RESERVATION_AND_PAYMENT_SI.md), [Reservations.jsx Guide](./files/src_pages_Reservations_jsx_SI.md).
- **Quiz:** `REJECTED` reservation එකකට `PUT .../paid` call කළහොත් ලැබෙන HTTP status කුමක්ද? **පිළිතුර:** `409 Conflict`.

## පාඩම 12 — Kafka Live Catalog Sync (`AFTER_COMMIT` & Partition Key)
- **Big Picture:** DB commit වූ පසු පමණක් `cinema.catalog` වෙත 14-field snapshot යැවීම.
- **Trace:** `CatalogRefreshRequestedEvent` -> `CatalogAfterCommitListener` -> `CatalogSnapshotService` (`REQUIRES_NEW`) -> `CatalogKafkaProducer`.
- **ගොනු:** [Workflow 08](./workflows/08_KAFKA_LIVE_CATALOG_SYNC_SI.md).
- **Quiz:** Kafka message key ලෙස `showtimeId` දැමුවේ ඇයි? **A:** එකම showtime එකේ updates ordering රැකීමට.

## පාඩම 13 — gRPC Startup Catalog Sync (`ListShowtimes` on `:9090`)
- **Big Picture:** Fan server boot වූ විට Cinema `CatalogGrpcService` වෙතින් සම්පූර්ණ catalog stream ලබා ගැනීම.
- **Trace:** Fan Client (Intended) -> `CatalogGrpcService.listShowtimes` -> `CatalogSnapshotService` -> `ShowtimeSnapshot` stream (`price` as decimal string).
- **ගොනු:** [Workflow 07](./workflows/07_GRPC_FAN_STARTUP_CATALOG_SYNC_SI.md).
- **Quiz:** Protobuf `ShowtimeSnapshot` හි `price` `double` වෙනුවට `string` කළේ ඇයි? **A:** Floating-point මුදල් වටයාමේ දෝෂ (rounding errors) වළක්වා ගැනීමට.

## පාඩම 14 — Responsive Mobile UI, Accessibility & Future n8n Seam
- **Big Picture:** `320px` සිට `1440px` දක්වා white/violet theme රැකීම සහ `N8nAssistantSeam.jsx` isolated boundary එක.
- **Trace:** `Layout.jsx` (`Ctrl+K`, drawer, bottom nav) + `index.css` + `live-data.css` + `N8nAssistantSeam.jsx`.
- **ගොනු:** [06_DESIGN_AND_RESPONSIVENESS_SI.md](./06_DESIGN_AND_RESPONSIVENESS_SI.md), [Workflow 09](./workflows/09_N8N_CHATBOT_FUTURE_SI.md).
- **Quiz:** Mobile හි toast message `bottom: 82px` කළේ ඇයි? **A:** Fixed `.mobile-bottom-nav` මත වැටීම වැළැක්වීමට.

## පාඩම 15 — Full End-to-End Integration, Debugging & Viva Readiness
- **Big Picture:** සම්පූර්ණ දිනයක ප්‍රවාහය සහ සියලු error recovery ක්‍රම.
- **ගොනු:** [Workflow 10](./workflows/10_FULL_PROJECT_STORY_SI.md), [Workflow 11](./workflows/11_ERRORS_RECOVERY_SECURITY_SI.md), [08_FRONTEND_QA_CHECKLIST_SI.md](./08_FRONTEND_QA_CHECKLIST_SI.md).
- **Final Exercise:** Docker + Backend + Frontend start කර: Login -> Add Movie -> Upload Poster -> Schedule Showtime -> Check Seats -> Dev reservation POST (Postman) -> Mark Paid -> Verify PostgreSQL & Kafka!
