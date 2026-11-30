# 00 — සම්පූර්ණ ව්‍යාපෘති විග්‍රහය සහ ක්‍රියාත්මක කිරීමේ සැලැස්ම (Repository Audit & Plan)

> **මෙම ලේඛනය:** `~/Desktop/Cine Cinema/cinema-app-cinema-side` repository එකේ සැබෑ Backend Java කේතය, Frontend React කේතය, Database schema, Kafka/gRPC කොන්ත්‍රාත් සහ Postman/README ලේඛන පරීක්ෂා කිරීමෙන් පසු සකස් කළ මූලික විග්‍රහයයි (Phase A Audit).
>
> **මූලික රීතිය:** ලේඛන (docs/Postman) සහ Java controller/DTO කේතය අතර වෙනසක් ඇත්නම්, **ධාවනය වන Java controller / DTO කේතය සත්‍ය මූලාශ්‍රය (source of truth)** ලෙස සලකනු ලැබේ.

---

## 1. වත්මන් පරිසරය සහ Repository තත්ත්වය

- **මූල නාමාවලිය (Root):** `/home/isuru-dananjaya-sampath/Desktop/Cine Cinema/cinema-app-cinema-side`
- **Frontend Stack:** React `^19.1.0`, React DOM `^19.1.0`, React Router `^7.9.0`, Lucide React `^0.500.0`, Vite `^7.1.0` (`frontend/package.json`).
- **Vite Proxy:** `/api` ඉල්ලීම් `http://localhost:8082` (හෝ `VITE_BACKEND_TARGET`) වෙත forward කරයි (`frontend/vite.config.js`).
- **Backend Stack:** Java 21, Spring Boot `4.1.2`, Gradle `9.9.1`, PostgreSQL (`jdbc:postgresql://localhost:5432/${POSTGRES_DB}`), Spring Security + JJWT `0.13.0`, Spring Kafka, Spring gRPC Server (`port 9090`).
- **Git Status (ආරම්භක):**
  - `M backend/src/main/proto/catalog.proto` (අවසාන newline වෙනසක් පමණි — **වෙනස් නොකළ යුතුය**).
  - Untracked: `.antigravity-handoff/`, `FRONTEND_FILES_CHANGED.txt`, `frontend/`.
- **Build & Runtime නිරීක්ෂණ:**
  - Node `v26.13.1` සහ npm `11.20.0` NVM හරහා ස්ථාපිතව ඇත.
  - `frontend/` තුළ `npm run build` සාර්ථකව build වේ (`dist/` නිපදවයි).
  - `eslint` package එක `frontend/package.json` හි devDependencies ලෙස ස්ථාපිත කර නැත (`eslint.config.js` පැවතියද).
  - විග්‍රහ අවස්ථාවේදී port `8082` (Backend) සහ `5432` (PostgreSQL) සක්‍රියව ධාවනය නොවූ බැවින් සජීවී HTTP integration test පසුව backend/DB තත්ත්වය අනුව පරීක්ෂා කළ යුතුය.

---

## 2. දැනට පවතින Frontend විශේෂාංග (Existing Features)

`frontend/` ව්‍යුහය (`Cine Cinema Frontend 2.6 Reservations` මට්ටම) පහත පරිදි පවතී:

1. **Design System (`src/index.css`, `src/live-data.css`):** White/light theme + violet accents (`#6655e8`), responsive sidebar (`>=931px`), tablet/mobile slide-out drawer (`<=930px`), mobile bottom nav (`<=700px`), responsive tables -> mobile cards (`<=700px`), 320px දක්වා CSS rules.
2. **Routing & State (`src/App.jsx`):** BrowserRouter routes (`/`, `/login`, `/movies`, `/showtimes`, `/seats`, `/reservations`, `/profile`), `sessionStorage.getItem('cine_token')` මඟින් Preview vs Live වෙන් කිරීම, 401 expiry redirect, error panel + retry.
3. **API Client (`src/lib/api.js`):** Centralized `request()`, `getList()`, `login()`, `showtimePayload()`, `validatePosterFile()`, `normalizeShowtime()`, `mergeSeatAvailability()`, `normalizeReservation()`.
4. **පිටු 7 (`src/pages/`):**
   - `Login.jsx`: `/api/auth/login` සමඟ JWT login.
   - `Dashboard.jsx`: Metrics 4, upcoming screenings, seat occupancy donut, latest reservations table, quick shortcuts.
   - `Movies.jsx`: Movies list/search, create/edit/delete modal, poster upload/replace/delete modal (`file` field).
   - `Showtimes.jsx`: Showtimes list/search, create/edit modal, active status toggle (`PATCH`), seats page link.
   - `Seats.jsx`: `totalSeats` සහ `seatsPerRow` අනුව read-only seat grid, horizontal scroll inside grid, seat stats, unknown-seat warning.
   - `Reservations.jsx`: Status filter tabs (`ALL`, `CONFIRMED`, `PAID`, `REJECTED`), showtime filter, sorting, CSV export (formula-injection mitigation සහිතව), details modal, payment confirmation modal (නමුත් live backend API නැති නිසා live mode හි disabled/warning).
   - `Profile.jsx`: `GET/PUT /api/cinema/profile`, shared email change warning, backend integration status cards (REST, Kafka, gRPC, n8n planned).

---

## 3. සැබෑ Backend Controllers & DTOs මත තහවුරු කළ API Routes

සැබෑ `backend/src/main/java/com/cinemaapp/cinema/` කේතය පරීක්ෂා කර සනාථ කළ routes:

### 3.1 Verified & Implemented REST Endpoints

| Group | Method & Path | Auth | Request Body / Params | Response / Status | Controller / Service |
|---|---|---|---|---|---|
| **Auth** | `POST /api/auth/register` | Public (`permitAll`) | `RegisterRequest`: `{ name, address?, email, password (8..100) }` | `201 Created` `CinemaResponse` (`409` duplicate email) | `AuthController` / `AuthService` |
| **Auth** | `POST /api/auth/login` | Public (`permitAll`) | `LoginRequest`: `{ email, password }` | `200 OK` `LoginResponse`: `{ accessToken, tokenType }` (`401` invalid) | `AuthController` / `AuthService` |
| **Profile** | `GET /api/cinema/profile` | JWT (`@AuthenticationPrincipal`) | — | `200 OK` `CinemaResponse`: `{ id, name, address, email }` | `CinemaProfileController` |
| **Profile** | `PUT /api/cinema/profile` | JWT | `UpdateCinemaProfileRequest`: `{ name, address?, email }` | `200 OK` `CinemaResponse` (`409` email collision) | `CinemaProfileController` |
| **Movies** | `GET /api/movies` | JWT | — | `200 OK` `List<MovieResponse>`: `{ id, title, description, durationMinutes, posterUrl }` | `MovieController` / `MovieService` |
| **Movies** | `GET /api/movies/{id}` | JWT | Path `id` | `200 OK` `MovieResponse` (`404` missing) | `MovieController` |
| **Movies** | `POST /api/movies` | JWT | `MovieRequest`: `{ title (<=150), description? (<=500), durationMinutes (>0) }` | `201 Created` `MovieResponse` | `MovieController` |
| **Movies** | `PUT /api/movies/{id}` | JWT | `MovieRequest` | `200 OK` `MovieResponse` (+ Kafka `cinema.catalog` refresh) | `MovieController` / `MovieService` |
| **Movies** | `DELETE /api/movies/{id}` | JWT | Path `id` | `204 No Content` (`409` if referenced by poster or showtimes) | `MovieController` / `GlobalExceptionHandler` |
| **Posters** | `POST /api/movies/{movieId}/poster` | JWT | `multipart/form-data` field `file` (JPEG/PNG/WebP `<=2MB`) | `201 Created` `MoviePosterResponse` (`409` if poster exists) | `MoviePosterController` / `MoviePosterService` |
| **Posters** | `PUT /api/movies/{movieId}/poster` | JWT | `multipart/form-data` field `file` | `200 OK` `MoviePosterResponse` (`404` if missing) | `MoviePosterController` |
| **Posters** | `DELETE /api/movies/{movieId}/poster` | JWT | Path `movieId` | `204 No Content` (`404` if missing) | `MoviePosterController` |
| **Posters** | `GET /api/movies/{movieId}/poster` | Public (`permitAll`) | Path `movieId` | `200 OK` binary image bytes (`Content-Type`, `Content-Length`) | `MoviePosterController` |
| **Showtimes** | `GET /api/showtimes` | JWT | Optional query: `date=YYYY-MM-DD`, `movieId` | `200 OK` `List<ShowtimeResponse>`: `{ id, movieId, movieTitle, showDate, showTime, endDate, endTime, price, totalSeats, seatsPerRow, active }` | `ShowtimeController` / `ShowtimeService` |
| **Showtimes** | `GET /api/showtimes/{id}` | JWT | Path `id` | `200 OK` `ShowtimeResponse` | `ShowtimeController` |
| **Showtimes** | `POST /api/showtimes` | JWT | `ShowtimeRequest`: `{ movieId, showDate, showTime, price (>0), totalSeats (>0), seatsPerRow (>0, <=totalSeats) }` | `201 Created` `ShowtimeResponse` (`400` past/invalid, `409` overlap) | `ShowtimeController` / `ShowtimeService` |
| **Showtimes** | `PUT /api/showtimes/{id}` | JWT | `ShowtimeRequest` | `200 OK` `ShowtimeResponse` (`409` overlap / locked if `CONFIRMED`/`PAID` exist / `totalSeats < highestReserved`) | `ShowtimeController` / `ShowtimeService` |
| **Showtimes** | `PATCH /api/showtimes/{id}/status` | JWT | `UpdateShowtimeStatusRequest`: `{ active: boolean }` | `200 OK` `ShowtimeResponse` (`400` reactivating past show) | `ShowtimeController` / `ShowtimeService` |
| **Seats** | `GET /api/showtimes/{id}/seats` | JWT | Path `id` | `200 OK` `ShowtimeSeatAvailabilityResponse`: `{ showtimeId, totalSeats, seatsPerRow, reservedSeats, availableSeats, active }` | `ShowtimeController` / `ShowtimeService` |
| **Dev Only** | `POST /api/dev/reservations` | JWT (`@Profile("dev")`) | `ReservationRequest` (UUID, showtimeId, customerId, customerName, seatNumbers) | `200 OK` `ReservationResultResponse` | `ReservationDevController` |
| **Dev Only** | `POST /api/dev/catalog/publish` & `/publish-live/{showtimeId}` | JWT (`@Profile("dev")`) | Snapshot JSON / `showtimeId` | `200 OK` `{ result, showtimeId, topic }` | `CatalogDevController` |

### 3.2 ලේඛන සහ සැබෑ කේතය අතර සොයාගත් නොගැලපීම් (Doc vs Code Mismatches)

1. **`DELETE /api/movies/{id}`:** පැරණි සටහන් වල මෙය අවිනිශ්චිත බව සඳහන් වුවද `MovieController.java` (lines 92–98) සහ `MovieService.java` (lines 138–146) හි එය සැබැවින්ම implement කර ඇත. Poster හෝ Showtime තිබේ නම් PostgreSQL FK constraint හේතුවෙන් `409 Conflict` ලැබේ.
2. **Multiple Manager Accounts (`AuthService.java`):** `API_TEST_CASES.md` හි "only one cinema account allowed" ලෙස තිබුණද, `AuthService.java` (lines 63–69) හි එම check එක comment out කර ඇත; එකම email පමණක් reject කරයි (multiple manager accounts වලට ඉඩ ඇත).
3. **gRPC & `publish-live` (`CatalogGrpcService.java`, `CatalogDevController.java`):** `postman/KAFKA_AND_GRPC_TESTING.md` හා `API_TEST_CASES.md` හි gRPC සහ `publish-live` "not implemented" ලෙස තිබුණද, සැබෑ Java කේතයේ `CatalogGrpcService` (port `9090`, `CatalogService.ListShowtimes`) සහ `CatalogDevController.publishLive` සම්පූර්ණයෙන් implement කර ඇත.
4. **Dev Kafka Test Topic:** සමහර සටහන් වල `cine.catalog-test` ලෙස සඳහන් වුවද `KafkaConnectionTestListener.java` භාවිතා කරන්නේ `cine.connection-test` topic එකයි (`@Profile("dev")`).
5. **Manager Reservation Endpoints (නැති APIs):** `GET /api/reservations`, `GET /api/reservations/{reservationId}`, සහ `PUT /api/reservations/{reservationId}/paid` තවම backend controllers වල **නැත** (`ReservationDevController` ඇත්තේ dev-only `POST /api/dev/reservations` පමණි).

---

## 4. හඳුනාගත් දෝෂ (Bugs) සහ අඩුපාඩු (Missing Features)

### 4.1 Frontend Bugs
1. **Spring Bean Validation Error Parsing (`src/lib/api.js`):**
   - `GlobalExceptionHandler.handleValidationErrors` HTTP 400 error return කරන්නේ `Map<String, String>` (උදා: `{"title": "Movie title is required"}`) ලෙසය — `message` field එකක් නැත.
   - දැනට `api.js` හි `request()` බලන්නේ `result.message || result.detail || result.reason || result.error` පමණි; එබැවින් validation error message සැඟවී `"Request failed (HTTP 400)."` ලෙස පමණක් පෙන්වයි.
2. **Poster Browser Caching & Broken `<img>` State (`src/components/UI.jsx`, `src/App.jsx`):**
   - Poster එකක් replace (`PUT`) හෝ delete (`DELETE`) කළ පසු URL එක තවමත් `/api/movies/{id}/poster` වන බැවින් browser cache නිසා පැරණි පින්තූරයම පෙන්විය හැක.
   - `UI.jsx` හි `onError={e => { e.currentTarget.style.display = 'none'; }}` DOM mutation එක නිසා පසුව poster එකක් upload කළද `<img>` නැවත දිස් නොවීමේ අවදානමක් ඇත.
3. **Timezone / `Asia/Colombo` Date Handling (`Dashboard.jsx`, `Reservations.jsx`, `api.js`):**
   - `Dashboard.jsx` හි `upcoming` check එක browser local timezone මත රඳා පවතී (backend එක `Asia/Colombo` භාවිතා කරයි).
   - `Reservations.jsx` CSV filename එක `new Date().toISOString().slice(0,10)` (UTC දිනය) භාවිතා කරයි.
4. **Mobile Toast Overlap (`src/index.css`):**
   - `<= 700px` mobile screens වල `.toast` (`bottom: 23px`) හා `.mobile-bottom-nav` (`bottom: 0`, `min-height: 65px`) එකිනෙක මත ගැටේ.
5. **Header Search UX & `⌘ K` (`src/components/Layout.jsx`):**
   - Search bar එකේ `⌘ K` label එක තිබුණද `Ctrl+K / Cmd+K` shortcut handler එකක් නැත.
   - `userOpen` dropdown එක Escape හෝ outside click මඟින් වැසෙන්නේ නැත.
   - `/` (Dashboard) හා `/seats` පිටු වල header search input එක ක්‍රියා නොකරයි.
6. **Touch Target Sizes (`src/index.css`):**
   - `<= 700px` mobile header icons (`.hamburger`, `.mobile-search-toggle`, `.user-button`) `40px` වන අතර නිර්දේශිත `44px` touch target ප්‍රමාණයට වඩා මඳක් කුඩාය.
7. **Unused Imports & Code Cleanup (`Dashboard.jsx`, `Seats.jsx`, `Showtimes.jsx`, `Login.jsx`):**
   - `Dashboard.jsx` හි භාවිත නොකරන imports (`Users`, `Armchair`, `SectionTitle`) ඇත; `Login.jsx` සහ `Seats.jsx` minified single-line ලෙස ලියා ඇති බැවින් beginner-friendly කියවීමට අපහසුය.

### 4.2 අඩු විශේෂාංග (Missing Features)
1. **Manager Reservation REST API & Live Integration:**
   - Backend හි `Reservation`, `ReservationSeat`, `ReservationStatus (CONFIRMED, REJECTED, PAID)`, `ReservationRepository`, `ReservationSeatRepository` සියල්ල පවතින නමුත් manager `GET /api/reservations`, `GET /api/reservations/{id}`, `PUT /api/reservations/{id}/paid` endpoints සහ DTOs නැත.
   - Frontend හි `API_PATHS.reservations` / `markPaid` defaults `null` බැවින් live reservations පිටුව අවහිර වී ඇත.
2. **Movies Form & Poster Modal UX (`Movies.jsx`):**
   - `description` textarea හි `maxLength={500}` limit හා character count නැත; modal inline error display නැත; selected poster image file preview එකක් නැත; native `window.confirm` වෙනුවට clean accessible confirm modal නැත.
3. **Showtimes Filtering & End Time (`Showtimes.jsx`):**
   - Date filter සහ Movie filter dropdown controls නැත (§3.4 අවශ්‍යතාවයකි).
   - Backend `ShowtimeResponse` ලබා දෙන `endTime` / `endDate` UI එකේ පෙන්වන්නේ නැත; booked showtime edit lock warning සහ inline error display නැත.
4. **Seats Capacity Edge Cases & Large Hall Handling (`Seats.jsx`):**
   - `0` හෝ invalid `totalSeats`/`seatsPerRow` සඳහා පැහැදිලි warning state නැත.
   - ඉතා විශාල seat maps (උදා: ආසන 1,000+) UI freeze නොවී row-pagination/windowing හරහා පෙන්වීමේ ක්‍රමයක් නැත.
   - තනි showtime එකක seat availability refresh button සහ row labels (`R1`, `R2`...) + color/shape legend වැඩිදියුණු කළ යුතුය.
5. **n8n Assistant Isolated Seam (`Layout.jsx` / `N8nAssistantSeam.jsx`):**
   - Sidebar spark card එක interactive නොවේ; future read-only seam config/component වෙන් කර "Not connected yet" panel එකක් සකස් කළ යුතුය.

---

## 5. අවදානම් සහිත වෙනස්කම් (Risky Changes — නොකළ යුතු දේ)

1. **`backend/src/main/proto/catalog.proto` සහ `CatalogGrpcService.java`:** Protobuf field numbers හෝ gRPC stream කොන්ත්‍රාත් වෙනස් නොකළ යුතුය.
2. **Kafka Topics & Contracts:** `cinema.catalog`, `reservation.requests`, `reservation.results` topics හෝ JSON payload fields වෙනස් නොකළ යුතුය. `PAID` status එක `reservation.results` වෙත publish නොකළ යුතුය (`ReservationResultProducer` හි `PAID -> CONFIRMED` mapping ආරක්ෂා කළ යුතුය).
3. **`ReservationService.processReservation()` Locking & Idempotency:** Showtime pessimistic locking (`findByIdForUpdate`), seat duplicate/conflict validation, සහ `Asia/Colombo` checks වෙනස් නොකළ යුතුය.
4. **PostgreSQL `schema.sql`:** Database schema වෙනස් කිරීම හෝ destructive SQL migrations සිදු නොකළ යුතුය (දැනට ඇති `reservation.status CHECK ('CONFIRMED', 'REJECTED', 'PAID')` හා `reservation_seat` tables ප්‍රමාණවත්ය).
5. **Fan Application:** Fan-side repository ස්පර්ශ නොකළ යුතුය.
6. **Secrets:** `.env` values කිසිවිටෙකත් frontend code, git logs, හෝ Markdown docs වලට නොලිය යුතුය.

---

## 6. ක්‍රියාත්මක කිරීමේ පිළිවෙළ සහ අවසාන තත්ත්වය (Final Execution Status)

1. ✅ **[Phase A] Audit & Plan (මෙම ගොනුව):** Repository, Java controllers, DTOs, services, security සහ React UI පරීක්ෂා කර සටහන් කිරීම.
2. ✅ **[Phase B] Backend Minimal Manager Reservation Support:**
   - `ReservationRepository` හි `findAllByOrderByCreatedAtDesc()`, `findByIdForUpdate()`, filter queries එක් කරන ලදී.
   - `ReservationSeatRepository` හි batch query (`findById_ReservationIdInOrderById_SeatNumberAsc`) එක් කරන ලදී.
   - `ManagerReservationResponse` DTO, `ManagerReservationService` (`CONFIRMED -> PAID` lock + idempotency), `ReservationController` (`GET /api/reservations`, `GET /api/reservations/{reservationId}`, `PUT /api/reservations/{reservationId}/paid`), සහ `GlobalExceptionHandler` parameter type-mismatch handler එක් කරන ලදී.
   - `ReservationControllerTest` (6 tests) සහ `ManagerReservationServiceTest` (7 tests) ලියා සමත් කරන ලදී.
3. ✅ **[Phase C] Frontend Foundation (`api.js`, `App.jsx`, `Layout.jsx`, `UI.jsx`, `N8nAssistantSeam.jsx`):**
   - Validation field-error parsing, `Asia/Colombo` date/time helpers, poster cache-busting (`posterVersion`), verified `API_PATHS.reservations` & `markPaid`.
   - `Layout.jsx` keyboard `Ctrl+K`/`Cmd+K`, user-menu outside-click & Escape, contextual search placeholders, isolated `N8nAssistantSeam.jsx`.
   - `UI.jsx` accessible `ConfirmModal`, `Poster` error state fix, `Modal` focus restoration.
4. ✅ **[Phase D] Frontend Pages Polish & Completion:**
   - `Login.jsx`, `Dashboard.jsx`, `Movies.jsx`, `Showtimes.jsx`, `Seats.jsx`, `Reservations.jsx`, `Profile.jsx` — inline errors, Showtimes filters & end-time display, Seats row labels + large-hall pagination + 0-capacity guard, clean English comments.
5. ✅/⚠️ **[Phase E] Build, Unit Tests & Responsive Verification:**
   - `npm test` (12/12 PASS — `api.test.js` + `render.test.js`), `npm run build` (PASS), `./gradlew test` (16/16 controller/service PASS).
   - Live Chrome DevTools (`chrome_devtools` MCP) සහ Docker DB integration tests මෙම environment එකේ unavailable නිසා `08_FRONTEND_QA_CHECKLIST_SI.md` හි NOT RUN / BLOCKED ලෙස සටහන් කර ඇත.
6. ✅ **[Phase F] Auth Completion (`/register`), Production UI Cleanup & Sinhala Docs Update:**
   - `Register.jsx` සම්පූර්ණයෙන් නිර්මාණය කර, `Login.jsx` & `App.jsx` හි strict public/protected routing (`!isAuthenticated -> /login`, `isAuthenticated on /login or /register -> /`) සකස් කරන ලදී.
   - Preview mode banner, "Connect backend" UI, `src/data/demo.js`, `src/App.css`, සහ unused Vite/React starter assets ඉවත් කර, clean white/violet workspace හා direct Spring Boot REST + Retry flow ලබා දෙන ලදී.
   - `frontend/docs/si/` (49 Markdown files — `src_pages_Register_jsx_SI.md` හා `workflows/12_MANAGER_REGISTRATION_SI.md` ඇතුළුව) අවසාන කේතයට අනුකූලව යාවත්කාලීන කරන ලදී.
7. ✅ **[Phase G] Handoff & Lesson 1:** `99_COMPLETION_REPORT_SI.md` සම්පූර්ණ කර Manager Registration Workflow (Lesson 1) ඉගැන්වීමට සූදානම්.
