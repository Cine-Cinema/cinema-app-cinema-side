# Cine Cinema — Complete Learning Roadmap (`LEARNING_ROADMAP_START_HERE.md`)

> **මෙම ගොනුව කා සඳහාද?**
> ඔබ **Cine Cinema — Cinema Manager Side (`cinema-app-cinema-side`)** ව්‍යාපෘතිය මුල සිට අගට සම්පූර්ණයෙන් ඉගෙන ගෙන, **ඕනෑම file එකක්, ඕනෑම code line එකක්, ඕනෑම architecture තීරණයක්, හා ඕනෑම Viva / Interview ප්‍රශ්නයක්** විශ්වාසයෙන් පැහැදිලි කිරීමට සූදානම් වීම සඳහා සකස් කළ **Master Study Guide** එකයි.

---

## 1. ආරම්භ කිරීමට පෙර කෙටි උපදෙස් (How to Use This Roadmap)

- මේ repository එකේ සිංහල + English තාක්ෂණික ලේඛන **`230+`** ක් පමණ ඇත (`docs/`, `frontend/docs/`, `chatbot/docs/`, `postman/`).
- සියල්ල අහඹු ලෙස කියවන්න එපා! **පහත දැක්වෙන අනුපිළිවෙළටම (Phase 0 -> Phase 6)** කියවන්න:
  1. **පළමුව Big Picture & Architecture** (පද්ධතිය සම්පූර්ණයෙන් වැඩ කරන හැටි).
  2. **දෙවනුව Technologies** (Spring Boot, PostgreSQL, JWT, Kafka, gRPC, React).
  3. **තෙවනුව End-to-End Workflows 23** (Button එකක් එබූ විට Frontend -> Backend -> DB -> Kafka/gRPC -> නැවත UI දක්වා ගලායන ගමන).
  4. **සිව්වනුව Code File-by-File** (සෑම Java class 84ක්ම සහ සෑම React/JS/CSS file එකක්ම).
  5. **අවසාන වශයෙන් Viva Q&A & Explain-Any-Code Practice**.

```mermaid
flowchart LR
    P0["Phase 0\nLocal Setup & Commands"] --> P1["Phase 1\nBig Picture & Architecture"]
    P1 --> P2["Phase 2\nCore Tech (Spring + React)"]
    P2 --> P3["Phase 3\n23 End-to-End Workflows"]
    P3 --> P4["Phase 4\nEvery Code File (84 Java + React)"]
    P4 --> P5["Phase 5\nTesting, Kafka/gRPC & Fan Sync"]
    P5 --> P6["Phase 6\nViva Mastery & Cheat Sheet"]
```

---

## 2. කාලය අනුව ඉගෙනුම් මාර්ග 2ක් (Choose Your Track)

| Track | කා සඳහාද? | කාලය | කළ යුත්තේ කුමක්ද? |
|---|---|---|---|
| **Track A: Complete Mastery (නිර්දේශිතයි)** | සෑම file එකක්ම හා code line එකක්ම 100% පැහැදිලි කිරීමට | දින 4 – 7 | පහත **Phase 0 සිට Phase 6** දක්වා සියලු checkboxes සම්පූර්ණ කරන්න. |
| **Track B: 2–3 Hour Viva Rescue** | හෙට/අද presentation හෝ Viva එකක් ඇති නම් | පැය 2 – 3 | Phase 1 ([`01`](./docs/01_PROJECT_OVERVIEW_SI.md), [`02`](./docs/02_COMPLETE_ARCHITECTURE_SI.md)) -> Phase 3 හි Key Workflows (`01, 02, 06, 07, 08, 09, 11, 13, 14, 15, 16, 17, 18, 23`) -> Phase 6 ([`UNIVERSITY_VIVA_EXPLANATION_SI.md`](./docs/guides/UNIVERSITY_VIVA_EXPLANATION_SI.md)). |

---

## 3. සම්පූර්ණ අධ්‍යයන අනුපිළිවෙළ (Step-by-Step Study Order)

### Phase 0 — Project එක Run කර ඇස් දෙකෙන්ම බලන්න (Optional First Step / Setup)

කේතය කියවීමට පෙර app එක දුවන හැටි දැකගැනීම ඉතා පහසුය:

1. - [ ] **[README.md](./README.md)** — ව්‍යාපෘතියේ ප්‍රධාන හැඳින්වීම සහ doc hubs මොනවාදැයි බලන්න.
2. - [ ] **[README_START_HERE.md](./README_START_HERE.md)** — PostgreSQL, Kafka, n8n, Spring Boot (`8082` REST + `9090` gRPC), සහ React (`5173`) start කරන ඉක්මන් පියවර.
3. - [ ] **[docs/04_LOCAL_SETUP_AND_CONFIGURATION_SI.md](./docs/04_LOCAL_SETUP_AND_CONFIGURATION_SI.md)** — `.env` variables, `application.properties`, Docker Compose 3, සහ Vite `/api` proxy ක්‍රියාත්මක වන හැටි.
4. - [ ] **[docs/guides/LOCAL_RUN_GUIDE_SI.md](./docs/guides/LOCAL_RUN_GUIDE_SI.md)** — `docker compose`, SQL schema init, `./gradlew bootRun`, සහ frontend build/test විධාන.
5. - [ ] *(Bookmark)* **[CINE_CINEMA_ALL_LOCAL_COMMANDS_SI.md](./CINE_CINEMA_ALL_LOCAL_COMMANDS_SI.md)** — ඕනෑම terminal command එකක් (`docker`, `psql`, `kcat`, `grpcurl`, `curl`, `npm`, `gradlew`) copy කරගැනීමට තබාගන්න.

---

### Phase 1 — "ලොකු පින්තූරය" (Big Picture, Architecture & Database)

*මෙම අදියර අවසානයේදී: "ඔයාගේ project එක මොකක්ද, කොටස් කීයක් තියෙනවද, DB වගු මොනවද?" කියන ප්‍රශ්නවලට ඉතා පැහැදිලිව උත්තර දිය හැකිය.*

1. - [ ] **[docs/README.md](./docs/README.md)** — සම්පූර්ණ `docs/` මධ්‍යස්ථානයේ සිතියම.
2. - [ ] **[docs/00_START_HERE_SI.md](./docs/00_START_HERE_SI.md)** — Onboarding සැලැස්ම හා verified vs external boundaries (Cinema Repo vs Fan Repo vs local n8n container).
3. - [ ] **[docs/01_PROJECT_OVERVIEW_SI.md](./docs/01_PROJECT_OVERVIEW_SI.md)** — **අනිවාර්යයි!** Single Cinema / Single Hall (`Screen 01`), Manager Side vs Fan Side වෙන්වීම, Authoritative Backend රීති, `Asia/Colombo` timezone.
4. - [ ] **[docs/02_COMPLETE_ARCHITECTURE_SI.md](./docs/02_COMPLETE_ARCHITECTURE_SI.md)** — Spring Boot, React, PostgreSQL, Apache Kafka, gRPC, Scheduler, සහ n8n Chatbot එකට සම්බන්ධ වන පූර්ණ ගෘහ නිර්මාණය.
5. - [ ] **[docs/03_PROJECT_STRUCTURE_AND_CODE_MAP_SI.md](./docs/03_PROJECT_STRUCTURE_AND_CODE_MAP_SI.md)** — Folders සහ files බෙදා ඇති ආකාරය.
6. - [ ] **Visual Architecture Diagrams (`docs/architecture/`):**
   - [ ] [COMPONENT_DIAGRAMS_SI.md](./docs/architecture/COMPONENT_DIAGRAMS_SI.md)
   - [ ] [DATABASE_ER_DIAGRAM_SI.md](./docs/architecture/DATABASE_ER_DIAGRAM_SI.md)
   - [ ] [SECURITY_ARCHITECTURE_SI.md](./docs/architecture/SECURITY_ARCHITECTURE_SI.md)
   - [ ] [KAFKA_AND_GRPC_ARCHITECTURE_SI.md](./docs/architecture/KAFKA_AND_GRPC_ARCHITECTURE_SI.md)
   - [ ] [SEQUENCE_DIAGRAMS_SI.md](./docs/architecture/SEQUENCE_DIAGRAMS_SI.md)
7. - [ ] **[docs/05_DATABASE_ARCHITECTURE_SI.md](./docs/05_DATABASE_ARCHITECTURE_SI.md)** + **[docs/reference/DATABASE_TABLE_REFERENCE_SI.md](./docs/reference/DATABASE_TABLE_REFERENCE_SI.md)** — PostgreSQL වගු `8` (`cinema`, `movie`, `movie_image`, `showtime`, `reservation`, `reservation_seat`, `reservation_seat_history`, `reservation_archive`), `ddl-auto=none`, සහ `V1`/`V2` migrations.

---

### Phase 2 — තාක්ෂණික අඩිතාලම (Backend & Frontend Core Concepts)

*Java/Spring Boot හෝ React වල යම් යම් concepts අලුත් නම් මෙම ලේඛන අනුපිළිවෙළට කියවන්න.*

#### A. Spring Boot Backend Concepts (`docs/sinhala/`)
1. - [ ] **[docs/sinhala/03-SPRING-BOOT-FUNDAMENTALS.md](./docs/sinhala/03-SPRING-BOOT-FUNDAMENTALS.md)** — `@RestController`, `@Service`, `@Repository`, Dependency Injection.
2. - [ ] **[docs/sinhala/04-DATABASE-AND-JPA.md](./docs/sinhala/04-DATABASE-AND-JPA.md)** — JPA Entities, Constraints (`uq_showtime_seat`, `uq_showtime_date_time`), Native SQL vs JPQL.
3. - [ ] **[docs/sinhala/05-JWT-AND-SECURITY.md](./docs/sinhala/05-JWT-AND-SECURITY.md)** — BCrypt hashing, Stateless JWT Filter, Public vs Protected endpoints.
4. - [ ] **[docs/sinhala/14-CONCURRENCY-AND-TRANSACTIONS.md](./docs/sinhala/14-CONCURRENCY-AND-TRANSACTIONS.md)** — **ඉතා වැදගත්!** `@Transactional`, `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`), Global Lock Ordering (`Showtime` -> `Reservation`), `REQUIRES_NEW` vs `AFTER_COMMIT`.
5. - [ ] **[docs/sinhala/11-ERROR-HANDLING.md](./docs/sinhala/11-ERROR-HANDLING.md)** — `GlobalExceptionHandler`, `ApiErrorResponseWriter`, HTTP `400/401/403/404/409/429/502/503`.

*(අමතර Backend topic guides: [06 Movie Management](./docs/sinhala/06-MOVIE-MANAGEMENT.md), [07 Showtime Management](./docs/sinhala/07-SHOWTIME-MANAGEMENT.md), [08 Reservation Lifecycle](./docs/sinhala/08-RESERVATION-LIFECYCLE.md), [09 Kafka](./docs/sinhala/09-KAFKA-INTEGRATION.md), [10 gRPC](./docs/sinhala/10-GRPC-INTEGRATION.md), [15 Chatbot Backend](./docs/sinhala/15-CHATBOT-BACKEND.md), [16 New Features](./docs/sinhala/16-NEW-FEATURES.md).)*

#### B. React Frontend Concepts (`frontend/docs/si/`)
1. - [ ] **[frontend/docs/si/README_LEARN_SINHALA.md](./frontend/docs/si/README_LEARN_SINHALA.md)** — Frontend ඉගෙනුම් සැලැස්ම.
2. - [ ] **[frontend/docs/si/01_PROJECT_ARCHITECTURE_SI.md](./frontend/docs/si/01_PROJECT_ARCHITECTURE_SI.md)** & **[03_FRONTEND_FOLDER_MAP_SI.md](./frontend/docs/si/03_FRONTEND_FOLDER_MAP_SI.md)** — `frontend/src/` ව්‍යුහය.
3. - [ ] **[frontend/docs/si/04_REACT_BASICS_FOR_THIS_PROJECT_SI.md](./frontend/docs/si/04_REACT_BASICS_FOR_THIS_PROJECT_SI.md)** — JSX, `useState`, `useEffect`, `useMemo`, `useCallback`, React Router.
4. - [ ] **[frontend/docs/si/05_API_AND_AUTH_SI.md](./frontend/docs/si/05_API_AND_AUTH_SI.md)** — Centralized `request()`, `sessionStorage` JWT, `guard()` `401` expiry logout, `Promise.allSettled`.
5. - [ ] **[frontend/docs/si/06_DESIGN_AND_RESPONSIVENESS_SI.md](./frontend/docs/si/06_DESIGN_AND_RESPONSIVENESS_SI.md)** — White/Violet theme, Desktop/Tablet/Mobile breakpoints (`<= 700px` table-to-card).

---

### Phase 3 — End-to-End Workflows (`docs/workflows/` — 01 සිට 23 දක්වා)

*මෙය ව්‍යාපෘතියේ හදවතයි! සෑම workflow එකක්ම UI click -> `api.js` -> Controller -> Service -> PostgreSQL -> Kafka/gRPC -> නැවත UI දක්වා **A සිට O දක්වා** විස්තර කරයි.*

#### Auth & Cinema Profile
1. - [ ] **[01 — Manager Registration](./docs/workflows/01_MANAGER_REGISTRATION_SI.md)** (`POST /api/auth/register`, multi-manager shared hall nuance)
2. - [ ] **[02 — Manager Login & JWT](./docs/workflows/02_MANAGER_LOGIN_AND_JWT_SI.md)** (`POST /api/auth/login`, `sessionStorage`, `guard()`)
3. - [ ] **[03 — Cinema Profile Management](./docs/workflows/03_CINEMA_PROFILE_SI.md)** (`GET/PUT /api/cinema/profile`, email change re-login)

#### Catalog: Movies, Posters & Single-Hall Showtimes
4. - [ ] **[04 — Movie Create & Edit](./docs/workflows/04_MOVIE_CREATE_AND_EDIT_SI.md)**
5. - [ ] **[05 — Movie Poster Management](./docs/workflows/05_MOVIE_POSTER_MANAGEMENT_SI.md)** (`BYTEA` storage, magic-byte + WebP verification, `<= 2MB`)
6. - [ ] **[06 — Movie Archive, Restore & Permanent Purge](./docs/workflows/06_MOVIE_ARCHIVE_RESTORE_PURGE_SI.md)** (`PATCH /archive`, `POST /purge`)
7. - [ ] **[07 — Showtime Create & Edit](./docs/workflows/07_SHOWTIME_CREATE_AND_EDIT_SI.md)** (Single-hall `[start, end)` overlap check, committed-seat locks)
8. - [ ] **[08 — Showtime Lifecycle & Scheduler](./docs/workflows/08_SHOWTIME_LIFECYCLE_SI.md)** (`UPCOMING`/`IN_PROGRESS`/`COMPLETED`, `@Scheduled` 60s `REQUIRES_NEW`)
9. - [ ] **[09 — Showtime Price Update](./docs/workflows/09_SHOWTIME_PRICE_UPDATE_SI.md)** (`PATCH /price` — old bookings keep original price, new bookings need new `expectedPrice`)
10. - [ ] **[10 — Seat Availability Overview](./docs/workflows/10_SEAT_AVAILABILITY_SI.md)** (Authoritative seat count + read-only UI)

#### Reservations, Cancellations, Archive & History
11. - [ ] **[11 — Reservation Create via Kafka](./docs/workflows/11_RESERVATION_CREATE_KAFKA_SI.md)** (`reservation.requests` -> Consumer -> Service)
12. - [ ] **[12 — Reservation Confirm vs Reject](./docs/workflows/12_RESERVATION_CONFIRM_REJECT_SI.md)** (8 validation rules incl. stale `expectedPrice` -> `reservation.results`)
13. - [ ] **[13 — Manager Counter Payment (`PAID`)](./docs/workflows/13_RESERVATION_PAYMENT_SI.md)** (`PUT /api/reservations/{id}/paid`)
14. - [ ] **[14 — Reservation Cancellation](./docs/workflows/14_RESERVATION_CANCELLATION_SI.md)** (`reservation_seat_history`, freeing `uq_showtime_seat`)
15. - [ ] **[15 — Reservation Archive & Data Preservation](./docs/workflows/15_RESERVATION_ARCHIVE_HISTORY_SI.md)** (FK-free `reservation_archive` snapshots on delete/purge)
16. - [ ] **[23 — Dedicated Read-Only History Page (`/history`)](./docs/workflows/23_MANAGER_HISTORY_PAGE_SI.md)** (`Reservation History` vs `Archived Records`, Colombo date filters, CSV protection)

#### Distributed Sync, Chatbot, Dashboard & Recovery
17. - [ ] **[16 — Kafka Catalog Sync](./docs/workflows/16_KAFKA_CATALOG_SYNC_SI.md)** (`AFTER_COMMIT`, `cinema.catalog`, null tombstones on delete)
18. - [ ] **[17 — gRPC Catalog Streaming Sync](./docs/workflows/17_GRPC_CATALOG_SYNC_SI.md)** (`CatalogService.ListShowtimes` on port `:9090`)
19. - [ ] **[18 — Manager AI Chatbot Gateway](./docs/workflows/18_MANAGER_AI_CHATBOT_SI.md)** (React -> Spring Gateway -> n8n webhook)
20. - [ ] **[19 — Chatbot Statistics & Security](./docs/workflows/19_CHATBOT_STATISTICS_AND_SECURITY_SI.md)** (`10 req/min` rate limiter, PII stripping, navigation allowlist)
21. - [ ] **[20 — Frontend Dashboard & Navigation](./docs/workflows/20_FRONTEND_DASHBOARD_AND_NAVIGATION_SI.md)**
22. - [ ] **[21 — Complete End-to-End Integration Story](./docs/workflows/21_COMPLETE_SYSTEM_INTEGRATION_SI.md)** (සම්පූර්ණ කතාව එක දිගට!)
23. - [ ] **[22 — Error Handling & Recovery](./docs/workflows/22_ERROR_HANDLING_AND_RECOVERY_SI.md)**

> **Hands-on Practice:** [frontend/docs/si/07_HANDS_ON_LESSONS_SI.md](./frontend/docs/si/07_HANDS_ON_LESSONS_SI.md) සහ [frontend/docs/si/workflows/README.md](./frontend/docs/si/workflows/README.md) මඟින් UI පැත්තේ පියවරෙන් පියවර අභ්‍යාස කරන්න.

---

### Phase 4 — Code File-by-File Mastery (සෑම Source File එකක්ම පැහැදිලි කිරීමට)

*Workflows තේරුම් ගත් පසු, **IntelliJ / VS Code** හි ඇත්ත code file එකයි ඊට අදාළ `.md` guide එකයි පැත්තෙන් පැත්ත තබාගෙන (side-by-side) පහත පිළිවෙළට කියවන්න.*

#### Part 4A — Frontend Source Files (100% Coverage in `frontend/docs/si/files/`)

1. **Boot & Build:**
   - [ ] [`package_json_SI.md`](./frontend/docs/si/files/package_json_SI.md) -> [`vite_config_js_SI.md`](./frontend/docs/si/files/vite_config_js_SI.md) -> [`index_html_SI.md`](./frontend/docs/si/files/index_html_SI.md) -> [`src_main_jsx_SI.md`](./frontend/docs/si/files/src_main_jsx_SI.md)
2. **Core Brain (API, App State & Shared UI):**
   - [ ] **[`src_lib_api_js_SI.md`](./frontend/docs/si/files/src_lib_api_js_SI.md)** *(සියලු fetch calls, error parsing, DTO validation, Colombo timezone, `safeCsvCell`, `normalizeArchivedReservation`)*
   - [ ] **[`src_App_jsx_SI.md`](./frontend/docs/si/files/src_App_jsx_SI.md)** *(Auth guard, routes 9, `reload()`, `reloadArchive()`, mutations)*
   - [ ] **[`src_components_Layout_jsx_SI.md`](./frontend/docs/si/files/src_components_Layout_jsx_SI.md)** *(Sidebar, drawer, bottom nav, search, topbar, AI chat state)*
   - [ ] **[`src_components_UI_jsx_SI.md`](./frontend/docs/si/files/src_components_UI_jsx_SI.md)** *(`Modal`, `ConfirmModal`, `Poster`, `Badge`, `Metric`, `ReservationRow`)*
3. **All 9 Pages (Public 2 + Protected 7):**
   - [ ] Auth: [`src_pages_Register_jsx_SI.md`](./frontend/docs/si/files/src_pages_Register_jsx_SI.md) -> [`src_pages_Login_jsx_SI.md`](./frontend/docs/si/files/src_pages_Login_jsx_SI.md)
   - [ ] Workspace: [`src_pages_Dashboard_jsx_SI.md`](./frontend/docs/si/files/src_pages_Dashboard_jsx_SI.md) -> [`src_pages_Movies_jsx_SI.md`](./frontend/docs/si/files/src_pages_Movies_jsx_SI.md) -> [`src_pages_Showtimes_jsx_SI.md`](./frontend/docs/si/files/src_pages_Showtimes_jsx_SI.md) -> [`src_pages_Seats_jsx_SI.md`](./frontend/docs/si/files/src_pages_Seats_jsx_SI.md) -> [`src_pages_Reservations_jsx_SI.md`](./frontend/docs/si/files/src_pages_Reservations_jsx_SI.md) -> [`src_pages_History_jsx_SI.md`](./frontend/docs/si/files/src_pages_History_jsx_SI.md) -> [`src_pages_Profile_jsx_SI.md`](./frontend/docs/si/files/src_pages_Profile_jsx_SI.md)
4. **AI Seam, Styling & Automated Tests:**
   - [ ] [`src_lib_assistant_js_SI.md`](./frontend/docs/si/files/src_lib_assistant_js_SI.md) -> [`src_components_N8nAssistantSeam_jsx_SI.md`](./frontend/docs/si/files/src_components_N8nAssistantSeam_jsx_SI.md)
   - [ ] [`src_index_css_SI.md`](./frontend/docs/si/files/src_index_css_SI.md) & [`src_live-data_css_SI.md`](./frontend/docs/si/files/src_live-data_css_SI.md)
   - [ ] [`src_lib_api_test_js_SI.md`](./frontend/docs/si/files/src_lib_api_test_js_SI.md) & [`src_lib_render_test_js_SI.md`](./frontend/docs/si/files/src_lib_render_test_js_SI.md)
   - [ ] Config lookup: [`eslint_config_js_SI.md`](./frontend/docs/si/files/eslint_config_js_SI.md) · Index: [`docs/reference/REACT_COMPONENT_AND_ROUTE_INDEX_SI.md`](./docs/reference/REACT_COMPONENT_AND_ROUTE_INDEX_SI.md)

#### Part 4B — Backend Java Source Files (`84 / 84` Classes in `docs/sinhala/backend-files/`)

මුලින්ම **[docs/reference/JAVA_CLASS_AND_METHOD_INDEX_SI.md](./docs/reference/JAVA_CLASS_AND_METHOD_INDEX_SI.md)** සහ **[docs/sinhala/BACKEND-DOCUMENTATION-COVERAGE.md](./docs/sinhala/BACKEND-DOCUMENTATION-COVERAGE.md)** open කරගෙන, පහත පිළිවෙළින් feature-by-feature කියවන්න:

1. **Entry & Infrastructure (`config/`, `exception/`, `other/`):**
   - [ ] [`BackendApplication.md`](./docs/sinhala/backend-files/other/BackendApplication.md)
   - [ ] [`SecurityConfig.md`](./docs/sinhala/backend-files/config/SecurityConfig.md) -> [`JwtAuthenticationFilter.md`](./docs/sinhala/backend-files/config/JwtAuthenticationFilter.md) -> [`JwtService.md`](./docs/sinhala/backend-files/service/JwtService.md)
   - [ ] [`TimeConfig.md`](./docs/sinhala/backend-files/config/TimeConfig.md) · [`PasswordConfig.md`](./docs/sinhala/backend-files/config/PasswordConfig.md) · [`SchedulingConfig.md`](./docs/sinhala/backend-files/config/SchedulingConfig.md)
   - [ ] [`GlobalExceptionHandler.md`](./docs/sinhala/backend-files/exception/GlobalExceptionHandler.md) · [`ApiErrorResponseWriter.md`](./docs/sinhala/backend-files/exception/ApiErrorResponseWriter.md) · [`ResourceNotFoundException.md`](./docs/sinhala/backend-files/exception/ResourceNotFoundException.md)
2. **Database Blueprint (`entity/` 9 files + `repository/` 8 files):**
   - [ ] [Entity Folder](./docs/sinhala/backend-files/entity) (`Cinema`, `Movie`, `MovieImage`, `Showtime`, `Reservation`, `ReservationSeat`, `ReservationSeatId`, `ReservationSeatHistory`, `ReservationArchive`)
   - [ ] [Repository Folder](./docs/sinhala/backend-files/repository) (විශේෂයෙන් `ShowtimeRepository` locking/overlap queries හා `ReservationRepository` stats/history queries)
3. **API Contracts (`dto/` 21+ files + `enums/` 2 files):**
   - [ ] Quick Summary: **[docs/reference/DTO_AND_EVENT_REFERENCE_SI.md](./docs/reference/DTO_AND_EVENT_REFERENCE_SI.md)** & **[docs/reference/API_ENDPOINT_REFERENCE_SI.md](./docs/reference/API_ENDPOINT_REFERENCE_SI.md)**
   - [ ] Deep Dive: [DTO Folder](./docs/sinhala/backend-files/dto) & [Enums Folder](./docs/sinhala/backend-files/enums)
4. **Controllers -> Services -> Scheduler (ප්‍රධාන ව්‍යාපාරික තර්කනය):**
   - [ ] Auth & Profile: [`AuthController`](./docs/sinhala/backend-files/controller/AuthController.md) -> [`AuthService`](./docs/sinhala/backend-files/service/AuthService.md) · [`CinemaProfileController`](./docs/sinhala/backend-files/controller/CinemaProfileController.md) -> [`CinemaProfileService`](./docs/sinhala/backend-files/service/CinemaProfileService.md)
   - [ ] Movies & Posters: [`MovieController`](./docs/sinhala/backend-files/controller/MovieController.md) -> [`MovieService`](./docs/sinhala/backend-files/service/MovieService.md) · [`MoviePosterController`](./docs/sinhala/backend-files/controller/MoviePosterController.md) -> [`MoviePosterService`](./docs/sinhala/backend-files/service/MoviePosterService.md) · [`CatalogCleanupService`](./docs/sinhala/backend-files/service/CatalogCleanupService.md)
   - [ ] Showtimes & Lifecycle: [`ShowtimeController`](./docs/sinhala/backend-files/controller/ShowtimeController.md) -> [`ShowtimeService`](./docs/sinhala/backend-files/service/ShowtimeService.md) -> [`ShowtimeLifecycleService`](./docs/sinhala/backend-files/service/ShowtimeLifecycleService.md) -> [`ShowtimeLifecycleScheduler`](./docs/sinhala/backend-files/scheduler/ShowtimeLifecycleScheduler.md)
   - [ ] Reservations & History/Archive: [`ReservationController`](./docs/sinhala/backend-files/controller/ReservationController.md) -> [`ReservationService`](./docs/sinhala/backend-files/service/ReservationService.md) · [`ManagerReservationService`](./docs/sinhala/backend-files/service/ManagerReservationService.md) · [`ReservationCancellationService`](./docs/sinhala/backend-files/service/ReservationCancellationService.md)
   - [ ] Dev Simulators (`@Profile("dev")`): [`CatalogDevController`](./docs/sinhala/backend-files/controller/CatalogDevController.md) · [`ReservationDevController`](./docs/sinhala/backend-files/controller/ReservationDevController.md)
5. **Distributed Messaging (`kafka/` 7 files + `grpc/` 1 file):**
   - [ ] [`CatalogSnapshotService`](./docs/sinhala/backend-files/service/CatalogSnapshotService.md) · [`MovieCatalogRefreshService`](./docs/sinhala/backend-files/service/MovieCatalogRefreshService.md)
   - [ ] [Kafka Folder](./docs/sinhala/backend-files/kafka) (`CatalogRefreshRequestedEvent`, `CatalogAfterCommitListener`, `CatalogKafkaProducer`, `CatalogShowtimeDeletedEvent`, `ReservationKafkaConsumer`, `ReservationResultProducer`, `KafkaConnectionTestListener`)
   - [ ] [`CatalogGrpcService`](./docs/sinhala/backend-files/grpc/CatalogGrpcService.md)
6. **AI Chatbot Gateway (`chatbot/` 5 files + Docker Docs):**
   - [ ] [`ChatbotController`](./docs/sinhala/backend-files/chatbot/ChatbotController.md) -> [`ChatbotRateLimiter`](./docs/sinhala/backend-files/chatbot/ChatbotRateLimiter.md) -> [`ChatbotContextService`](./docs/sinhala/backend-files/chatbot/ChatbotContextService.md) -> [`ReservationStatisticsService`](./docs/sinhala/backend-files/chatbot/ReservationStatisticsService.md) -> [`ChatbotGatewayService`](./docs/sinhala/backend-files/chatbot/ChatbotGatewayService.md)
   - [ ] [chatbot/docs/si/00_LEARNING_ROADMAP_SI.md](./chatbot/docs/si/00_LEARNING_ROADMAP_SI.md) & [01_DOCKER_SETUP_SI.md](./chatbot/docs/si/01_DOCKER_SETUP_SI.md)

---

### Phase 5 — API Testing, Messaging Integration & Troubleshooting

1. - [ ] **[docs/guides/POSTMAN_GUIDE_SI.md](./docs/guides/POSTMAN_GUIDE_SI.md)** & **[postman/README_POSTMAN_TESTING.md](./postman/README_POSTMAN_TESTING.md)** (Requests `169`, Folders `00`–`12` import & test කරන හැටි)
2. - [ ] **[docs/guides/KAFKA_GRPC_GUIDE_SI.md](./docs/guides/KAFKA_GRPC_GUIDE_SI.md)** & **[docs/guides/N8N_CHATBOT_GUIDE_SI.md](./docs/guides/N8N_CHATBOT_GUIDE_SI.md)**
3. - [ ] **[docs/guides/FAN_SIDE_INTEGRATION_HANDOFF_SI.md](./docs/guides/FAN_SIDE_INTEGRATION_HANDOFF_SI.md)** (Partner සමඟ integrate වන rules, `expectedPrice`, `action="CANCEL"`, tombstones)
4. - [ ] **[docs/guides/TROUBLESHOOTING_SI.md](./docs/guides/TROUBLESHOOTING_SI.md)** & **[docs/sinhala/18-COMMON-ERRORS.md](./docs/sinhala/18-COMMON-ERRORS.md)**

---

### Phase 6 — Quality Reports & University Viva / Interview Mastery

1. - [ ] **[docs/CINEMA_FRONTEND_COMPLETENESS_AUDIT.md](./docs/CINEMA_FRONTEND_COMPLETENESS_AUDIT.md)** — අලුත් `/history` page එක, React <-> Spring Boot සම්පූර්ණ coverage matrix, සහ test results.
2. - [ ] **[docs/sinhala/21-TEST-RESULTS.md](./docs/sinhala/21-TEST-RESULTS.md)** & **[docs/DOCUMENTATION_AUDIT_REPORT.md](./docs/DOCUMENTATION_AUDIT_REPORT.md)** — Verified tests (`66/66` backend unit/WebMvc + `16/16` frontend tests + `vite build`).
3. - [ ] **[docs/reference/GLOSSARY_SI.md](./docs/reference/GLOSSARY_SI.md)** & **[frontend/docs/si/09_LEARNING_GLOSSARY_SI.md](./frontend/docs/si/09_LEARNING_GLOSSARY_SI.md)** — තාක්ෂණික වචන මාලාව.
4. - [ ] **[docs/guides/UNIVERSITY_VIVA_EXPLANATION_SI.md](./docs/guides/UNIVERSITY_VIVA_EXPLANATION_SI.md)** — **2-Minute Pitch + Viva Q&A 32ක්**!
5. - [ ] **[docs/sinhala/19-VIVA-QUESTIONS.md](./docs/sinhala/19-VIVA-QUESTIONS.md)** — අමතර Viva ප්‍රශ්න හා පිළිතුරු.

---

## 4. "ඕනෑම Code එකක් තත්පර 60න් පැහැදිලි කරන සූත්‍රය" (Explain-Any-Code Framework)

Evaluator කෙනෙක් IDE එකේ **ඕනෑම ගොනුවක් හෝ method එකක්** පෙන්වා *"මේකෙන් මොකද වෙන්නේ?"* ඇසුවොත් පහත පියවර 5න් පැහැදිලි කරන්න:

1. **Layer & Role (මේ file එක කොතැනද ඉන්නේ?):**
   - Ex: *"මෙය `Service` layer එකේ `ReservationService.java` ගොනුවයි — DB transaction සහ seat double-booking වැළැක්වීමේ ප්‍රධාන business logic මෙහි තියෙනවා."*
2. **Input & Security (දත්ත එන්නේ කොහෙන්ද? ආරක්ෂාව මොකක්ද?):**
   - DTO validation (`@Valid`), JWT (`SecurityConfig` / `JwtAuthenticationFilter`), හෝ Kafka payload (`ReservationRequest`).
3. **Core Rule / Guard / Lock (මෙතැන ඇති ප්‍රධාන නීතිය කුමක්ද?):**
   - Single-hall overlap check (`validateNoOverlap`), `PESSIMISTIC_WRITE` lock, Stale `expectedPrice` check, `safeCsvCell()`, හෝ `deriveLifecycleStatus()`.
4. **Output / State Change (දත්ත Save හෝ Emit වෙන්නේ කොහොමද?):**
   - PostgreSQL table updates (`reservation`, `reservation_seat_history`, `reservation_archive`), Kafka `AFTER_COMMIT`, හෝ React state update + `reload()`.
5. **Why Designed Like That & Failure Handling (ඇයි එහෙම හැදුවේ? Fail වුණොත් මොකද වෙන්නේ?):**
   - *"DB commit වෙන්න කලින් Kafka message ගියොත් rollback වුණ data Fan app එකට යන නිසයි `@TransactionalEventListener(phase = AFTER_COMMIT)` භාවිතා කළේ."*

---

## 5. ඉක්මන් Cheat Sheet: "මෙන්න මේ ප්‍රශ්නය ඇහුවොත් -> මේ Doc එක බලන්න"

| ඔබෙන් අසන ප්‍රශ්නය / මාතෘකාව | කෙලින්ම විවෘත කළ යුතු Document එක |
|---|---|
| *"Project architecture එක විනාඩි 2න් කියන්න."* | [UNIVERSITY_VIVA_EXPLANATION_SI.md](./docs/guides/UNIVERSITY_VIVA_EXPLANATION_SI.md) (Part A) |
| *"දෙන්නෙක් එකම වෙලාවේ එකම seat එක book කළොත් මොකද වෙන්නේ?"* | [Workflow 11](./docs/workflows/11_RESERVATION_CREATE_KAFKA_SI.md) · [Workflow 12](./docs/workflows/12_RESERVATION_CONFIRM_REJECT_SI.md) · [14-CONCURRENCY](./docs/sinhala/14-CONCURRENCY-AND-TRANSACTIONS.md) |
| *"Showtime දෙකක් එකම වෙලාවට overlap වෙන්න බැරි ඇයි & කොහොමද block කරන්නේ?"* | [Workflow 07](./docs/workflows/07_SHOWTIME_CREATE_AND_EDIT_SI.md) · [`ShowtimeService.md`](./docs/sinhala/backend-files/service/ShowtimeService.md) |
| *"Movie price එක වෙනස් කළොත් කලින් book කරපු අයටයි අලුත් අයටයි මොකද වෙන්නේ?"* | [Workflow 09](./docs/workflows/09_SHOWTIME_PRICE_UPDATE_SI.md) |
| *"Showtime පටන් ගත්තම auto-inactive වෙන්නේ කොහොමද?"* | [Workflow 08](./docs/workflows/08_SHOWTIME_LIFECYCLE_SI.md) · [`ShowtimeLifecycleScheduler.md`](./docs/sinhala/backend-files/scheduler/ShowtimeLifecycleScheduler.md) |
| *"Booking cancel කළාම seat ආපහු ලැබෙන්නේ කොහොමද?"* | [Workflow 14](./docs/workflows/14_RESERVATION_CANCELLATION_SI.md) |
| *"Showtime හෝ Movie delete කළාම paid history මැකෙන්නේ නැතිව රැකෙන්නේ කොහොමද?"* | [Workflow 15](./docs/workflows/15_RESERVATION_ARCHIVE_HISTORY_SI.md) · [Workflow 23 (`/history`)](./docs/workflows/23_MANAGER_HISTORY_PAGE_SI.md) |
| *"Kafka සහ gRPC දෙකම තියෙන්නේ ඇයි? එකක් මදිද?"* | [Workflow 16](./docs/workflows/16_KAFKA_CATALOG_SYNC_SI.md) · [Workflow 17](./docs/workflows/17_GRPC_CATALOG_SYNC_SI.md) · [KAFKA_AND_GRPC_ARCHITECTURE_SI.md](./docs/architecture/KAFKA_AND_GRPC_ARCHITECTURE_SI.md) |
| *"AI Chatbot DB passwords හෝ PII leak නොකර වැඩ කරන්නේ කොහොමද?"* | [Workflow 18](./docs/workflows/18_MANAGER_AI_CHATBOT_SI.md) · [Workflow 19](./docs/workflows/19_CHATBOT_STATISTICS_AND_SECURITY_SI.md) |
| *"React UI එකේ `/history`, `/reservations`, `/showtimes` හා CSV security වැඩ කරන්නේ කොහොමද?"* | [`History` Guide](./frontend/docs/si/files/src_pages_History_jsx_SI.md) · [`api.js` Guide](./frontend/docs/si/files/src_lib_api_js_SI.md) · [CINEMA_FRONTEND_COMPLETENESS_AUDIT.md](./docs/CINEMA_FRONTEND_COMPLETENESS_AUDIT.md) |
| *"ඕනෑම REST API URL එකක්, Java class එකක්, හෝ Config key එකක් ඉක්මනින් හොයන්නේ කොහොමද?"* | [docs/reference/README.md](./docs/reference/README.md) ([API](./docs/reference/API_ENDPOINT_REFERENCE_SI.md), [Java](./docs/reference/JAVA_CLASS_AND_METHOD_INDEX_SI.md), [React](./docs/reference/REACT_COMPONENT_AND_ROUTE_INDEX_SI.md), [Config](./docs/reference/CONFIGURATION_REFERENCE_SI.md)) |

---

> **Git Push සටහන:** දැනට [`.gitignore`](./.gitignore) මඟින් `docs/`, `frontend/docs/`, සහ `chatbot/docs/` local-only ලෙස ignore කර ඇත. මෙම root මාර්ගෝපදේශ ගොනුව (`LEARNING_ROADMAP_START_HERE.md`) ද GitHub වෙත push කිරීමට අවශ්‍ය නැති නම් `.gitignore` වෙත `LEARNING_ROADMAP_START_HERE.md` එක් කරන්න.
