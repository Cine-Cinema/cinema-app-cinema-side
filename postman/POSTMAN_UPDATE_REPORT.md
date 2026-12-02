# 📋 Cine Cinema — Postman Synchronization & Update Report

> **Update Date:** 2026-12-01 (Latest follow-up sync: 2026-12-02 — see Section M)  
> **Scope:** Cinema-Side Spring Boot Backend (`server.port=8082`, gRPC `port=9090`, n8n Gateway `port=5678`)  
> **Verification Mode:** Offline source-code audit & static JSON/schema/variable validation (`NOT LIVE VERIFIED` — no live requests executed against running services per safety instructions).

---

## A. Existing Collection Request Count

- **Previous total requests:** **80** requests across **11 folders** (`00` – `10`)
  - `00 - Health and Connection Tests`: 1
  - `01 - Authentication`: 10
  - `02 - Cinema Profile Management`: 6
  - `03 - Movie Management`: 10
  - `04 - Movie Poster Management`: 9
  - `05 - Showtime Management`: 16
  - `06 - Showtime Seat Availability`: 3
  - `07 - Reservation Testing (DEV PROFILE)`: 11
  - `08 - Showtime Status Toggle`: 5
  - `09 - Development-Only APIs (DEV PROFILE)`: 3
  - `10 - Negative and Security Tests`: 6

---

## B. Updated Collection Request Count

- **Updated total requests:** **169** requests across **13 folders** (`00` – `12`)
  - `00 - Health and Connection Tests`: 1 *(unchanged count, description updated)*
  - `01 - Authentication`: 13 *(+3)*
  - `02 - Cinema Profile Management`: 10 *(+4)*
  - `03 - Movie Management`: 24 *(+14)*
  - `04 - Movie Poster Management`: 15 *(+6)*
  - `05 - Showtime Management`: 24 *(+8)*
  - `06 - Showtime Seat Availability`: 3 *(unchanged count, assertions updated)*
  - `07 - Reservation Testing (DEV PROFILE)`: 20 *(+9)*
  - `08 - Showtime Status Toggle`: 5 *(unchanged count, assertions updated)*
  - `09 - Development-Only APIs (DEV PROFILE)`: 6 *(+3)*
  - `10 - Negative and Security Tests`: 7 *(+1)*
  - `11 - Manager AI Chatbot`: 20 *(new folder)*
  - `12 - Manager Reservation Management`: 21 *(new folder)*
- **Total automated `pm.test()` assertions:** **397** (up from 224)

---

## C. Newly Added API Requests (+89 Requests)

### Folder 01 — Authentication (+3)
- `Register - Invalid Email Format` (`POST /api/auth/register` -> `400`)
- `Register - Missing Email` (`POST /api/auth/register` -> `400`)
- `Register - Missing Password` (`POST /api/auth/register` -> `400`)

### Folder 02 — Cinema Profile Management (+4)
- `Update Profile - Update Email` (`PUT /api/cinema/profile` -> `200`, syncs `{{testEmail}}`)
- `Update Profile - No Token` (`PUT /api/cinema/profile` -> `401`)
- `Update Profile - Invalid Token` (`PUT /api/cinema/profile` -> `401`)
- `Update Profile - Duplicate Email Conflict [REQUIRES MANUAL 2ND ACCOUNT]` (`PUT /api/cinema/profile` -> `409` if 2nd account exists)

### Folder 03 — Movie Management (+14)
- `Get Active Movies (?archived=false)` (`GET /api/movies?archived=false`)
- `Get Archived Movies (?archived=true)` (`GET /api/movies?archived=true`)
- `Create Disposable Movie for Archive and Purge` (`POST /api/movies`, saves `{{disposableMovieId}}`)
- `Purge Movie - Reject Non-Archived Movie (409)` (`POST /api/movies/{{disposableMovieId}}/purge`)
- `Archive Movie` (`PATCH /api/movies/{{disposableMovieId}}/archive`, `{"archived": true}`)
- `Restore (Unarchive) Movie` (`PATCH /api/movies/{{disposableMovieId}}/archive`, `{"archived": false}`)
- `Archive Movie - Missing Archived Flag (400)` (`PATCH /api/movies/{{disposableMovieId}}/archive`)
- `Archive Movie - Invalid Movie ID (404)` (`PATCH /api/movies/99999/archive`)
- `Purge Movie - Invalid Movie ID (404)` (`POST /api/movies/99999/purge`)
- `Re-archive Disposable Movie for Purge [MUTATION]` (`PATCH /api/movies/{{disposableMovieId}}/archive`)
- `Purge Archived Movie [DESTRUCTIVE]` (`POST /api/movies/{{disposableMovieId}}/purge`)
- `Create Disposable Movie for Delete Test` (`POST /api/movies`, saves `{{disposableDeleteMovieId}}`)
- `Delete Movie (No Dependents) [DESTRUCTIVE]` (`DELETE /api/movies/{{disposableDeleteMovieId}}`)
- `Delete Movie - Invalid ID (404)` (`DELETE /api/movies/99999`)

### Folder 04 — Movie Poster Management (+6)
- `Create Temp Movie Without Poster (Setup)` (`POST /api/movies`, replaces racy async `pm.sendRequest` for `{{noPosterMovieId}}`)
- `Upload Poster - Missing File` (`POST /api/movies/{{movieId}}/poster` -> `400`)
- `Upload Poster - Unsupported or Invalid File [MANUAL FILE]` (`POST /api/movies/{{movieId}}/poster` -> `400`)
- `Upload Poster - Oversized File (>2MB) [MANUAL FILE]` (`POST /api/movies/{{movieId}}/poster` -> `400` / `413`)
- `Replace Poster - No Auth` (`PUT /api/movies/{{movieId}}/poster` -> `401`)
- `Delete Poster - No Auth` (`DELETE /api/movies/{{movieId}}/poster` -> `401`)

### Folder 05 — Showtime Management (+8)
- `Update Showtime Ticket Price (PATCH)` (`PATCH /api/showtimes/{{showtimeId}}/price`)
- `Update Showtime Price - Zero or Negative (400)` (`PATCH /api/showtimes/{{showtimeId}}/price`)
- `Update Showtime Price - Invalid Showtime ID (404)` (`PATCH /api/showtimes/99999/price`)
- `Create Showtime - Invalid Date/Time Format (400)` (`POST /api/showtimes`)
- `Create Showtime - Zero Seats Per Row (400)` (`POST /api/showtimes`)
- `Create Showtime - Malformed Request Body (400)` (`POST /api/showtimes`)
- `Delete Showtime - Reject Upcoming Showtime (409)` (`DELETE /api/showtimes/{{showtimeId}}`)
- `Delete Eligible Completed Showtime [DESTRUCTIVE - MANUAL]` (`DELETE /api/showtimes/{{completedShowtimeId}}`)

### Folder 07 — Reservation Testing (DEV PROFILE) (+9)
- `Reject Stale Expected Price (DEV ONLY)` (`POST /api/dev/reservations` with `expectedPrice` mismatch)
- `Confirm Second Reservation for Customer Cancel Test (DEV ONLY)` (`POST /api/dev/reservations`, saves `{{cancellableReservationId}}`)
- `Customer Cancel Reservation - Wrong Customer ID (DEV ONLY)` (`POST /api/dev/reservations/{{cancellableReservationId}}/cancel`)
- `Customer Cancel Reservation - Missing Customer ID (DEV ONLY)` (`POST /api/dev/reservations/{{cancellableReservationId}}/cancel`)
- `Customer Cancel Reservation - Valid [MUTATION] (DEV ONLY)` (`POST /api/dev/reservations/{{cancellableReservationId}}/cancel`)
- `Customer Cancel Reservation - Idempotent Repeat (DEV ONLY)` (`POST /api/dev/reservations/{{cancellableReservationId}}/cancel`)
- `Verify Cancelled Seats Released in Availability` (`GET /api/showtimes/{{reservationShowtimeId}}/seats`)
- `Update Booked Showtime Price via PATCH (Allowed)` (`PATCH /api/showtimes/{{reservationShowtimeId}}/price`)
- `Reject Price Change via PUT on Booked Showtime (409)` (`PUT /api/showtimes/{{reservationShowtimeId}}`)

### Folder 09 — Development-Only APIs (DEV PROFILE) (+3)
- `Publish Live Catalog Snapshot from DB (DEV ONLY)` (`POST /api/dev/catalog/publish-live/{{showtimeId}}`)
- `Publish Live Catalog - Non-existent Showtime (DEV ONLY)` (`POST /api/dev/catalog/publish-live/99999`)
- `Publish Live Catalog - No Auth (DEV ONLY)` (`POST /api/dev/catalog/publish-live/{{showtimeId}}`)

### Folder 10 — Negative and Security Tests (+1)
- `Delete Movie - Has Showtimes (FK Conflict 409)` (`DELETE /api/movies/{{movieId}}`)

### Folder 11 — Manager AI Chatbot (+20 New Folder)
- `01` – `11`: Positive AI manager questions (`POST /api/chatbot/message`) covering simple greeting, cinema profile, movies, tomorrow showtimes, ticket prices, available seats, reservation stats, CONFIRMED/PAID/CANCELLED counts, cancellation rules, Sinhala question, and valid multi-turn history
- `12` – `17`: Validation failures (`400`: missing message, blank message, >300 chars, invalid `system` role, >8 turns history, >1000 char history content)
- `18` – `19`: Security tests (`401`: no JWT, invalid JWT)
- `20`: `20. Chatbot - Rate Limit Exceeded 429 [MANUAL ONLY - DO NOT RUN IN DEFAULT RUN]`

### Folder 12 — Manager Reservation Management (+21 New Folder)
- `01` – `06`: List reservations (`GET /api/reservations`), filter by `status=CONFIRMED`, `showtimeId`, both, invalid `status=PENDING` (`400`), non-positive `showtimeId=-1` (`400`)
- `07` – `09`: Get reservation by UUID (`GET /api/reservations/{{confirmedReservationId}}`, verifying original `totalAmount=3000.00` stayed untouched after showtime price changed to `2000.00`), invalid UUID (`400`), non-existent UUID (`404`)
- `10` – `14`: Disposable booking setup (`DEV ONLY`), Manager cancel (`POST /api/reservations/{{managerCancelReservationId}}/cancel`), idempotent cancel repeat, read cancelled reservation state (`seatNumbers` preserved via `reservation_seat_history`), reject mark paid on `CANCELLED` (`409`)
- `15` – `19`: Mark `CONFIRMED` as `PAID` (`PUT /api/reservations/{{confirmedReservationId}}/paid`), idempotent repeat `PAID`, reject cancel of `PAID` (`409`), reject pay/cancel on `REJECTED` (`409`)
- `20`: List archived reservation history (`GET /api/reservations/archive`)
- `21`: Unauthenticated request (`GET /api/reservations` -> `401`)

---

## D. Updated Existing Requests

- **Collection Root (`info.description`):** Updated to reflect all 13 folders, newly implemented modules, dev profile markers, and safety notes (preserving `_postman_id` and v2.1.0 schema).
- **Folder `00` (`GET Hello Endpoint`):** Clarified that `/api/hello` is `permitAll()` in `SecurityConfig` with no implementing controller (`404` expected).
- **Folder `01` (`Register Cinema Account`, `Login Cinema`, `Register - Duplicate Cinema`):** Added `address` check, added pre-request fallback from `cinemaEmail`/`cinemaPassword` into `testEmail`/`testPassword` for manual login, and updated descriptions to note `cinemaRepository.count() > 0` is currently commented out in `AuthService.java`.
- **Folder `02` (`Get Cinema Profile`, `Update Cinema Profile`):** Added explicit assertions ensuring `password`/`passwordHash` are absent, and handled manual login flows where `cinemaId` wasn't populated via Register.
- **Folder `03` (`Create Movie`, `Get Movie by ID`, `Get All Movies`, `Update Movie`):** Updated test assertions to verify new `MovieResponse` fields (`archived`, `archivedAt`).
- **Folder `04` (`Upload Poster`, `Replace Poster`, `Get Poster - No Poster Movie`):** Updated descriptions to reference `test_image/test.jpeg` and `test_image/test2.jpeg`, and replaced the racy async `pm.sendRequest` pre-request in `Get Poster - No Poster Movie` with a synchronous setup step.
- **Folder `05` (`Create Showtime`, `Get Showtime by ID`, `Get All Showtimes`, `Update Showtime`):** Updated test assertions for new `ShowtimeResponse` fields (`lifecycleStatus`, `bookable`).
- **Folder `06` (`Get Seat Availability`, `Verify Initial Availability`):** Updated test assertions for new `ShowtimeSeatAvailabilityResponse` fields (`lifecycleStatus`, `bookable`).
- **Folder `07` (`Create Second Test Showtime for Reservations` + Dev requests):** Added `lifecycleStatus` & `bookable` assertions and clearly prefixed dev-only descriptions.
- **Folder `08` (`Deactivate Showtime`, `Reactivate Showtime`):** Added `bookable` and `lifecycleStatus` assertions.
- **Folder `09` (`Publish Catalog Snapshot`):** Updated request JSON body from outdated `"movieTitle"` test structure to the exact 14-field approved catalog snapshot schema (`cinemaName`, `movieId`, `title`, `description`, `posterUrl`, `showtimeId`, `showDate`, `showTime`, `price`, `totalSeats`, `seatsPerRow`, `reservedSeats`, `availableSeats`, `active`).

---

## E. Removed or Deprecated Requests

- **Zero valid requests were deleted.** All 80 original requests remain preserved in-place in folders `00` – `10`.
- Only the asynchronous `pm.sendRequest` pre-request script inside `04 - Movie Poster Management -> Get Poster - No Poster Movie` was refactored into an explicit synchronous preceding request (`Create Temp Movie Without Poster (Setup)`) to prevent race conditions during Collection Runner execution.

---

## F. Missing or Unsupported Endpoints Discovered

1. **`GET /api/hello` (`NOT IMPLEMENTED`):** Whitelisted as `permitAll()` in `SecurityConfig.java`, but no controller defines `@GetMapping("/api/hello")`. Kept in Folder `00` with `oneOf([200, 404])` check.
2. **Customer-side Reservation Status `PENDING` (`NOT SUPPORTED ON CINEMA SIDE`):** Cinema's `ReservationStatus` enum supports only `CONFIRMED`, `REJECTED`, `PAID`, `CANCELLED` (`PENDING` exists only on the Fan side). Tested explicitly with `GET /api/reservations?status=PENDING` expecting `400 Bad Request`.
3. **Single-Cinema Registration Guard Commented Out:** `AuthController` Javadoc still describes "only one cinema account is permitted", while `AuthService.java` lines 62–68 (`cinemaRepository.count() > 0`) are currently commented out — only `existsByEmail(email)` enforces uniqueness (`409`).
4. **No Direct REST Endpoint for Kafka or gRPC Methods:** Kafka consumers/producers and `CatalogGrpcService.ListShowtimes` are documented separately in `KAFKA_AND_GRPC_TESTING.md` without inventing fake REST endpoints.

---

## G. Updated Environment Variables

Updated `postman/Cine_Cinema_Local.postman_environment.json` (preserving environment `id` and `secret` types with empty credential values):
- **Kept & sanitized stale LAN IPs:**
  - `baseUrl` = `http://localhost:8082`
  - `cinemaHost` = `localhost` *(changed from stale `10.20.11.179`)*
  - `fanHost` = `""` *(cleared stale `10.20.11.143`; supply manually for cross-computer testing)*
  - `kafkaBroker` = `localhost:9092` *(changed from stale `10.20.11.179:9092`; override manually for LAN)*
- **Added new environment variables:**
  - `grpcTarget` = `localhost:9090`
  - `disposableMovieId`, `disposableDeleteMovieId`, `noPosterMovieId`
  - `completedShowtimeId`
  - `reservationShowDate`, `reservationShowTime` (`14:00:00`)
  - `cancellableReservationId`, `managerCancelReservationId`, `duplicateSeatReservationId`, `stalePriceReservationId`
  - `duplicateInRequestReservationId`, `invalidSeatReservationId`, `missingNameReservationId`, `invalidShowtimeReservationId`, `inactiveShowtimeReservationId`
  - `availableSeatsAfterReservation`
  - `testEmail`, `testName`, `testPassword` (`secret`), `testMovieDescription`
  - `updatedCinemaName`, `updatedCinemaAddress`, `updatedMovieTitle`
  - `longDescription`, `chatbotLongMessage`, `chatbotLongContent`
- **Total defined variables:** **52** (100% of all 38 variables referenced by the collection are defined; zero uninitialized references).

---

## H. Updated Documentation Files

1. `postman/API_TEST_CASES.md` — Expanded from 79 rows to all **169** test cases across folders `00` – `12`, corrected port/status inaccuracies, and aligned with current DTOs and exception handling.
2. `postman/README_POSTMAN_TESTING.md` — Updated for all 13 folders, safe non-duplicate Postman import steps, Movie archive/purge, Showtime lifecycle & `PATCH /price`, Manager Reservations, AI Chatbot (`5678` gateway, `429` rate limits), and updated Sinhala explanations.
3. `postman/KAFKA_AND_GRPC_TESTING.md` — Updated to reflect that **both** automatic Kafka catalog publishing (`CatalogAfterCommitListener` + `POST /api/dev/catalog/publish-live/{showtimeId}` + `CREATE`/`CANCEL` on `reservation.requests`) **and** gRPC `CatalogService.ListShowtimes` (`port 9090`, `catalog.proto`) are **IMPLEMENTED**.
4. `postman/POSTMAN_UPDATE_REPORT.md` — This synchronization report.

---

## I. JSON & Static Validation Results

- **Collection JSON syntax (`json.load`):** Passed (valid Postman Collection v2.1.0 schema)
- **Environment JSON syntax (`json.load`):** Passed (valid Postman Environment schema)
- **Variable consistency check:** Passed (`38` unique referenced variables in collection, `0` missing from environment JSON)
- **Duplicate check:** Passed (`0` duplicate request names within folders)
- **Raw request body JSON syntax check:** Passed (`0` invalid JSON bodies outside intentional malformed-JSON negative tests)
- **JavaScript bracket/quote balance check across 190 script blocks (`397` `pm.test()` assertions):** Passed (`0` mismatches/unclosed strings)
- **Secrets audit:** Passed (`token`, `cinemaPassword`, `testPassword` are empty strings `""` with type `"secret"`; `N8N_WEBHOOK_SECRET`, `JWT_SECRET`, and DB passwords are NOT present anywhere in `postman/`)
- **Live execution status:** `NOT LIVE VERIFIED` (zero HTTP, DB, Kafka, gRPC, or n8n requests sent per safety instructions)

---

## J. Requests Requiring Manual Configuration / Special Care

| Request / Area | Manual Requirement |
|---|---|
| **Manual Cinema Login (`01 -> Login Cinema`)** | If skipping `Register Cinema Account`, enter existing `cinemaEmail` and `cinemaPassword` in environment **Current Value** before running. |
| **Duplicate Email Profile (`02 -> Update Profile - Duplicate Email Conflict`)** | Only returns `409` if a second cinema row exists in PostgreSQL and you supply its email. |
| **Movie Purge / Delete (`03 -> Purge Archived Movie`, `Delete Movie`)** | Marked `[DESTRUCTIVE]`; uses disposable test movies (`disposableMovieId`, `disposableDeleteMovieId`), never `movieId`. |
| **Poster Upload/Replace/Invalid/Oversized (`04`)** | Manually attach `test_image/test.jpeg`, `test_image/test2.jpeg`, a non-image file, or a >2MB file in Postman `Body -> form-data -> file`. |
| **Delete Completed Showtime (`05 -> Delete Eligible Completed Showtime`)** | Marked `[DESTRUCTIVE - MANUAL]`; requires manually setting `completedShowtimeId` to a `COMPLETED` showtime with zero `CONFIRMED` reservations. |
| **Dev Profile Requests (`07`, `09`, `12.10`)** | Require backend started with `--spring.profiles.active=dev`; Folder `09` also requires Kafka reachable and `CINEMA_PROFILE_ID` configured. |
| **Chatbot Positive Prompts (`11.01`–`11.11`)** | Require n8n running on port `5678` with valid `N8N_WEBHOOK_SECRET` in backend `.env`; max **10 requests / 60s** per `cinemaId`. |
| **Chatbot Rate Limit (`11.20`)** | Marked `[MANUAL ONLY - DO NOT RUN IN DEFAULT RUN]`; requires sending >10 valid chatbot requests within 60 seconds. |

---

## K. Discrepancies Found Between Current Source Code & Old Postman Files

1. **Lesson 1.70 (`publish-live`) & Automatic Sync:** Old docs claimed `/api/dev/catalog/publish-live/{showtimeId}` was "NOT IMPLEMENTED" — it is now implemented in `CatalogDevController`, alongside automatic `AFTER_COMMIT` Kafka publishing via `CatalogAfterCommitListener`.
2. **gRPC `CatalogService`:** Old `KAFKA_AND_GRPC_TESTING.md` & `API_TEST_CASES.md` claimed gRPC was "Planned / Not Yet Implemented" — `CatalogGrpcService` (`@GrpcService`), `catalog.proto`, and `spring-boot-starter-grpc-server` (`port 9090`) are now implemented.
3. **Manager Reservation Endpoints (`/api/reservations/*`):** Old docs claimed reservation listing, detail, and mark-paid were "Planned" — all 5 endpoints (`GET /`, `GET /{id}`, `PUT /{id}/paid`, `POST /{id}/cancel`, `GET /archive`) are now implemented in `ReservationController`.
4. **Movie Archive & Purge (`PATCH /archive`, `POST /purge`):** Added in `MovieController` and `CatalogCleanupService`; `MovieResponse` now returns `archived` and `archivedAt`.
5. **Showtime Lifecycle, Price `PATCH`, & Delete:** `ShowtimeResponse` & `ShowtimeSeatAvailabilityResponse` now include `lifecycleStatus` (`UPCOMING`, `IN_PROGRESS`, `COMPLETED`) and `bookable`; `PATCH /api/showtimes/{id}/price` and `DELETE /api/showtimes/{id}` were added.
6. **Manager AI Chatbot (`/api/chatbot/message`):** Entirely new module (`ChatbotController`, `ChatbotGatewayService`, `ChatbotContextService`, `ChatbotRateLimiter`, `ReservationStatisticsService`) had zero Postman coverage previously.
7. **Old `API_TEST_CASES.md` & `README_POSTMAN_TESTING.md` Errors Corrected:**
   - Old `README_POSTMAN_TESTING.md` incorrectly showed `"reservedSeats": ["A1", "A2"]` and `"customerId": "customer-001"` in prose examples (actual Java DTOs use numeric `List<Integer>` seat numbers and `Long customerId`).
   - Old `API_TEST_CASES.md` showed `409 Conflict` / `400 Bad Request` for taken/out-of-range seats in `/api/dev/reservations`, whereas `ReservationService` actually returns `200 OK` with `"status": "REJECTED"` and a `reason` string.
   - Old `Folder 04` (`Get Poster - No Poster Movie`) used an asynchronous `pm.sendRequest` in pre-request script that could race against request execution; fixed via synchronous setup request.
   - Old `Folder 09` catalog snapshot body used `"movieTitle"` instead of `"title"` and omitted several fields from the 14-field approved snapshot schema.
   - `AuthService.java` currently has the single-cinema `count() > 0` check commented out, meaning duplicate checks currently happen only on email (`existsByEmail`).

---

## L. Exact Files Changed / Created (2026-12-01)

- **Updated:** `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json`
- **Updated:** `postman/Cine_Cinema_Local.postman_environment.json`
- **Updated:** `postman/API_TEST_CASES.md`
- **Updated:** `postman/README_POSTMAN_TESTING.md`
- **Updated:** `postman/KAFKA_AND_GRPC_TESTING.md`
- **Created:** `postman/POSTMAN_UPDATE_REPORT.md`

*(Zero files outside `postman/` were modified, created, or deleted during the 2026-12-01 update.)*

---

## M. Follow-Up Sync (2026-12-02): Native Postman Kafka/gRPC Specs, Daily Report & Missing Edge Cases

### M.1 Why Postman Collection Format v2.1.0 Was Kept Separate From Kafka & gRPC Specs
- **Schema boundary:** Postman Collection Format v2.1.0 (`Cine_Cinema_Complete_API_Tests.postman_collection.json`) only defines HTTP/REST requests. Placing synthetic non-HTTP items inside it breaks strict Postman v2.1 schema validation and Collection Runner runs.
- **Native Postman multi-protocol solution (Postman v11.x):**
  - **Kafka:** Added `postman/Cine_Cinema_Kafka.asyncapi.yaml` (AsyncAPI `2.6.0` with `kafka` protocol bindings), which Postman imports via **Import / Specs -> Generate Collection** into native Kafka Producer & Consumer requests for `cinema.catalog`, `reservation.requests` (`CREATE` & `CANCEL`), `reservation.results`, and `cine.connection-test`.
  - **gRPC:** Added `postman/catalog.proto` (an exact self-contained copy of `backend/src/main/proto/catalog.proto`) so users importing the `postman/` directory into Postman (**New -> gRPC** or **Import**) can invoke `cinecinema.catalog.v1.CatalogService/ListShowtimes` on `{{grpcTarget}}` (`localhost:9090`) and assert the 15-field `ShowtimeSnapshot` response.
  - **15-field Catalog Snapshot fix:** Aligned `Cine_Cinema_Kafka.asyncapi.yaml`, Folder `09`, `KAFKA_AND_GRPC_TESTING.md`, and `README_POSTMAN_TESTING.md` with `CatalogSnapshotService.java` (`15` fields including `"durationMinutes"`) and `catalog.proto` (`duration_minutes = 15`), fixing earlier references to 14 fields.

### M.2 Expanded Collection Counts (`169` -> `198` Requests, `13` -> `14` Folders, `397` -> `449` `pm.test()` Assertions)
- **Implemented HTTP Endpoints Covered:** **34** across **10** controllers (+ 1 whitelisted `/api/hello` probe) — added `DailyReportController` (`GET /api/automation/daily-report`).
- **Folder breakdown of additions (`+29` requests):**
  - `02 - Cinema Profile Management`: `10` -> **`11`** (`+1`: `Update Profile - Missing Email (400)`)
  - `03 - Movie Management`: `24` -> **`29`** (`+5`: `Update Movie - Invalid ID (404)`, `Update Movie - No Auth (401)`, `Get Movies - Invalid Archived Filter (400)`, `Archive Movie - No Auth (401)`, `Delete Movie - No Auth (401)`)
  - `04 - Movie Poster Management`: `15` -> **`16`** (`+1`: `Get Poster - Invalid Movie ID (404)`)
  - `05 - Showtime Management`: `24` -> **`33`** (`+9`: self-contained 4-step archived-movie showtime block [`Create Temp Movie for Archived Showtime Test`, `Archive Temp Movie for Showtime Test`, `Create Showtime - Reject Archived Movie (409)`, `Cleanup Temp Archived Movie`] + `Update Showtime - Invalid ID (404)`, `Update Showtime Price - Missing Price (400)`, `Update Showtime Price - No Auth (401)`, `Delete Showtime - Invalid ID (404)`, `Delete Showtime - No Auth (401)`)
  - `07 - Reservation Testing (DEV PROFILE)`: `20` -> **`23`** (`+3`: `Customer Cancel Reservation - Non-Existent UUID (DEV ONLY)`, `Customer Cancel Reservation - Invalid UUID Format (400) (DEV ONLY)`, `Update Booked Showtime - Increase Total Seats (Allowed)`)
  - `09 - Development-Only APIs (DEV PROFILE)`: `6` -> **`8`** (`+2`: updated `Publish Catalog Snapshot` & `Publish Live Catalog Snapshot from DB (DEV ONLY)` to 15 fields, plus `Publish Catalog - Negative Showtime ID (400)` and `Publish Catalog - No Auth (401)`)
  - `12 - Manager Reservation Management`: `21` -> **`26`** (`+5`: `22. Reject Customer Cancel on PAID Reservation (DEV ONLY)`, `23. Mark Paid - Invalid UUID Format (400)`, `24. Mark Paid - Non-Existent UUID (404)`, `25. Cancel Reservation - Invalid UUID Format (400)`, `26. Cancel Reservation - Non-Existent UUID (404)`)
  - `13 - Daily Report Automation` *(New)*: **`3`** (`01. Get Daily Report (Valid Secret Key)`, `02. Get Daily Report - Missing Secret Key (401)`, `03. Get Daily Report - Invalid Secret Key (401)` using `X-Cine-Report-Key` header)
- **Updated Environment Variables (`52` -> `54`):** Added `archivedShowtimeMovieId` (`default`, `""`) and `dailyReportKey` (`secret`, `""`, no hardcoded secret committed).

### M.3 Additional Files Created / Updated (2026-12-02)
- **Created:** `postman/Cine_Cinema_Kafka.asyncapi.yaml`
- **Created:** `postman/catalog.proto`
- **Updated:** `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json`
- **Updated:** `postman/Cine_Cinema_Local.postman_environment.json`
- **Updated:** `postman/API_TEST_CASES.md`
- **Updated:** `postman/KAFKA_AND_GRPC_TESTING.md`
- **Updated:** `postman/README_POSTMAN_TESTING.md`
- **Updated:** `postman/POSTMAN_UPDATE_REPORT.md`
- **Updated:** `docs/guides/POSTMAN_GUIDE_SI.md`
