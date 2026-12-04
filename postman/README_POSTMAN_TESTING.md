# 🎬 Cine Cinema — Postman API Testing Guide

> **Complete guide for importing, configuring, and running every REST API test in the Cine Cinema (Cinema-Side) backend.**
>
> **Project Stack:** Java 21 · Spring Boot 4.1.2 · Gradle · PostgreSQL 18 (Docker) · Apache Kafka · gRPC (`port 9090`) · n8n (`port 5678`)
> **Backend URL:** `http://localhost:8082` · **Total Collection Requests:** **232** across **16 folders** (`00` – `15`)
> **Kafka & gRPC Specs:** `postman/Cine_Cinema_Kafka.asyncapi.yaml` & `postman/catalog.proto`
> **Verification Notice:** Synchronized directly from local Java source code (`NOT LIVE VERIFIED` against a live Postman Runner execution; backend unit/MVC tests verified offline).

---

## Table of Contents

1. [A. How to Import & Update Without Duplicates](#a-how-to-import--update-without-duplicates)
2. [B. How to Start the Cinema Backend](#b-how-to-start-the-cinema-backend)
3. [C. Authentication & Email Manual Copy Steps (Important)](#c-authentication--email-manual-copy-steps-important)
4. [D. Folder Structure (00 – 15)](#d-folder-structure-00--15)
5. [E. Separating Safe Smoke Tests from Destructive & Manual Tests](#e-separating-safe-smoke-tests-from-destructive--manual-tests)
6. [F. Troubleshooting](#f-troubleshooting)
7. [G. Test Image Setup for Poster Testing](#g-test-image-setup-for-poster-testing)

---

## A. How to Import & Update Without Duplicates

### Prerequisites

| Component | Details |
|---|---|
| **Postman Desktop** | v11+ recommended (HTTP + Kafka AsyncAPI + gRPC support) |
| **PostgreSQL (Docker)** | `docker compose up -d` (`cine-cinema-postgres`, port `5432`) |
| **Kafka (Docker)** | `docker compose -f compose.kafka.yml up -d` (`cine-kafka`, port `9092`) |
| **n8n (Port 5678)** | Required for Gmail authentication emails (`VERIFY_EMAIL`, `RESET_PASSWORD`, `LOGIN_OTP`) and Chatbot (`13`) |
| **Test Images** | `test_image/test.jpeg` and `test_image/test2.jpeg` |

### Files to Import

- `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json` *(HTTP REST collection: 232 requests / 16 folders)*
- `postman/Cine_Cinema_Local.postman_environment.json` *(67 environment variables, zero hardcoded secrets)*
- `postman/Cine_Cinema_Kafka.asyncapi.yaml` *(AsyncAPI 2.6.0 spec -> Specs -> Generate Collection)*
- `postman/catalog.proto` *(Protobuf schema for Postman gRPC `CatalogService/ListShowtimes` on `{{grpcTarget}}`)*

### Step-by-Step Import (Replace, Do Not Duplicate)

1. Open Postman Desktop and click **Import** (`Ctrl+O`).
2. Import both `Cine_Cinema_Complete_API_Tests.postman_collection.json` and `Cine_Cinema_Local.postman_environment.json`.
3. If Postman warns about existing IDs (`cine-cinema-api-tests-collection` / `a1b2c3d4-e5f6-7890-abcd-ef1234567890`), choose **Replace** (never *Import as Copy*).
4. Select **Cine Cinema - Local Development** in the top-right environment dropdown.
5. In **Current Value only** (never commit secrets), configure:
   - `managerEmail` and `managerPassword` (an existing verified manager account, or register a new one first)
   - `enrollmentKey` (matches `AUTH_MANAGER_ENROLLMENT_KEY` in `.env` — 64 hex chars)
   - `dailyReportApiKey` (matches `CINE_REPORT_API_KEY` in `.env`)
   - `authEmailWebhookSecret` (matches `N8N_AUTH_EMAIL_WEBHOOK_SECRET` in `.env`)
   - Leave `accessToken`, `oldAccessToken`, `challengeId`, `otp`, `verificationToken`, and `resetToken` empty initially.

---

## B. How to Start the Cinema Backend

Run Gradle commands inside `cinema-app-cinema-side/backend/`:

| Mode | Command | Endpoints Available |
|---|---|---|
| **Standard Mode** | `./gradlew bootRun` | All production REST endpoints (`00`–`10`, `11` manager REST, `12`, `13`, `14`) + gRPC `:9090`. Dev endpoints (`/api/dev/*`) return `404`. |
| **Dev Mode (Full Collection)** | `./gradlew bootRun --args='--spring.profiles.active=dev'` | Unlocks `/api/dev/reservations*` and `/api/dev/catalog*` tests inside Folder `11`. |
| **Dev + Kafka Consumer** | `./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true --app.kafka.reservation.kafka-cancellation-enabled=true'` | Also activates `ReservationKafkaConsumer` (`CREATE` & `CANCEL`) on `reservation.requests`. |

---

## C. Authentication & Email Manual Copy Steps (Important)

Spring Boot sends verification links, password reset links, and 6-digit login OTPs to **Gmail through n8n**. Postman cannot read your Gmail inbox automatically unless you configure a test email inbox API — so **never pretend email-dependent flows are fully automated**:

1. **Registration (`01 - Manager Registration`):**
   - `Register Manager - Valid` sends `X-Cine-Enrollment-Key: {{enrollmentKey}}`.
   - It creates a fresh unverified account (`email_verified = false`) and returns HTTP `201` (or `503` if saved while n8n is offline — in that case, use `Resend Verification` in Folder `02`, never re-register).
   - No JWT is issued on registration.
2. **Email Verification (`02 - Email Verification`):**
   - Open your Gmail inbox and inspect the verification link:
     `http://localhost:5173/verify-email#challengeId=<UUID>&token=<43_CHAR_TOKEN>`
   - Copy `<UUID>` into `{{challengeId}}` and `<43_CHAR_TOKEN>` into `{{verificationToken}}` (**Current Value**).
   - Run `Verify Email - Valid Token`.
3. **Two-Step Login (`03 - Login and OTP Authentication`):**
   - Run `Step 1 - Login Correct Credentials`. Postman automatically asserts that **no JWT is present** and saves `{{challengeId}}`.
   - Open Gmail, copy the 6-digit numeric OTP (preserving any leading zero like `048291`) into `{{otp}}` (**Current Value**).
   - Run `Step 2 - Verify OTP (Issues JWT)`. Postman verifies `accessToken` is present and stores `{{accessToken}}`.
4. **Forgot & Reset Password (`04 - Forgot and Reset Password`):**
   - Run `Forgot Password - Registered Email` (`202 Accepted`).
   - Open Gmail, inspect `/reset-password#challengeId=<UUID>&token=<43_CHAR_TOKEN>`, copy into `{{challengeId}}` and `{{resetToken}}`, and set `{{newPassword}}`.
   - Run `Reset Password - Valid Token`. All previous JWTs (`{{oldAccessToken}}`) become invalid immediately because `cinema.auth_version` increments.
5. **Logout (`05 - JWT and Session Security`):**
   - `POST /api/auth/logout` with `Bearer {{accessToken}}` increments `cinema.auth_version`, revoking **all active JWT sessions** for that manager account.

---

## D. Folder Structure (00 – 15)

| Folder | Coverage |
|---|---|
| **00 - Health and Connectivity** | `GET /api/hello` reachability probe (`404` expected unless added) |
| **01 - Manager Registration** | `POST /api/auth/register`, `X-Cine-Enrollment-Key`, 403/409/400 & 72-byte BCrypt validation |
| **02 - Email Verification** | `POST /api/auth/verify-email`, `POST /api/auth/resend-verification`, invalid/expired/reused/rate-limit tests |
| **03 - Login and OTP Authentication** | 2-step `POST /api/auth/login` (challenge only, no JWT) & `POST /api/auth/verify-otp` (issues JWT), unverified 403, wrong/malformed/expired/reused/replacement OTP, 429 |
| **04 - Forgot and Reset Password** | `POST /api/auth/forgot-password` (202 enumeration-safe), `POST /api/auth/reset-password`, old vs new password login |
| **05 - JWT and Session Security** | Missing/invalid/expired/legacy/revoked JWTs, `POST /api/auth/logout`, HTTP/JSON security checks |
| **06 - Cinema Profile** | `GET / PUT /api/cinema/profile`, rejects direct email change (`400`) |
| **07 - Movies** | CRUD, archive/restore (`PATCH /archive`), safe purge (`POST /purge`), filters, auth & validation |
| **08 - Movie Posters** | `POST / PUT / DELETE / GET /api/movies/{id}/poster` |
| **09 - Showtimes** | CRUD, filters, lifecycle fields, `PATCH /status`, `PATCH /price`, overlap & archived-movie checks, delete |
| **10 - Seat Availability** | `GET /api/showtimes/{id}/seats` |
| **11 - Reservations** | Manager list/filter/details/`PUT /paid`/`POST /cancel` + `DEV ONLY` `/api/dev/reservations*` & `/api/dev/catalog*` |
| **12 - Archived Records and History** | `GET /api/reservations/archive` & `GET /api/movies?archived=true` |
| **13 - AI Chatbot** | `POST /api/chatbot/message`, validation (`1..300`, `<=8` turns), rate limit (`10/60s`) |
| **14 - Daily Report Automation** | `GET /api/automation/daily-report` with `X-Cine-Report-Key` (`{{dailyReportApiKey}}`) |
| **15 - n8n Authentication Webhook Testing** | Direct manual webhook calls (`VERIFY_EMAIL`, `RESET_PASSWORD`, `LOGIN_OTP`) to `{{n8nBaseUrl}}/webhook/cine-auth-email` |

---

## E. Separating Safe Smoke Tests from Destructive & Manual Tests

Do **not** blindly click "Run All" across all 232 requests without filtering! Separate:
- **Normal Smoke Run (after obtaining `{{accessToken}}` via Step 1 + Step 2):** Folders `00`, `06`, `07` (excluding `[DESTRUCTIVE]` purge/delete if preserving sample data), `08` (with poster files attached), `09` (excluding `[DESTRUCTIVE]`), `10`, `12`, `14`.
- **Manual Email-Token Requests:** Marked `[MANUAL EMAIL VALUES]` / `[MANUAL OTP FROM GMAIL]` / `[MANUAL EXPIRY TEST]` in Folders `02`, `03`, `04`, `15`.
- **Password-Changing & Session-Revoking Requests:** Marked `[PASSWORD-CHANGING]` (Folder `04`) and `[SESSION-REVOKING - MANUAL]` (`Logout` in Folder `05`) — these invalidate `{{accessToken}}` or change `{{managerPassword}}`.
- **Rate-Limit Burst Tests:** Marked `[MANUAL BURST TEST]` / `[MANUAL ONLY]` (`02`, `03`, `13`) — intentionally trigger `429` limits and block subsequent requests for 1–15 minutes!
- **Destructive Cleanups:** Marked `[DESTRUCTIVE]` (`Purge Archived Movie`, `Delete Movie`, `Delete Eligible Completed Showtime`).

---

## F. Troubleshooting

| HTTP Status | Typical Cause | Resolution |
|---|---|---|
| `400` | Validation failed, malformed JSON, invalid OTP/token format, or attempting to change login email via `PUT /api/cinema/profile` | Check field messages in JSON response. |
| `401` | Missing/invalid/expired/legacy/revoked JWT, wrong password, or wrong/expired/reused/locked (5 tries) OTP | Re-authenticate with Step 1 + Step 2 OTP to refresh `{{accessToken}}`. |
| `403` | Missing/wrong `X-Cine-Enrollment-Key` on register, OR unverified manager trying Step 1 login | Set `{{enrollmentKey}}` from `.env`, or verify email via Folder `02`. |
| `404` | Missing entity ID OR calling `/api/dev/*` without `--spring.profiles.active=dev` | Start backend with `--spring.profiles.active=dev` for dev items in Folder `11`. |
| `409` | Duplicate email, overlapping showtime, archived movie showtime, booked showtime PUT edit, or invalid reservation state transition | Read `message` in `ApiErrorResponse`. |
| `429` | `AuthRateLimiter` or `ChatbotRateLimiter` fixed-window quota exceeded | Wait out the window (15 min / 60 min for auth, 60s for chatbot). |
| `502` / `503` | n8n unreachable or Gmail failed (`sent != true`) | Ensure n8n (`5678`), workflow secrets (`X-Cine-Auth-Key`), and Gmail OAuth credential are active. |

---

## G. Test Image Setup for Poster Testing

In `08 - Movie Posters -> Upload Poster` and `Replace Poster`:
1. Open **Body -> form-data**.
2. Set key `file` to type **File**.
3. Choose `test_image/test.jpeg` (or `test_image/test2.jpeg`).
4. Do not add a manual `Content-Type` header.
