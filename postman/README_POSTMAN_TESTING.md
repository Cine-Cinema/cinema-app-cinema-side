# 🎬 Cine Cinema — Postman API Testing Guide

> **Complete guide for importing, configuring, and running every REST API test in the Cine Cinema (Cinema-Side) backend.**
>
> **Project Stack:** Java 21 · Spring Boot 4.1.2 · Gradle · PostgreSQL (Docker) · Apache Kafka · gRPC (`port 9090`) · n8n AI Bot (`port 5678`)  
> **Backend URL:** `http://localhost:8082` · **Total Collection Requests:** **198** across **14 folders** (`00` – `13`)  
> **Kafka & gRPC Specs:** `postman/Cine_Cinema_Kafka.asyncapi.yaml` & `postman/catalog.proto`  
> **Verification Notice:** All requests, schemas, and rules are synchronized from local source code (`NOT LIVE VERIFIED` during this update).

---

## Table of Contents

1. [A. How to Import & Update Without Duplicates](#a-how-to-import--update-without-duplicates)
2. [B. How to Start the Cinema Backend](#b-how-to-start-the-cinema-backend)
3. [C. Complete Endpoint & Business Rule Guide](#c-complete-endpoint--business-rule-guide)
4. [D. Postman Collection Runner & Execution Order](#d-postman-collection-runner--execution-order)
5. [E. Troubleshooting](#e-troubleshooting)
6. [F. Sinhala Notes (සිංහල උපදෙස්)](#f-sinhala-notes-සිංහල-උපදෙස්)
7. [G. Test Image Setup for Poster Testing](#g-test-image-setup-for-poster-testing)

---

## A. How to Import & Update Without Duplicates

### Prerequisites

| Component | Details |
|---|---|
| **Postman Desktop** | v10+ / v11+ recommended (includes HTTP + gRPC support) |
| **PostgreSQL (Docker)** | `docker compose up -d` (`cine-cinema-postgres`, port `5432`) |
| **Kafka (Docker)** | `docker compose -f compose.kafka.yml up -d` (`cine-kafka`, port `9092`) — needed for dev catalog publishing and Kafka event flows |
| **n8n (Optional)** | Port `5678` (`http://127.0.0.1:5678/webhook/cine-manager-chat`) — needed only for Chatbot positive requests (`11.01`–`11.11`) |
| **Test Images** | `test_image/test.jpeg` (30,945 bytes) and `test_image/test2.jpeg` (60,456 bytes) |

### Files to Import

- `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json` *(HTTP REST collection: 198 requests / 14 folders)*
- `postman/Cine_Cinema_Local.postman_environment.json` *(Environment variables)*
- `postman/Cine_Cinema_Kafka.asyncapi.yaml` *(AsyncAPI 2.6.0 spec -> **Specs -> Generate Collection** for native Kafka Producers & Consumers)*
- `postman/catalog.proto` *(Protobuf schema for Postman gRPC `CatalogService/ListShowtimes` on `{{grpcTarget}}`)*

### Step-by-Step Import (Avoiding Duplicate Collections)

If you previously imported an older version of this collection or environment into Postman Desktop, follow these exact steps to avoid duplicates:

1. **Open Postman Desktop** -> click **Collections** in the left sidebar.
2. *(Optional clean approach)* If you see an older **"Cine Cinema - Complete API Tests"** collection with no personal edits you need to keep, right-click it -> **Delete**, and delete the old **"Cine Cinema - Local Development"** environment under **Environments**.
3. Click **Import** (top-left or `Ctrl+O`).
4. Select or drag-and-drop **both** files from `cinema-app-cinema-side/postman/`:
   - `Cine_Cinema_Complete_API_Tests.postman_collection.json`
   - `Cine_Cinema_Local.postman_environment.json`
5. If Postman shows a **Conflict / Already Exists** dialog because the collection/environment ID (`cine-cinema-api-tests-collection` / `a1b2c3d4-e5f6-7890-abcd-ef1234567890`) already exists:
   - Choose **Replace** (recommended) — **do NOT choose "Import as Copy"**, otherwise you will end up with duplicate collections/environments!
6. In the top-right **Environment dropdown**, select **"Cine Cinema - Local Development"**.
7. **Configure local login credentials (if logging into an existing Cinema account):**
   - Open **Environments** -> **Cine Cinema - Local Development**.
   - Fill `cinemaEmail` and `cinemaPassword` in **Current Value** only (leave `token` empty — Login sets it automatically).
   - Never commit real passwords or tokens into JSON files.
8. Run **01 - Authentication -> Login Cinema** (or **Register Cinema Account** on a fresh DB) to populate `{{token}}`.

---

## B. How to Start the Cinema Backend

Run Gradle commands inside `cinema-app-cinema-side/backend/`:

| Mode | Command | Endpoints Available |
|---|---|---|
| **Normal Mode** | `./gradlew bootRun` | All normal REST endpoints (`01`–`06`, `08`, `10`, `11`, `12`) + gRPC port `9090`. Dev endpoints (`/api/dev/*`) return `404`. |
| **Dev Mode (Recommended for full collection)** | `./gradlew bootRun --args='--spring.profiles.active=dev'` | Unlocks `POST /api/dev/reservations`, `POST /api/dev/reservations/{id}/cancel`, `POST /api/dev/catalog/publish`, and `POST /api/dev/catalog/publish-live/{showtimeId}` (needed for Folders `07`, `09`, and `12.10`). |
| **Dev + Kafka Consumer** | `./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true'` | Also activates `ReservationKafkaConsumer` on `reservation.requests` (`CREATE`). |
| **Full Kafka (with Cancel + Tombstones)** | `./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true --app.kafka.reservation.kafka-cancellation-enabled=true'` | Also processes `action: "CANCEL"` messages over Kafka. |

> **Required `.env` variables:** PostgreSQL credentials (`POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`), `JWT_SECRET` (Base64 >= 32 bytes), `KAFKA_BOOTSTRAP_SERVERS`, `CINEMA_PROFILE_ID` (used by `CatalogSnapshotService` and `DailyReportController`), `N8N_WEBHOOK_SECRET` (required by `ChatbotGatewayService` startup), and `CINE_REPORT_API_KEY` (>= 32 chars, required by `DailyReportController` startup).

---

## C. Complete Endpoint & Business Rule Guide

### 00 — Health & Connection (`GET /api/hello`)
- **Status:** `NOT IMPLEMENTED` (whitelisted as `permitAll()` in `SecurityConfig`, no controller exists -> expects `404` unless added).

### 01 — Authentication (`/api/auth/*` — Public)
- `POST /api/auth/register` (`201 Created`): Validates `name` (`<=100`), `address` (`<=200`, optional), `email` (`<=100`, valid email), `password` (`8..100`). Returns `CinemaResponse` (`id`, `name`, `address`, `email`; never `password`).
  - **Source Code Note:** In current `AuthService.java`, the `cinemaRepository.count() > 0` single-cinema check is commented out; `409 Conflict` currently triggers on duplicate email (`"This email is already registered"`).
- `POST /api/auth/login` (`200 OK`): Validates `email` and `password`. Returns `{"accessToken": "...", "tokenType": "Bearer"}`. Invalid email or wrong password returns `401` (`"Invalid email or password"`). Automatically saves `{{token}}`.
  - Pre-request fallback in Postman: Uses `{{testEmail}}` / `{{testPassword}}` from `Register`, or automatically falls back to your manually set `{{cinemaEmail}}` / `{{cinemaPassword}}`.

### 02 — Cinema Profile (`/api/cinema/profile` — JWT Required)
- `GET /api/cinema/profile` (`200 OK`): Reads `cinemaId` from `@AuthenticationPrincipal`. Returns `CinemaResponse` (no `password`).
- `PUT /api/cinema/profile` (`200 OK`): Updates `name`, optional `address` (blank saved as `null`), and normalized lowercase `email`. Rejects collision with another cinema's email with `409`.

### 03 — Movie Management (`/api/movies` — JWT Required)
- `GET /api/movies` & `GET /api/movies?archived=false|true` (`200 OK`): Returns `MovieResponse` list including `posterUrl`, `archived` (`boolean`), and `archivedAt` (`LocalDateTime | null`).
- `GET /api/movies/{id}` (`200 OK` / `404`).
- `POST /api/movies` (`201 Created`): `title` (`@NotBlank`, `<=150`), `description` (`<=500`), `durationMinutes` (`@NotNull`, `@Positive`).
- `PUT /api/movies/{id}` (`200 OK`): Updates metadata and publishes `CatalogRefreshRequestedEvent` for all related showtimes.
- `PATCH /api/movies/{id}/archive` (`200 OK`): Body `{"archived": true|false}`.
  - When `archived: true`: sets `archived=true`, `archivedAt=now`, deactivates all `active=true` showtimes for that movie and publishes Kafka updates, **without** cancelling existing customer reservations.
  - When `archived: false`: unarchives movie without auto-reactivating past/inactive showtimes.
- `POST /api/movies/{id}/purge` (`200 OK` — **DESTRUCTIVE**): Returns `MoviePurgeResponse` (`movieId`, `movieTitle`, `deletedShowtimesCount`, `archivedReservationsCount`, `posterDeleted`, `purgedAt`).
  - **Preconditions (enforced with `409 Conflict` if violated):** Movie MUST be `archived=true`; all its showtimes MUST be `COMPLETED` (`now >= end`); and NO showtime may have unsettled `CONFIRMED` reservations. Snapshots `PAID`/`CANCELLED`/`REJECTED` records to `reservation_archive` before deleting child tables, poster, and movie.
- `DELETE /api/movies/{id}` (`204 No Content` — **DESTRUCTIVE**): Deletes movie only if no `movie_image` or `showtime` references it (`409 Conflict` otherwise).

### 04 — Movie Poster Management (`/api/movies/{movieId}/poster`)
- `POST /api/movies/{movieId}/poster` (`201 Created`, JWT, `multipart/form-data` part `"file"`): Validates magic bytes via `ImageIO` (JPEG, PNG, WebP only), `<= 2 MiB`, max `6000x6000` / `20,000,000` pixels. Returns `409` if poster already exists.
- `PUT /api/movies/{movieId}/poster` (`200 OK`, JWT, `multipart/form-data` part `"file"`): Replaces existing poster (`404` if missing).
- `DELETE /api/movies/{movieId}/poster` (`204 No Content`, JWT): Deletes poster and triggers Kafka catalog refresh (`posterUrl: null`).
- `GET /api/movies/{movieId}/poster` (`200 OK`, **PUBLIC — No JWT**): Streams raw image bytes with verified `Content-Type` and `Content-Length`.

### 05, 06, 08 — Showtimes, Seat Availability & Status (`/api/showtimes/*` — JWT Required)
- **Single-Hall & Lifecycle Rules:**
  - `ShowtimeResponse` and `ShowtimeSeatAvailabilityResponse` both expose `lifecycleStatus` (`UPCOMING`, `IN_PROGRESS`, `COMPLETED`) and `bookable` (`active && !movie.archived && now < showStart`).
  - All timestamps use `Asia/Colombo` (`TimeConfig.CINEMA_TIME_ZONE`).
  - Overlapping screenings in the single hall return `409 Conflict` (back-to-back where `newStart == existingEnd` is allowed).
  - Archived movies cannot have showtimes created (`409`), assigned on update (`409`), or activated (`409`).
- `POST /api/showtimes` (`201 Created`), `GET /api/showtimes?date=&movieId=` (`200 OK`, `400` if `movieId <= 0`), `GET /api/showtimes/{id}` (`200 OK`), `GET /api/showtimes/{id}/seats` (`200 OK`).
- `PUT /api/showtimes/{id}` (`200 OK`): Once `CONFIRMED` or `PAID` bookings exist, `movieId`, `showDate`, `showTime`, `price`, and `seatsPerRow` are locked (`409`); `totalSeats` cannot be reduced below `highestReservedSeat` (`409`).
- `PATCH /api/showtimes/{id}/status` (`200 OK`): Body `{"active": true|false}`. Rejects reactivating started showtimes (`400`) or archived movies (`409`).
- `PATCH /api/showtimes/{id}/price` (`200 OK`): Body `{"price": 1950.00}` (`> 0.00`, max `8` integer + `2` decimal digits).
  - **Key Rule:** Allowed even when `CONFIRMED`/`PAID` reservations exist! **Never** alters `totalAmount` on already-created reservations; future bookings use the new price and Kafka catalog updates after commit. Rejected (`400`) once the showtime has started.
- `DELETE /api/showtimes/{id}` (`204 No Content` — **DESTRUCTIVE**): Only succeeds for `COMPLETED` showtimes with zero `CONFIRMED` (unsettled) reservations (`409` otherwise). Snapshots historical bookings to `reservation_archive` before deleting.

### 07 — Reservation Testing (`DEV ONLY` — `/api/dev/reservations/*` — JWT + `dev` Profile)
- `POST /api/dev/reservations` (`200 OK` for `CONFIRMED` or `REJECTED`; `400` for DTO errors; `404` if showtime missing):
  - Request: `{reservationId (UUID), showtimeId, customerId, customerName, seatNumbers: [int...], expectedPrice (optional)}`.
  - Rejections return HTTP `200` with `status: "REJECTED"` and descriptive `reason` (inactive showtime, archived movie, already started, duplicate seats in request, seat > `totalSeats`, already reserved seat, stale `expectedPrice` mismatch, amount limit).
  - Duplicate `reservationId` with matching details returns original result idempotently.
- `POST /api/dev/reservations/{reservationId}/cancel` (`200 OK` / `400` if `customerId` missing):
  - Tests customer cancellation (`CancelReservationRequest {customerId (required > 0), reason}`). Returns `ReservationCancellationResult` (`action: "CANCEL"`, `outcome: "ACCEPTED"|"REJECTED"`, `status`, `reason`, `releasedSeats`, `cancelledAt`).

### 09 — Catalog Development APIs (`DEV ONLY` — `/api/dev/catalog/*` — JWT + `dev` Profile)
- `POST /api/dev/catalog/publish` (`200 OK`): Publishes a manually supplied snapshot containing numeric `showtimeId` (15 fields including `durationMinutes`) to Kafka `cinema.catalog`.
- `POST /api/dev/catalog/publish-live/{showtimeId}` (`200 OK`): Reads real committed DB state via `CatalogSnapshotService` and publishes the 15-field snapshot to Kafka `cinema.catalog`.

### 11 — Manager AI Chatbot (`POST /api/chatbot/message` — JWT Required)
- **Gateway Architecture:** Postman -> Spring Boot (`8082`, JWT auth) -> Private n8n webhook (`http://127.0.0.1:5678/webhook/cine-manager-chat` with server-side `X-Cine-Chat-Key`). **Never** call n8n directly from Postman or store `N8N_WEBHOOK_SECRET` in Postman!
- **Request (`ChatRequest`):**
  ```json
  {
    "message": "What movies are available tomorrow?",
    "history": [
      { "role": "user", "content": "..." },
      { "role": "assistant", "content": "..." }
    ]
  }
  ```
- **Validation Rules:** `message` 1–300 non-blank chars (`400`); `history` max 8 turns (`400`), `role` strictly `"user"` or `"assistant"` (`400`), `content` 1–1000 non-blank chars (`400`).
- **Rate Limit:** **10 requests per 60 seconds** per `cinemaId` (`429 Too Many Requests`). Validation checks run *before* rate limiting, so `400` tests do not consume quota.
- **Response (`ChatReply`):** `{"reply": "...", "intent": "...", "actionId": "OPEN_..." | null}`. Allowed `actionId`s: `OPEN_DASHBOARD`, `OPEN_MOVIES`, `OPEN_SHOWTIMES`, `OPEN_SEATS`, `OPEN_RESERVATIONS`, `OPEN_PROFILE`.
- **Gateway Errors:** `502 Bad Gateway` (invalid n8n response), `503 Service Unavailable` (n8n unreachable).

### 12 — Manager Reservation Management (`/api/reservations/*` — JWT Required)
- **Supported Cinema Statuses:** `CONFIRMED`, `PAID`, `CANCELLED`, `REJECTED` (`PENDING` is Fan-only; passing `?status=PENDING` returns `400 Bad Request`).
- `GET /api/reservations?showtimeId=&status=` (`200 OK`): Lists `ManagerReservationResponse` newest-first.
- `GET /api/reservations/{reservationId}` (`200 OK`): Returns single reservation (validates UUID -> `400`, missing -> `404`). For `CANCELLED` bookings, original seats are still returned via `reservation_seat_history`.
- `PUT /api/reservations/{reservationId}/paid` (`200 OK` — **MUTATION**): `CONFIRMED -> PAID`, `PAID -> PAID` (idempotent), `REJECTED`/`CANCELLED` -> `409 Conflict`.
- `POST /api/reservations/{reservationId}/cancel` (`200 OK` — **MUTATION**): Optional body `{"reason": "..."}`. `CONFIRMED -> CANCELLED` (releases `reservation_seat`, copies seats to `reservation_seat_history`, publishes Kafka catalog refresh), `CANCELLED -> CANCELLED` (idempotent), `PAID`/`REJECTED` -> `409 Conflict`.
- `GET /api/reservations/archive` (`200 OK`): Lists immutable `ReservationArchive` snapshots preserved after deleting completed showtimes or purging movies.

### 13 — Daily Report Automation (`GET /api/automation/daily-report` — Secret Header Auth)
- **Authentication:** Whitelisted in `SecurityConfig` (`permitAll()`), but `DailyReportController` validates the `X-Cine-Report-Key` header in constant time against `CINE_REPORT_API_KEY` (>= 32 chars). Missing or wrong key returns `401 Unauthorized` (`"Invalid report key"`).
- **Environment Setup:** Paste your local `CINE_REPORT_API_KEY` into `dailyReportKey` **Current Value** in Postman Environment before running `01. Get Daily Report (Valid Secret Key)` (never commit the real key).
- **Response (`200 OK`):** Read-only summary containing `cinemaName`, `reportDate`, `asOf`, `timezone` (`"Asia/Colombo"`), `todayShowtimes`, and `reservationStatistics` (`scope`, `timezone`, `overall`, `createdToday`, `cancelledToday`).

---

## D. Postman Collection Runner & Execution Order

### Safe vs Manual / Rate-Limited Folders
- **Run sequentially when testing end-to-end REST flows (requires `--spring.profiles.active=dev`):**
  `00` -> `01` -> `02` -> `03` -> `04` *(attach images for poster upload/replace)* -> `05` -> `06` -> `07` -> `08` -> `09` -> `12` -> `13` *(set `dailyReportKey` for 13.01)* -> `10`.
- **Folder `11 - Manager AI Chatbot`:**
  - Tests `11.12`–`11.19` (validation & auth) can run anytime without n8n or rate-limit impact.
  - Tests `11.01`–`11.11` require n8n + LLM running on port `5678` and are subject to the **10 requests / 60 seconds** limit (do not run all 11 in <60s or the 11th will return `429`).
  - Test `11.20` (`Rate Limit Exceeded 429`) is `[MANUAL ONLY]` — exclude it from default collection runs!
- **Destructive / Manual-Setup Requests:**
  - `03`: `Purge Archived Movie [DESTRUCTIVE]` & `Delete Movie (No Dependents) [DESTRUCTIVE]` operate on disposable test movies (`disposableMovieId`, `disposableDeleteMovieId`), never `{{movieId}}`.
  - `05`: `Delete Eligible Completed Showtime [DESTRUCTIVE - MANUAL]` requires manually setting `completedShowtimeId`.
  - `12`: `10. Setup Disposable Reservation for Manager Cancel (DEV ONLY)` uses seats `[7, 8]` on `reservationShowtimeId` so real bookings are untouched.

---

## E. Troubleshooting

| Symptom / Status | Actual Cause in Backend | Solution |
|---|---|---|
| **HTTP `400` (Map `{field: msg}`)** | `@Valid` Bean Validation failed (`RegisterRequest`, `MovieRequest`, `ShowtimeRequest`, etc.) | Fix the reported field(s). |
| **HTTP `400` (`ApiErrorResponse`)** | Malformed JSON (`HttpMessageNotReadableException`), invalid query enum like `?status=PENDING` (`MethodArgumentTypeMismatchException`), invalid UUID, past showtime, `seatsPerRow > totalSeats`, or chatbot validation (`1–300` chars, `<= 8` history turns, `user`/`assistant` roles only) | Check JSON syntax, ISO date `YYYY-MM-DD`, time `HH:mm:ss`, UUID format, or parameter values. |
| **HTTP `401`** | Missing `Authorization: Bearer {{token}}` (`"Authentication required"`) or expired/tampered JWT (`"Invalid or expired JWT"`) | Run `01 - Authentication -> Login Cinema` to refresh `{{token}}` (1-hour lifetime). |
| **HTTP `404`** | Missing movie/poster/showtime/reservation, missing `CINEMA_PROFILE_ID` for live catalog publish, OR calling `/api/dev/*` without `--spring.profiles.active=dev` | Verify ID variables and ensure `--spring.profiles.active=dev` is active for Folders `07`, `09`, `12.10`. |
| **HTTP `409`** | Duplicate email; FK constraint deleting movie with poster/showtime; overlapping hall time; `PUT /api/showtimes/{id}` changing locked fields when booked; deleting upcoming/in-progress showtime or one with `CONFIRMED` reservations; purging non-archived movie; paying/cancelling `PAID` or `REJECTED` reservation | Check the `message` field in `ApiErrorResponse` and satisfy preconditions (e.g., use `PATCH /price` for booked future showtime prices). |
| **HTTP `429`** | `ChatbotRateLimiter` exceeded (`>10` valid requests within 60 seconds for the same `cinemaId`) | Wait 60 seconds before sending more valid chatbot prompts. |
| **HTTP `502` / `503`** | Chatbot n8n gateway returned malformed payload (`502`) or n8n (`http://127.0.0.1:5678`) is down (`503`) | Start n8n locally and verify the webhook & `N8N_WEBHOOK_SECRET` match `.env`. |
| **Poster Upload `400` / `413`** | Missing file part `"file"`, non-JPEG/PNG/WebP bytes, dimensions > `6000x6000` / `20M` px, or > `2 MB` | Use Postman `Body -> form-data`, key=`file` (Type=`File`), and do **not** set a manual `Content-Type` header. |

---

## F. Sinhala Notes (සිංහල උපදෙස්)

### 1. Authentication — ලියාපදිංචිය සහ පිවිසුම
`POST /api/auth/register` සහ `/api/auth/login` මඟින් Manager ගිණුම් ලියාපදිංචිය හා JWT Bearer token ලබාගැනීම සිදු කරයි (`cinema` table). සැලකිය යුතුයි: දැනට `AuthService.java` හි single-cinema `count() > 0` check එක comment කර ඇති බැවින් `409 Conflict` ලැබෙන්නේ එකම email එක නැවත භාවිතා කළ විටය. Login සාර්ථක වූ විට (`200 OK`) `{{token}}` ස්වයංක්‍රීයව save වේ.

### 2. Cinema Profile — සිනමා ප්‍රොෆයිලය
`GET` සහ `PUT /api/cinema/profile` මඟින් JWT token එකේ `cinemaId` අනුව `cinema` වගුවේ නම, ලිපිනය සහ email කියවීම හා යාවත්කාලීන කිරීම සිදු කරයි. Response එකේ කිසිවිටෙකත් `password` ඇතුළත් නොවේ.

### 3. Movies (CRUD, Archive, Purge) — චිත්‍රපට කළමනාකරණය
`movie` වගුවේ CRUD වලට අමතරව දැන් `GET /api/movies?archived=true|false`, `PATCH /api/movies/{id}/archive`, සහ `POST /api/movies/{id}/purge` ඇත. Movie එකක් archive කළ විට active showtimes ස්වයංක්‍රීයව deactivate වන නමුත් පවතින customer bookings අවලංගු නොවේ. `purge` මඟින් archive කළ සහ සියලුම showtimes අවසන් වූ (unsettled `CONFIRMED` bookings නොමැති) චිත්‍රපටයක් `reservation_archive` හි ඉතිහාසය සුරැක ස්ථිරව මකා දමයි.

### 4. Movie Posters — පෝස්ටර් කළමනාකරණය
`POST`/`PUT`/`DELETE /api/movies/{movieId}/poster` සඳහා Manager JWT අවශ්‍ය වන අතර `movie_image` වගුවේ binary image bytes (JPEG/PNG/WebP, max 2 MB) සුරකී. `GET /api/movies/{movieId}/poster` පොදු (`permitAll`) වේ. සෑම poster වෙනස්කමකදීම Kafka `cinema.catalog` refresh සිදු වේ.

### 5. Showtimes, Lifecycle & Price — ප්‍රදර්ශන කාල, ජීවන චක්‍රය සහ මිල
තනි hall එකක් පමණක් ඇති නිසා overlap වන showtimes `409 Conflict` ලෙස අවහිර වේ. සෑම `ShowtimeResponse` එකකම `lifecycleStatus` (`UPCOMING`, `IN_PROGRESS`, `COMPLETED`) සහ `bookable` ලැබේ. Reservations ඇති future showtime එකක මිල වෙනස් කිරීමට `PUT` නොව `PATCH /api/showtimes/{id}/price` භාවිතා කළ යුතු අතර, එමඟින් පැරණි reservations වල `totalAmount` වෙනස් නොවේ. `DELETE /api/showtimes/{id}` ක්‍රියාත්මක වන්නේ `COMPLETED` සහ unsettled `CONFIRMED` bookings නොමැති showtimes සඳහා පමණි.

### 6. Seat Availability — ආසන ලබාගත හැකි බව
`GET /api/showtimes/{id}/seats` මඟින් `reservedSeats`, `availableSeats`, `active`, `lifecycleStatus`, සහ `bookable` පෙන්වයි. Cancellation එකකින් පසු නිදහස් වූ ආසන නැවත available ලෙස පෙන්වයි.

### 7. Reservations (`dev` සහ Manager REST) — වෙන්කිරීම් කළමනාකරණය
`07` folder එක `dev` profile එකෙන් `/api/dev/reservations` හරහා booking confirmation, stale `expectedPrice` rejection, සහ customer cancellation පරීක්ෂා කරයි. `12` folder එක normal production endpoints (`/api/reservations/*`) මඟින් Manager හට list/filter (`CONFIRMED`, `PAID`, `CANCELLED`, `REJECTED`), detail, mark `PAID` (`PUT /paid`), unpaid cancel (`POST /cancel` — `reservation_seat_history` හි ආසන සුරකී), සහ archived history (`GET /archive`) පරීක්ෂා කරයි. `PAID` හෝ `REJECTED` bookings cancel කිරීම හෝ නැවත paid කිරීම `409` ලෙස අවහිර කෙරේ.

### 8. Manager AI Chatbot — කළමනාකරු AI සහායක
`POST /api/chatbot/message` endpoint එක Manager JWT සහිතව Spring Boot (`8082`) වෙත පණිවිඩ යවා localhost n8n (`5678`) හරහා AI පිළිතුරු ලබාගනී. Message අකුරු `1–300`, history turns `<= 8` (`user`/`assistant` පමණි), සහ එක් cinema ගිණුමකට මිනිත්තුවකට requests `10` ක rate limit (`429`) ක්‍රියාත්මක වේ.

### 9. Dev Catalog, Daily Report, Kafka & gRPC
`POST /api/dev/catalog/publish-live/{showtimeId}` (15-field snapshot), `GET /api/automation/daily-report` (`X-Cine-Report-Key`), automatic `CatalogAfterCommitListener`, Kafka `CANCEL` handling, සහ gRPC `CatalogService.ListShowtimes` (`port 9090`) දැන් සම්පූර්ණයෙන්ම implement කර ඇත. Postman තුළම Kafka පරීක්ෂා කිරීමට `postman/Cine_Cinema_Kafka.asyncapi.yaml` ද, gRPC සඳහා `postman/catalog.proto` ද භාවිතා කළ හැක ([KAFKA_AND_GRPC_TESTING.md](./KAFKA_AND_GRPC_TESTING.md) බලන්න).

---

## G. Test Image Setup for Poster Testing

Available test files in `cinema-app-cinema-side/test_image/`:
- `test_image/test.jpeg` (30,945 bytes)
- `test_image/test2.jpeg` (60,456 bytes)

In Postman for `Upload Poster` (`POST`) and `Replace Poster` (`PUT`):
1. Open the **Body** tab -> select **form-data**.
2. On key `file`, change the type dropdown on the right from **Text** to **File**.
3. Click **Select Files** and choose `test_image/test.jpeg` (or `test2.jpeg`).
4. Do **not** manually add a `Content-Type` header; Postman generates the multipart boundary automatically.
