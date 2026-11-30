# 08 — Frontend & Integration QA Checklist (සැබෑ පරීක්ෂණ වාර්තාව)

> **සත්‍ය ප්‍රතිපත්තිය:** මෙම ලේඛනයේ `PASS` ලෙස සඳහන් වන්නේ මෙම සැසියේදී සැබැවින්ම ධාවනය කර නිරීක්ෂණය කළ tests පමණි. Docker/PostgreSQL හෝ Chrome DevTools MCP නොමැති නිසා run කළ නොහැකි වූ පරීක්ෂණ අවංකව `NOT RUN` / `BLOCKED` ලෙස සටහන් කර ඇත.

---

## 1. Automated Build & Test Verification (Executed)

| පරීක්ෂණය | Command | තත්ත්වය | සැබෑ Evidence |
|---|---|---|---|
| **Frontend Unit & Auth/SSR Tests** | `cd frontend && npm test` | ✅ **PASS** | **12/12 tests passed (`0` failed):** `api.test.js` (9 tests — `API_PATHS`, `registerPayload`, `register()` `201`/`409`/network, `login()`, 400 validation parser, `mergeSeatAvailability`, DTO validators, Colombo dates, `getList`/`normalizeReservation`) + `render.test.js` (3 suites — all 8 routes & zero dev/preview UI, `executeRegistration`/`executeLogin`, `Workspace` route protection & redirects) |
| **Frontend Production Build** | `cd frontend && npm run build` | ✅ **PASS** | Vite `v7.3.8` built 1640 modules in `4.42s`; `dist/assets/index-BiHltov1.css` (53.41 kB), `dist/assets/index-CEGsMmS-.js` (361.54 kB) |
| **Backend Controller & Service Tests** | `cd backend && ./gradlew test --tests "com.cinemaapp.cinema.controller.*" --tests "com.cinemaapp.cinema.service.ManagerReservationServiceTest"` | ✅ **PASS** | `BUILD SUCCESSFUL`; `MovieControllerTest` (3/3), `ReservationControllerTest` (6/6), `ManagerReservationServiceTest` (7/7) = **16/16 passed** |
| **Frontend ESLint CLI** | `npx eslint` | ⚠️ **NOT RUN** | `eslint` package is not installed in `frontend/package.json` |
| **Backend Full Spring Context (`@SpringBootTest`)** | `BackendApplicationTests.contextLoads` | ⚠️ **NOT RUN** | Docker daemon / PostgreSQL (`:5432`) not running in this environment |
| **Live Browser Viewport Checks (`320..1440px`)** | Chrome DevTools (`chrome_devtools` MCP) / headless browser | ⚠️ **NOT RUN (BLOCKED)** | `chrome_devtools` MCP not connected and no local Chrome/Playwright binary in sandbox; CSS breakpoints statically audited, manual browser test required |
| **Live E2E HTTP Smoke Test (Frontend -> `:8082` -> DB -> Kafka)** | Full stack runtime | ⚠️ **NOT RUN (BLOCKED)** | Spring Boot `:8082`, PostgreSQL `:5432`, Kafka `:9092` unavailable in sandbox |

---

## 2. ඔබගේ පරිගණකයේ Manual Browser & E2E QA Checklist

ඔබ Docker + Spring Boot + Vite start කළ පසු පහත සියල්ල පරීක්ෂා කරන්න:

### A. Responsive Viewports (`Firefox: Ctrl + Shift + M`)
Widths: **`320, 360, 375, 390, 430, 768, 1024, 1440px`**
- [ ] **All 8 routes (`/login`, `/register`, `/`, `/movies`, `/showtimes`, `/seats`, `/reservations`, `/profile`):** Body horizontal scroll bar නොමැත (`scrollWidth <= innerWidth`).
- [ ] **Register & Login (`<= 700px` and `320px`):** `.login-art` සැඟවේ; `.back-preview` (`Sign in instead` / `Create manager account`) icon මත නොගැටේ; show/hide eye toggles & submit button usable.
- [ ] **Mobile Drawer (`<= 930px`) & Bottom Nav (`<= 700px`):** සියලු workspace පිටු 6ට පිවිසිය හැක; Escape drawer වසයි.
- [ ] **Mobile Toast (`<= 700px`):** Toast banner bottom nav එක මත නොවැටේ.
- [ ] **Seats (`/seats`):** Wide rows grid box ඇතුළත පමණක් horizontally swipe වේ; click කළ විට කිසිවක් book නොවේ.

### B. Authentication, Direct Live API & Error Checks
- [ ] **Registration (`/register`):** Empty fields/password mismatch client validation, valid submit `201 Created` (payload has NO `confirmPassword`) -> `/login` prefilled email + Account created banner, duplicate email -> `409` inline alert.
- [ ] **Route Protection:** Logged out user visiting `/movies` redirects to `/login`, then returns after sign-in; logged-in user visiting `/login` or `/register` redirects to `/`.
- [ ] **Clean Workspace UI:** Preview mode banners, sample data switches, හා backend connection buttons නොමැත; backend stop කළ විට sample data නොපෙන්වා `api-error-panel` + **Retry** පෙන්වයි.
- [ ] **401 Expiry:** Invalid/expired token විට `/login` වෙත redirect කරයි.
- [ ] **Movies, Showtimes, Seats, Reservations & Payment:** CRUD, posters, filters, `CONFIRMED -> PAID`, CSV export සියල්ල සජීවීව පරීක්ෂා කරන්න.

### C. Security & Contract Integrity
- [ ] No hardcoded passwords, JWTs, or `.env` values in `frontend/src/` or docs.
- [ ] `cinema.catalog`, `reservation.requests`, `reservation.results` & `catalog.proto` untouched.
- [ ] Fan repository untouched.
