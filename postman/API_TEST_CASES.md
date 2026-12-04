# 🎬 Cine Cinema — API Test Case Matrix

> **Project:** Cine Cinema (Cinema-Side Backend, Spring Boot 4.1.2, Port `8082`)
> **Collection:** `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json`
> **Environment:** `postman/Cine_Cinema_Local.postman_environment.json` (`67` variables, zero secrets)
> **Total Postman Collection Requests:** **232** across **16 folders** (`00` – `15`)
> **Live Execution Status:** `NOT LIVE VERIFIED` inside Postman Runner; static JSON/JS/schema validated offline.

---

## 📖 Status Legend

| Tag | Meaning |
|---|---|
| `IMPLEMENTED` | Endpoint exists in local Spring Boot controllers and is mapped in Postman |
| `DEV ONLY` | Requires `--spring.profiles.active=dev` (returns `404` otherwise) |
| `MANUAL` | Requires manual Gmail value (`otp`, `verificationToken`, `resetToken`), file attachment, burst loop, or intentional expiry wait |
| `PASSWORD-CHANGING` | Modifies manager password & revokes prior JWTs |
| `DESTRUCTIVE` | Deletes test records or revokes active session tokens |

---

## 00. Health & Connectivity (1 Request)

| ID | Request Name | Method | Endpoint | Expected | Notes |
|---|---|---|---|---|---|
| HEALTH-001 | `GET Hello Endpoint` | `GET` | `/api/hello` | `404` (or `200`) | Whitelisted in `SecurityConfig`; no backing controller |

---

## 01. Manager Registration (9 Requests)

| ID | Request Name | Method | Endpoint | Auth / Header | Expected | Notes |
|---|---|---|---|---|---|---|
| REG-001 | `Register Manager - Valid (With Enrollment Key)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `201` (or `503`) | Saves `{{testEmail}}`; `503` if account saved while n8n offline; never issues JWT |
| REG-002 | `Register - Missing Enrollment Key (403)` | `POST` | `/api/auth/register` | None | `403` | Rejects open public registration |
| REG-003 | `Register - Incorrect Enrollment Key (403)` | `POST` | `/api/auth/register` | Wrong key | `403` | Constant-time mismatch |
| REG-004 | `Register - Duplicate Email (409)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `409` | `"This email is already registered"` |
| REG-005 | `Register - Missing Name (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Validation error on `name` |
| REG-006 | `Register - Invalid Email Format (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Validation error on `email` |
| REG-007 | `Register - Missing Email (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Validation error on `email` |
| REG-008 | `Register - Short Password (<8 chars) (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Validation error on `password` |
| REG-009 | `Register - Password Exceeding 72 UTF-8 Bytes (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | BCrypt 72-byte guard |

---

## 02. Email Verification (8 Requests)

| ID | Request Name | Method | Endpoint | Input | Expected | Notes |
|---|---|---|---|---|---|---|
| VER-001 | `Verify Email - Valid Token [MANUAL EMAIL VALUES]` | `POST` | `/api/auth/verify-email` | `{{challengeId}}`, `{{verificationToken}}` | `200` | Copy values from Gmail `#challengeId=...&token=...` |
| VER-002 | `Verify Email - Reused Token After Consumption (400) [MANUAL]` | `POST` | `/api/auth/verify-email` | Consumed challenge/token | `400` | Single-use enforcement |
| VER-003 | `Verify Email - Invalid Token (Well-Formed Wrong Secret) (400)` | `POST` | `/api/auth/verify-email` | Wrong 43-char token | `400` | `"Invalid or expired verification link"` |
| VER-004 | `Verify Email - Malformed Token Format (400)` | `POST` | `/api/auth/verify-email` | `"invalid-short-token"` | `400` | Bean Validation `@Pattern` failure |
| VER-005 | `Verify Email - Expired Token (400) [MANUAL EXPIRY TEST]` | `POST` | `/api/auth/verify-email` | >30 min old token | `400` | 30-minute expiration |
| VER-006 | `Resend Verification - Valid Credentials (200)` | `POST` | `/api/auth/resend-verification` | `{{managerEmail}}`, `{{managerPassword}}` | `200` | Supports newly saved & legacy pre-existing unverified managers |
| VER-007 | `Resend Verification - Wrong Password (401)` | `POST` | `/api/auth/resend-verification` | Wrong password | `401` | Credentials required |
| VER-008 | `Resend Verification - Rate Limit Exceeded (429) [MANUAL BURST TEST]` | `POST` | `/api/auth/resend-verification` | >3 req / 15m | `429` | Exclude from default smoke runs |

---

## 03. Login and OTP Authentication (12 Requests)

| ID | Request Name | Method | Endpoint | Input | Expected | Notes |
|---|---|---|---|---|---|---|
| AUTH-001 | `Step 1 - Login Correct Credentials (Returns OTP Challenge, No JWT)` | `POST` | `/api/auth/login` | `{{managerEmail}}`, `{{managerPassword}}` | `200` | Saves `{{challengeId}}`; asserts `status="OTP_REQUIRED"` & NO `accessToken` |
| AUTH-002 | `Step 2 - Verify OTP (Issues JWT) [MANUAL OTP FROM GMAIL]` | `POST` | `/api/auth/verify-otp` | `{{challengeId}}`, `{{otp}}` | `200` | Saves `{{accessToken}}` only after OTP succeeds |
| AUTH-003 | `Step 2 - Reused OTP Rejected (401) [MANUAL]` | `POST` | `/api/auth/verify-otp` | Consumed OTP | `401` | Replay blocked |
| AUTH-004 | `Step 1 - Request Replacement OTP (Invalidates Previous OTP)` | `POST` | `/api/auth/login` | Credentials again | `200` | Invalidates older `LOGIN_OTP` challenge |
| AUTH-005 | `Step 2 - Incorrect OTP Code (401)` | `POST` | `/api/auth/verify-otp` | `"000000"` | `401` | Persists `failedAttempts` (locked at 5) |
| AUTH-006 | `Step 2 - Malformed OTP Code (400)` | `POST` | `/api/auth/verify-otp` | `"12A"` | `400` | `@Pattern("[0-9]{6}")` |
| AUTH-007 | `Step 2 - Expired OTP Code (401) [MANUAL EXPIRY TEST]` | `POST` | `/api/auth/verify-otp` | >5 min old OTP | `401` | 5-minute OTP expiry |
| AUTH-008 | `Step 1 - Login Unverified Account (403) [MANUAL UNVERIFIED EMAIL]` | `POST` | `/api/auth/login` | `{{testEmail}}`, `{{testPassword}}` | `403` | `"Please verify your email address"` |
| AUTH-009 | `Step 1 - Login Invalid Email (401)` | `POST` | `/api/auth/login` | Unknown email | `401` | Dummy BCrypt mitigates timing leaks |
| AUTH-010 | `Step 1 - Login Wrong Password (401)` | `POST` | `/api/auth/login` | Wrong password | `401` | `"Invalid email or password"` |
| AUTH-011 | `Step 1 - Login Malformed Email (400)` | `POST` | `/api/auth/login` | `"not-an-email"` | `400` | Validation error |
| AUTH-012 | `Step 1 - Login Rate Limit Exceeded (429) [MANUAL BURST TEST]` | `POST` | `/api/auth/login` | >5 req / 15m per email | `429` | Exclude from default smoke runs |

---

## 04. Forgot and Reset Password (9 Requests)

| ID | Request Name | Method | Endpoint | Input | Expected | Notes |
|---|---|---|---|---|---|---|
| PWD-001 | `Forgot Password - Registered Email (202 Accepted)` | `POST` | `/api/auth/forgot-password` | `{{managerEmail}}` | `202` | Queues reset email if verified |
| PWD-002 | `Forgot Password - Unknown Email (202 Enumeration-Safe)` | `POST` | `/api/auth/forgot-password` | Unknown email | `202` | Identical generic message |
| PWD-003 | `Forgot Password - Invalid Email Format (400)` | `POST` | `/api/auth/forgot-password` | `"not-an-email"` | `400` | Validation error |
| PWD-004 | `Reset Password - Valid Token [PASSWORD-CHANGING - MANUAL EMAIL TOKEN]` | `POST` | `/api/auth/reset-password` | `{{challengeId}}`, `{{resetToken}}`, `{{newPassword}}` | `200` | Revokes `{{oldAccessToken}}`; no JWT issued |
| PWD-005 | `Reset Password - Reused Token Rejected (400) [MANUAL]` | `POST` | `/api/auth/reset-password` | Consumed reset token | `400` | Single-use enforcement |
| PWD-006 | `Reset Password - Invalid Token (400)` | `POST` | `/api/auth/reset-password` | Wrong token | `400` | Generic invalid/expired message |
| PWD-007 | `Reset Password - Expired Token (400) [MANUAL EXPIRY TEST]` | `POST` | `/api/auth/reset-password` | >15 min old token | `400` | 15-minute expiration |
| PWD-008 | `Login With Old Password After Reset (401) [PASSWORD-CHANGING]` | `POST` | `/api/auth/login` | Old password | `401` | Old password rejected |
| PWD-009 | `Login With New Password After Reset (200 OTP_REQUIRED) [PASSWORD-CHANGING]` | `POST` | `/api/auth/login` | `{{newPassword}}` | `200` | Issues fresh OTP challenge |

---

## 05. JWT and Session Security (13 Requests)

| ID | Request Name | Method | Endpoint | Auth | Expected | Notes |
|---|---|---|---|---|---|---|
| SEC-001 | `Valid JWT - Access Protected Profile (200)` | `GET` | `/api/cinema/profile` | `{{accessToken}}` | `200` | Valid OTP-verified JWT |
| SEC-002 | `Missing JWT - Access Protected Endpoint (401)` | `GET` | `/api/cinema/profile` | None | `401` | `"Authentication required"` |
| SEC-003 | `Invalid JWT - Signature/Format Rejected (401)` | `GET` | `/api/cinema/profile` | `invalid.jwt.token` | `401` | `"Invalid or expired JWT"` |
| SEC-004 | `Expired JWT - Rejected (401) [MANUAL EXPIRED TOKEN]` | `GET` | `/api/cinema/profile` | `{{expiredJwt}}` | `401` | Expired JWT rejected |
| SEC-005 | `Legacy JWT Without otp_verified Claim - Rejected (401) [MANUAL LEGACY TOKEN]` | `GET` | `/api/cinema/profile` | `{{legacyJwt}}` | `401` | Pre-OTP JWT rejected by `JwtService` |
| SEC-006 | `Revoked JWT After Password Reset - Rejected (401) [MANUAL]` | `GET` | `/api/cinema/profile` | `{{oldAccessToken}}` | `401` | `ver` mismatch after reset/logout |
| SEC-007 | `Logout - Revoke All Active Sessions (200) [SESSION-REVOKING - MANUAL]` | `POST` | `/api/auth/logout` | `{{accessToken}}` | `200` | Increments `auth_version`, revokes ALL sessions |
| SEC-008 | `Verify Old JWT Rejected After Logout (401) [MANUAL]` | `GET` | `/api/cinema/profile` | `{{oldAccessToken}}` | `401` | Confirms server-side revocation |
| SEC-009..013 | Malformed JSON (`400`), Missing Body (`400`), Wrong Method (`405`), Non-existent Route (`404`), Movie FK Delete Conflict (`409`) | Mixed | Mixed | `{{accessToken}}` | `400/404/405/409` | Preserved negative security suite |

---

## 06 – 14. Core Workspace, Automation & Webhook Suites (178 Requests)

| Folder | Count | Endpoints Covered | Key Notes |
|---|---:|---|---|
| **06 - Cinema Profile** | 10 | `GET / PUT /api/cinema/profile` | Includes `Update Profile - Reject Direct Email Change (400)` (`"Login email cannot be changed directly"`); obsolete `200 Update Email` removed |
| **07 - Movies** | 29 | `GET/POST/PUT/DELETE /api/movies*`, `PATCH /archive`, `POST /purge` | Includes `[DESTRUCTIVE]` purge/delete on disposable IDs |
| **08 - Movie Posters** | 16 | `POST/PUT/DELETE/GET /api/movies/{id}/poster` | Binary JPEG/PNG/WebP checks & public `GET` |
| **09 - Showtimes** | 37 | `GET/POST/PUT/DELETE /api/showtimes*`, `PATCH /status`, `PATCH /price` | Single-hall overlap, `lifecycleStatus`, `bookable`, archived movie guard |
| **10 - Seat Availability** | 3 | `GET /api/showtimes/{id}/seats` | Live seat map & `reservedSeats` array |
| **11 - Reservations** | 56 | `/api/reservations*` + `DEV ONLY` `/api/dev/reservations*` & `/api/dev/catalog*` | `PUT /paid`, `POST /cancel`, idempotency, stale `expectedPrice`, 15-field snapshots |
| **12 - Archived Records and History** | 3 | `GET /api/reservations/archive`, `GET /api/movies?archived=true` | Immutable `ReservationArchive` snapshots + 401 guard |
| **13 - AI Chatbot** | 20 | `POST /api/chatbot/message` | `1..300` chars, `<=8` history turns, `10/60s` rate limit (`429`) |
| **14 - Daily Report Automation** | 3 | `GET /api/automation/daily-report` | `X-Cine-Report-Key: {{dailyReportApiKey}}` |
| **15 - n8n Authentication Webhook Testing** | 3 | `POST {{n8nBaseUrl}}/webhook/cine-auth-email` | Manual template tests (`LOGIN_OTP`, `VERIFY_EMAIL`, `RESET_PASSWORD`) with `X-Cine-Auth-Key` |

---

## ℹ️ Non-REST Protocols (Native Postman & CLI Support)

- **Apache Kafka (`9092`):** [`Cine_Cinema_Kafka.asyncapi.yaml`](./Cine_Cinema_Kafka.asyncapi.yaml) (`cinema.catalog`, `reservation.requests`, `reservation.results`, `cine.connection-test`)
- **gRPC (`9090`):** [`catalog.proto`](./catalog.proto) (`CatalogService/ListShowtimes`) — see [KAFKA_AND_GRPC_TESTING.md](./KAFKA_AND_GRPC_TESTING.md)
