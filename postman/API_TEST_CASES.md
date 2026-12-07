# 🎬 Cine Cinema — API Test Case Matrix

> **Project:** Cine Cinema (Cinema-Side Backend, Spring Boot 4.1.2, Port `8082`)
> **Collection:** [`Cine_Cinema_Complete_API_Tests.postman_collection.json`](./Cine_Cinema_Complete_API_Tests.postman_collection.json)
> **Environment:** [`Cine_Cinema_Local.postman_environment.json`](./Cine_Cinema_Local.postman_environment.json) (`84` variables, zero exported secrets)
> **Total Postman Collection Requests:** **279** across **17 top-level folders** (`00` – `16`, including `7` subfolders in Folder `16`)
> **Implemented HTTP Endpoints Covered:** **41** across **10** `@RestController` classes (+ `/api/hello` probe + 3 n8n webhook tests)
> **Execution Notice:** Synchronized directly from local Java source code and validated offline (`Static validation passed`; `NOT LIVE VERIFIED` inside Postman Runner).

---

## 📖 Status & Safety Legend

| Tag / Flag | Meaning |
|---|---|
| `IMPLEMENTED` | Endpoint exists in local Spring Boot controllers and is mapped in Postman |
| `DEV ONLY` | Requires `--spring.profiles.active=dev` (returns `404` otherwise) |
| `MANUAL` | Requires manual Gmail value (`otp`, `verificationToken`, `resetToken`), file attachment, burst iterations, or real time elapsed |
| `MANUAL EXPIRY TEST` | Requires temporary dev TTL override (`app.jwt.expiration-ms=30000` / short `app.jwt.refresh-expiration-ms`) and real waiting — never forge expired signatures |
| `SESSION-REVOKING - MANUAL` | Increments `cinema.auth_version` and revokes active sessions (`allowSessionRevocationTests=true` opt-in guard) |
| `PASSWORD-CHANGING - MANUAL` | Modifies manager password in PostgreSQL and revokes all prior tokens (`allowPasswordChangingTests=true` opt-in guard) |
| `MANUAL BURST TEST` | Intentionally exceeds rate-limit quota for 1–15 minutes (`allowRateLimitTests=true` opt-in guard) |
| `DESTRUCTIVE` | Permanently purges/deletes test records (`allowDestructiveTests=true` opt-in guard) |

---

## 00. Health & Connectivity (1 Request)

| ID | Request Name | Method | Endpoint | Expected | Mode | Notes |
|---|---|---|---|---|---|---|
| HEALTH-001 | `GET Hello Endpoint` | `GET` | `/api/hello` | `404` (or `200`) | Automated-Safe | Whitelisted in `SecurityConfig`; no backing controller |

---

## 01. Manager Registration (9 Requests)

| ID | Request Name | Method | Endpoint | Auth / Header | Expected | Mode | Notes |
|---|---|---|---|---|---|---|---|
| REG-001 | `Register Manager - Valid (With Enrollment Key)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `201` (or `503`) | Automated-Safe | Saves `{{testEmail}}`; never issues JWT or cookie |
| REG-002 | `Register - Missing Enrollment Key (403)` | `POST` | `/api/auth/register` | None | `403` | Automated-Safe | Rejects open public registration |
| REG-003 | `Register - Incorrect Enrollment Key (403)` | `POST` | `/api/auth/register` | Wrong key | `403` | Automated-Safe | Constant-time comparison failure |
| REG-004 | `Register - Duplicate Email (409)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `409` | Automated-Safe | `"This email is already registered"` |
| REG-005 | `Register - Missing Name (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Automated-Safe | Validation error on `name` |
| REG-006 | `Register - Invalid Email Format (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Automated-Safe | Validation error on `email` |
| REG-007 | `Register - Missing Email (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Automated-Safe | Validation error on `email` |
| REG-008 | `Register - Short Password (<8 chars) (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Automated-Safe | Validation error on `password` |
| REG-009 | `Register - Password Exceeding 72 UTF-8 Bytes (400)` | `POST` | `/api/auth/register` | `X-Cine-Enrollment-Key` | `400` | Automated-Safe | BCrypt 72-byte limit enforced |

---

## 02. Email Verification (8 Requests)

| ID | Request Name | Method | Endpoint | Input / Guard | Expected | Mode | Notes |
|---|---|---|---|---|---|---|---|
| VER-001 | `Verify Email - Valid Token [MANUAL EMAIL VALUES]` | `POST` | `/api/auth/verify-email` | `{{challengeId}}`, `{{verificationToken}}` | `200` | Manual | Copy link values from Gmail |
| VER-002 | `Verify Email - Reused Token After Consumption (400) [MANUAL]` | `POST` | `/api/auth/verify-email` | Consumed token | `400` | Manual | Single-use enforcement |
| VER-003 | `Verify Email - Invalid Token (Well-Formed Wrong Secret) (400)` | `POST` | `/api/auth/verify-email` | Wrong 43-char secret | `400` | Automated-Safe | `"Invalid or expired verification link"` |
| VER-004 | `Verify Email - Malformed Token Format (400)` | `POST` | `/api/auth/verify-email` | `"invalid-short-token"` | `400` | Automated-Safe | Bean Validation `@Pattern` failure |
| VER-005 | `Verify Email - Expired Token (400) [MANUAL EXPIRY TEST]` | `POST` | `/api/auth/verify-email` | >30 min old token | `400` | Manual | 30-minute expiry window |
| VER-006 | `Resend Verification - Valid Credentials (200)` | `POST` | `/api/auth/resend-verification` | `{{managerEmail}}`, `{{managerPassword}}` | `200` | Automated-Safe | Sends new verification link |
| VER-007 | `Resend Verification - Wrong Password (401)` | `POST` | `/api/auth/resend-verification` | Wrong password | `401` | Automated-Safe | Credentials required |
| VER-008 | `Resend Verification - Rate Limit Exceeded (429) [MANUAL BURST TEST]` | `POST` | `/api/auth/resend-verification` | Opt-in: `allowRateLimitTests=true` | `429` | Manual Opt-In | >3 req/15m email or 10/15m IP |

---

## 03. Login and OTP Authentication (12 Requests — Updated for Refresh Cookie)

| ID | Request Name | Method | Endpoint | Input / Guard | Expected | Mode | Notes |
|---|---|---|---|---|---|---|---|
| AUTH-001 | `Step 1 - Login Correct Credentials (Returns OTP Challenge, No JWT)` | `POST` | `/api/auth/login` | `{{managerEmail}}`, `{{managerPassword}}` | `200` | Automated-Safe | Saves `{{challengeId}}`; asserts `OTP_REQUIRED`, NO `accessToken`, NO `refreshToken`, NO `cine_refresh_token` cookie |
| AUTH-002 | `Step 2 - Verify OTP (Issues JWT) [MANUAL OTP FROM GMAIL]` | `POST` | `/api/auth/verify-otp` | `{{challengeId}}`, `{{otp}}` | `200` | Manual | Checks HS256 JWT (`sub`, `ver`, `otp_verified=true`, `iat`, `exp`, `expectedAccessTokenLifetimeMs`), `Cache-Control: no-store`, NO `refreshToken` in JSON, `Set-Cookie: cine_refresh_token` (`HttpOnly`, `SameSite=Strict`, `Path=/api/auth`, positive `Max-Age`, `Secure` per `expectedSecureCookie`), saves `{{accessToken}}` & non-secret cookie metadata |
| AUTH-003 | `Step 2 - Reused OTP Rejected (401) [MANUAL]` | `POST` | `/api/auth/verify-otp` | Consumed OTP | `401` | Manual | Replay rejected; no token/cookie issued |
| AUTH-004 | `Step 1 - Request Replacement OTP (Invalidates Previous OTP)` | `POST` | `/api/auth/login` | Valid credentials | `200` | Automated-Safe | Issues replacement `challengeId`; no JWT or cookie |
| AUTH-005 | `Step 2 - Incorrect OTP Code (401)` | `POST` | `/api/auth/verify-otp` | `"000000"` | `401` | Automated-Safe | Increments `failedAttempts` (locked at 5); no token/cookie |
| AUTH-006 | `Step 2 - Malformed OTP Code (400)` | `POST` | `/api/auth/verify-otp` | `"12A"` | `400` | Automated-Safe | `@Pattern("[0-9]{6}")`; no token/cookie |
| AUTH-007 | `Step 2 - Expired OTP Code (401) [MANUAL EXPIRY TEST]` | `POST` | `/api/auth/verify-otp` | >5 min old OTP | `401` | Manual | 5-minute OTP window; no token/cookie |
| AUTH-008 | `Step 1 - Login Unverified Account (403) [MANUAL UNVERIFIED EMAIL]` | `POST` | `/api/auth/login` | `{{testEmail}}`, `{{testPassword}}` | `403` | Manual | `"Please verify your email address"`; no cookie |
| AUTH-009 | `Step 1 - Login Invalid Email (401)` | `POST` | `/api/auth/login` | Unknown email | `401` | Automated-Safe | `"Invalid email or password"`; no cookie |
| AUTH-010 | `Step 1 - Login Wrong Password (401)` | `POST` | `/api/auth/login` | Wrong password | `401` | Automated-Safe | `"Invalid email or password"`; no cookie |
| AUTH-011 | `Step 1 - Login Malformed Email (400)` | `POST` | `/api/auth/login` | `"not-an-email"` | `400` | Automated-Safe | Field validation error on `email`; no cookie |
| AUTH-012 | `Step 1 - Login Rate Limit Exceeded (429) [MANUAL BURST TEST]` | `POST` | `/api/auth/login` | Opt-in: `allowRateLimitTests=true` | `429` | Manual Opt-In | >5/15m per email or 30/15m per IP |

---

## 04. Forgot and Reset Password (9 Requests)

| ID | Request Name | Method | Endpoint | Opt-In Guard | Expected | Mode | Notes |
|---|---|---|---|---|---|---|---|
| PWD-001 | `Forgot Password - Registered Email (202 Accepted)` | `POST` | `/api/auth/forgot-password` | None | `202` | Automated-Safe | Queues email if verified |
| PWD-002 | `Forgot Password - Unknown Email (202 Enumeration-Safe)` | `POST` | `/api/auth/forgot-password` | None | `202` | Automated-Safe | Identical generic response |
| PWD-003 | `Forgot Password - Invalid Email Format (400)` | `POST` | `/api/auth/forgot-password` | None | `400` | Automated-Safe | Validation error on `email` |
| PWD-004 | `Reset Password - Valid Token [PASSWORD-CHANGING - MANUAL EMAIL TOKEN]` | `POST` | `/api/auth/reset-password` | `allowPasswordChangingTests=true` | `200` | Manual Opt-In | Backs up `{{oldAccessToken}}`, bumps `auth_version` |
| PWD-005 | `Reset Password - Reused Token Rejected (400) [MANUAL]` | `POST` | `/api/auth/reset-password` | None | `400` | Manual | Single-use challenge check |
| PWD-006 | `Reset Password - Invalid Token (400)` | `POST` | `/api/auth/reset-password` | None | `400` | Automated-Safe | Wrong 43-char reset token |
| PWD-007 | `Reset Password - Expired Token (400) [MANUAL EXPIRY TEST]` | `POST` | `/api/auth/reset-password` | None | `400` | Manual | 15-minute expiry |
| PWD-008 | `Login With Old Password After Reset (401) [PASSWORD-CHANGING]` | `POST` | `/api/auth/login` | `allowPasswordChangingTests=true` | `401` | Manual Opt-In | Confirms old password rejected |
| PWD-009 | `Login With New Password After Reset (200 OTP_REQUIRED) [PASSWORD-CHANGING]` | `POST` | `/api/auth/login` | `allowPasswordChangingTests=true` | `200` | Manual Opt-In | Saves new `{{challengeId}}` |

---

## 05. JWT and Session Security (13 Requests)

| ID | Request Name | Method | Endpoint | Auth / Guard | Expected | Mode | Notes |
|---|---|---|---|---|---|---|---|
| SEC-001 | `Valid JWT - Access Protected Profile (200)` | `GET` | `/api/cinema/profile` | `Bearer {{accessToken}}` | `200` | Automated-Safe | Valid OTP-verified access JWT |
| SEC-002 | `Missing JWT - Access Protected Endpoint (401)` | `GET` | `/api/cinema/profile` | None | `401` | Automated-Safe | `"Authentication required"` |
| SEC-003 | `Invalid JWT - Signature/Format Rejected (401)` | `GET` | `/api/cinema/profile` | `Bearer invalid.jwt.token` | `401` | Automated-Safe | `"Invalid or expired JWT"` |
| SEC-004 | `Expired JWT - Rejected (401) [MANUAL EXPIRED TOKEN]` | `GET` | `/api/cinema/profile` | `Bearer {{expiredJwt}}` | `401` | Manual | Rejected by `JwtAuthenticationFilter` |
| SEC-005 | `Legacy JWT Without otp_verified Claim - Rejected (401) [MANUAL LEGACY TOKEN]` | `GET` | `/api/cinema/profile` | `Bearer {{legacyJwt}}` | `401` | Manual | Missing `otp_verified=true` |
| SEC-006 | `Revoked JWT After Password Reset - Rejected (401) [MANUAL]` | `GET` | `/api/cinema/profile` | `Bearer {{oldAccessToken}}` | `401` | Manual | `ver` mismatch |
| SEC-007 | `Logout - Revoke All Active Sessions (200) [SESSION-REVOKING - MANUAL]` | `POST` | `/api/auth/logout` | `Bearer {{accessToken}}` / `allowSessionRevocationTests=true` | `200` | Manual Opt-In | Increments `auth_version`, verifies `Set-Cookie: cine_refresh_token=; Max-Age=0` |
| SEC-008 | `Verify Old JWT Rejected After Logout (401) [MANUAL]` | `GET` | `/api/cinema/profile` | `Bearer {{oldAccessToken}}` | `401` | Manual | Confirms server-side revocation |
| SEC-009..013 | Negative JSON/Method/Route/FK suite | Mixed | Mixed | `Bearer {{accessToken}}` | `400/404/405/409` | Automated-Safe | Preserved negative security checks |

---

## 06 – 15. Core Workspace, Automation & Webhook Suites (178 Requests)

| Folder | Count | Endpoints Covered | Key Synchronization Notes |
|---|---:|---|---|
| **06 - Cinema Profile** | 10 | `GET / PUT /api/cinema/profile` | Fixed `Update Profile - Invalid Token` to send `Bearer invalid_token_here_12345` instead of `{{accessToken}}` |
| **07 - Movies** | 29 | `GET/POST/PUT/DELETE /api/movies*`, `PATCH /archive`, `POST /purge` | `[DESTRUCTIVE]` purge/delete items now require `allowDestructiveTests=true` |
| **08 - Movie Posters** | 16 | `POST/PUT/DELETE/GET /api/movies/{id}/poster` | Binary JPEG/PNG/WebP + public `GET` |
| **09 - Showtimes** | 37 | `GET/POST/PUT/DELETE /api/showtimes*`, `PATCH /status`, `PATCH /price` | `Delete Eligible Completed Showtime` guarded by `allowDestructiveTests=true` |
| **10 - Seat Availability** | 3 | `GET /api/showtimes/{id}/seats` | Live seat map & `reservedSeats` |
| **11 - Reservations** | 56 | `/api/reservations*` + `DEV ONLY` `/api/dev/reservations*` & `/api/dev/catalog*` | Preserved manager & dev test suite |
| **12 - Archived Records and History** | 3 | `GET /api/reservations/archive`, `GET /api/movies?archived=true` | Historical archive snapshots |
| **13 - AI Chatbot** | 20 | `POST /api/chatbot/message` | Fixed `19. Chatbot - Invalid JWT (401)` header; `20. Rate Limit (429)` guarded by `allowRateLimitTests=true` |
| **14 - Daily Report Automation** | 3 | `GET /api/automation/daily-report` | `X-Cine-Report-Key` |
| **15 - n8n Authentication Webhook Testing** | 3 | `POST {{n8nBaseUrl}}/webhook/cine-auth-email` | Manual webhook checks (`X-Cine-Auth-Key`) |

---

## 16. Refresh JWT and Session Lifecycle (47 New Requests Across Subfolders A–G)

### Subfolder A — Successful Refresh and Rotation (5 Requests)

| ID | Request Name | Method & Path | Required Headers | Cookie Mode | Preconditions | Expected Status & Response | Session / DB Side Effects | Mode |
|---|---|---|---|---|---|---|---|---|
| RFR-A01 | `RFR-A01: Refresh Session - Valid Cookie Without Authorization Header (200)` | `POST /api/auth/refresh` | `X-Cine-Refresh: {{refreshHeaderValue}}` (`No Auth`, no `Authorization`) | Cookie Jar (`cine_refresh_token`) | Completed `AUTH-002` OTP login | `200`, `{accessToken, tokenType:"Bearer"}`, NO `refreshToken` in JSON, `Cache-Control: no-store`, valid HS256 claims, `Set-Cookie` attributes | Rotates `token_hash` in `refresh_token_session`; keeps same `id` (`sid`) & `expires_at`; updates `accessToken`, `accessTokenExpiresAt`, `refreshSessionId`, `refreshJwtId`, `refreshExpiresAt` | Automated-Safe |
| RFR-A02 | `RFR-A02: Access Protected Cinema Profile With Refreshed Access JWT (200)` | `GET /api/cinema/profile` | `Authorization: Bearer {{accessToken}}` | Default | Ran `RFR-A01` | `200`, `{id, name, address, email}` | Read-only; saves `{{profileEmail}}` | Automated-Safe |
| RFR-A03 | `RFR-A03: Access Protected Movies Endpoint With Refreshed Access JWT (200)` | `GET /api/movies` | `Authorization: Bearer {{accessToken}}` | Default | Ran `RFR-A01` | `200`, JSON array of movies | Read-only | Automated-Safe |
| RFR-A04 | `RFR-A04: Perform Second Refresh Using Rotated Cookie (200)` | `POST /api/auth/refresh` | `X-Cine-Refresh: {{refreshHeaderValue}}` (`No Auth`, no `Authorization`) | Cookie Jar (rotated cookie from `RFR-A01`) | Ran `RFR-A01` | `200`, `{accessToken, tokenType:"Bearer"}`, NO `refreshToken` in JSON, new refresh JWT & new `jti`, SAME `sid`, SAME fixed `exp`, SAME `sub` & `ver` | Rotates `token_hash` again in DB without extending `expires_at`; updates `accessToken`, `refreshJwtId` | Automated-Safe |
| RFR-A05 | `RFR-A05: Access Protected Profile After Second Refresh Rotation (200)` | `GET /api/cinema/profile` | `Authorization: Bearer {{accessToken}}` | Default | Ran `RFR-A04` | `200`, `{id, name, address, email}` | Read-only | Automated-Safe |

### Subfolder B — Missing and Invalid Credentials (9 Requests)

| ID | Request Name | Method & Path | Required Headers | Cookie Mode | Preconditions | Expected Status & Response | Session / DB Side Effects | Mode |
|---|---|---|---|---|---|---|---|---|
| RFR-B01 | `RFR-B01: Refresh - Missing Refresh Cookie (401)` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1` | `disableCookies=true` (none sent) | Backend running | `401`, `"Invalid or expired refresh session"`, no JWT/cookie | None | Automated-Safe |
| RFR-B02 | `RFR-B02: Refresh - Empty Refresh Cookie (401)` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token=` | `disableCookies=true` | Backend running | `401`, `"Invalid or expired refresh session"`, no JWT/cookie | None | Automated-Safe |
| RFR-B03 | `RFR-B03: Refresh - Malformed Refresh JWT (401)` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token=not.a.valid.jwt.token` | `disableCookies=true` | Backend running | `401`, `"Invalid or expired refresh session"`, no JWT/cookie | None | Automated-Safe |
| RFR-B04 | `RFR-B04: Refresh - Tampered Signature Refresh JWT (401)` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{_tamperedCookieVal}}` | `disableCookies=true` | None (prerequest builds tampered JWT or uses `{{tamperedRefreshToken}}`) | `401`, `"Invalid or expired refresh session"`, no JWT/cookie | None | Automated-Safe |
| RFR-B05 | `RFR-B05: Refresh - Access JWT Submitted as Refresh Cookie (401)` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{accessToken}}` | `disableCookies=true` | `{{accessToken}}` populated (if empty, also 401) | `401`, `"Invalid or expired refresh session"`, no JWT/cookie | None (rejected by signing key & `token_type`) | Automated-Safe |
| RFR-B06 | `RFR-B06: Protected Endpoint - Refresh JWT Submitted as Bearer Token (401)` | `GET /api/cinema/profile` | `Authorization: Bearer {{_refreshBearerVal}}` | `disableCookies=true` | Uses `{{refreshToken}}` or synthetic refresh JWT | `401`, `"Invalid or expired JWT"` | None (rejected in `JwtAuthenticationFilter`) | Automated-Safe |
| RFR-B07 | `RFR-B07: Refresh - Missing X-Cine-Refresh Header (400)` | `POST /api/auth/refresh` | `Accept: application/json` (NO `X-Cine-Refresh`) | `disableCookies=true` | Backend running | `400 Bad Request` (`MissingRequestHeaderException` default Spring MVC handling) | None | Automated-Safe |
| RFR-B08 | `RFR-B08: Refresh - Incorrect X-Cine-Refresh Header Value (403)` | `POST /api/auth/refresh` | `X-Cine-Refresh: 0` | `disableCookies=true` | Backend running | `403`, `"Invalid refresh request"`, no JWT/cookie | None | Automated-Safe |
| RFR-B09 | `RFR-B09: Refresh - Valid Cookie With Expired Bearer Header Rejected by Filter (401)` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Authorization: Bearer {{_expiredBearerVal}}` | Cookie Jar (valid cookie present!) | Valid session in Cookie Jar; uses `{{expiredJwt}}` or expired placeholder | `401`, `"Invalid or expired JWT"` (`JwtAuthenticationFilter` runs before controller!) | None (valid refresh cookie untouched/unrotated) | Automated-Safe |

### Subfolder C — Expiration Testing (6 Manual Requests)

> **Temporary Local Dev Overrides (Restore Defaults Afterward: `900000` / `604800000`):**
> - Access expiry: `./gradlew bootRun --args='--app.jwt.expiration-ms=30000'`
> - Refresh expiry: `./gradlew bootRun --args='--app.jwt.refresh-expiration-ms=30000'`

| ID | Request Name | Method & Path | Headers | Cookie Mode | Preconditions | Expected Status & Response | Session / DB Side Effects | Mode |
|---|---|---|---|---|---|---|---|---|
| RFR-C01 | `RFR-C01: Expired Access JWT Rejected by Protected Endpoint (401) [MANUAL EXPIRY TEST]` | `GET /api/cinema/profile` | `Authorization: Bearer {{_accessExpCandidate}}` | Default | Temporary short access TTL elapsed (>30s) or real `{{expiredJwt}}` set | `401`, `"Invalid or expired JWT"` | None | Manual |
| RFR-C02 | `RFR-C02: Refresh Succeeds After Access JWT Expiration (200) [MANUAL EXPIRY TEST]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1` (`No Auth`) | Cookie Jar | Ran `RFR-C01`; valid unexpired refresh cookie in jar | `200`, new `accessToken` + rotated cookie | Rotates `token_hash` in DB; updates `{{accessToken}}` | Manual |
| RFR-C03 | `RFR-C03: Refreshed Access JWT Accesses Protected Profile (200) [MANUAL EXPIRY TEST]` | `GET /api/cinema/profile` | `Authorization: Bearer {{accessToken}}` | Default | Ran `RFR-C02` | `200`, cinema profile returned | Read-only | Manual |
| RFR-C04 | `RFR-C04: Expired Refresh JWT Rejected (401) [MANUAL EXPIRY TEST]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{expiredRefreshToken}}` | `disableCookies=true` | Real expired refresh JWT from short dev session in `{{expiredRefreshToken}}` | `401`, `"Invalid or expired refresh session"` | None | Manual |
| RFR-C05 | `RFR-C05: Expired Refresh JWT Issues No Access Token or Replacement Cookie (401) [MANUAL EXPIRY TEST]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{expiredRefreshToken}}` | `disableCookies=true` | Same as `RFR-C04` | `401`, asserts NO `accessToken`/`tokenType`/replacement cookie emitted | None | Manual |
| RFR-C06 | `RFR-C06: Database-Expired Refresh Session Rejected (401) [MANUAL EXPIRY TEST]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{expiredRefreshToken}}` | `disableCookies=true` | DB `refresh_token_session.expires_at <= NOW()` (verified via read-only `SELECT`) | `401`, `"Invalid or expired refresh session"` | None | Manual |

### Subfolder D — Refresh Token Replay Detection (9 Manual Opt-In Requests)

> **Opt-In Required:** `allowSessionRevocationTests = true` (`pm.execution.skipRequest()` skips automatically when `false`).

| ID | Request Name | Method & Path | Headers / Cookie Mode | Preconditions | Expected Status & Response | Session / DB Side Effects | Mode |
|---|---|---|---|---|---|---|---|
| RFR-D01 | `RFR-D01: Replay Step 01 - Login Correct Credentials [SESSION-REVOKING - MANUAL]` | `POST /api/auth/login` | JSON `{email, password}` | `allowSessionRevocationTests=true` | `200`, `OTP_REQUIRED` + `challengeId` | Issues `LOGIN_OTP` challenge; no cookie | Manual Opt-In |
| RFR-D02 | `RFR-D02: Replay Step 02 - Verify OTP & Capture Token A Privately [SESSION-REVOKING - MANUAL]` | `POST /api/auth/verify-otp` | `disableCookies=true`, JSON `{challengeId, otp}` | Manual `{{otp}}` copied from Gmail | `200`, captures Token A -> `{{previousRefreshToken}}`, access -> `{{oldAccessToken}}`/`{{accessToken}}` | Inserts DB `refresh_token_session` row (hash A) | Manual Opt-In |
| RFR-D03 | `RFR-D03: Replay Step 03-04 - Refresh With Token A & Receive Replacement Token B [SESSION-REVOKING - MANUAL]` | `POST /api/auth/refresh` | `disableCookies=true`, `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{previousRefreshToken}}` | Ran `RFR-D02` | `200`, captures Token B -> `{{rotatedRefreshToken}}` & pre-replay access JWT -> `{{oldAccessToken}}` | DB row updates `token_hash` to `SHA256(B)` | Manual Opt-In |
| RFR-D04 | `RFR-D04: Replay Step 05-06 - Replay Original Token A & Expect 401 Reuse Detected [SESSION-REVOKING - MANUAL]` | `POST /api/auth/refresh` | `disableCookies=true`, `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{previousRefreshToken}}` | Ran `RFR-D03` (Token A retained) | `401`, `"Refresh token reuse detected"` | **Increments `cinema.auth_version` & `DELETE`s all `refresh_token_session` rows for `cinema_id`!** | Manual Opt-In |
| RFR-D05 | `RFR-D05: Replay Step 07 - Verify Access JWT Issued Before Replay Rejected (401) [SESSION-REVOKING - MANUAL]` | `GET /api/cinema/profile` | `disableCookies=true`, `Authorization: Bearer {{oldAccessToken}}` | Ran `RFR-D04` | `401`, `"Invalid or expired JWT"` | None (`ver` mismatch) | Manual Opt-In |
| RFR-D06 | `RFR-D06: Replay Step 08 - Verify Replacement Token B Rejected After Replay (401) [SESSION-REVOKING - MANUAL]` | `POST /api/auth/refresh` | `disableCookies=true`, `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{rotatedRefreshToken}}` | Ran `RFR-D04` | `401`, `"Invalid or expired refresh session"` | None (session deleted & `auth_version` bumped) | Manual Opt-In |
| RFR-D07 | `RFR-D07: Replay Step 09 - Verify All Account Sessions Invalidated (401) [SESSION-REVOKING - MANUAL]` | `POST /api/auth/refresh` | `disableCookies=true`, `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{_otherSessionTok}}` | Optional second session in `{{refreshToken}}` (falls back to Token B) | `401`, `"Invalid or expired refresh session"`; clears temporary replay tokens | Confirms zero surviving sessions across manager account | Manual Opt-In |
| RFR-D08 | `RFR-D08: Replay Step 10a - Re-Login to Restore Access [SESSION-REVOKING - MANUAL]` | `POST /api/auth/login` | JSON `{email, password}` | Copy new Gmail OTP into `{{otp}}` | `200`, `OTP_REQUIRED` + `challengeId` | Issues recovery OTP challenge | Manual Opt-In |
| RFR-D09 | `RFR-D09: Replay Step 10b - Verify New OTP & Restore Session [SESSION-REVOKING - MANUAL]` | `POST /api/auth/verify-otp` | Cookie Jar enabled | Manual `{{otp}}` set | `200`, restores `{{accessToken}}` & fresh Cookie Jar session | Creates new session with incremented `auth_version` | Manual Opt-In |

### Subfolder E — Logout and Revocation (8 Requests)

| ID | Request Name | Method & Path | Headers / Cookie Mode | Guard | Expected Status & Response | Session / DB Side Effects | Mode |
|---|---|---|---|---|---|---|---|
| RFR-E01 | `RFR-E01: Logout - Missing Access JWT Rejected (401)` | `POST /api/auth/logout` | No `Authorization`, `disableCookies=true` | None | `401`, `"Authentication required"` | None | Automated-Safe |
| RFR-E02 | `RFR-E02: Logout - Expired Access JWT Rejected (401)` | `POST /api/auth/logout` | `Bearer {{expiredJwt}}` (or fallback), `disableCookies=true` | None | `401`, `"Invalid or expired JWT"` | None | Automated-Safe |
| RFR-E03 | `RFR-E03: Logout - Valid Access JWT & Verify Cookie Deletion (200) [SESSION-REVOKING - MANUAL]` | `POST /api/auth/logout` | `Bearer {{accessToken}}`, Cookie Jar | `allowSessionRevocationTests=true` | `200`, `"Signed out successfully..."`, `Set-Cookie: cine_refresh_token=; Max-Age=0; HttpOnly; SameSite=Strict; Path=/api/auth` | Increments `cinema.auth_version`, clears `{{accessToken}}` & jar cookie (DB `refresh_token_session` rows remain until overwritten/cleaned, rejected via `auth_version`) | Manual Opt-In |
| RFR-E04 | `RFR-E04: Verify Previously Issued Access JWT Rejected After Logout (401) [SESSION-REVOKING - MANUAL]` | `GET /api/cinema/profile` | `Bearer {{oldAccessToken}}`, `disableCookies=true` | `allowSessionRevocationTests=true` | `401`, `"Invalid or expired JWT"` | None | Manual Opt-In |
| RFR-E05 | `RFR-E05: Verify Previously Issued Refresh JWT Rejected After Logout (401) [SESSION-REVOKING - MANUAL]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{previousRefreshToken}}`, `disableCookies=true` | `allowSessionRevocationTests=true` | `401`, `"Invalid or expired refresh session"` | Clears `{{previousRefreshToken}}` | Manual Opt-In |
| RFR-E06 | `RFR-E06: Verify Refresh Rejected After Logout Cookie Deletion (401) [SESSION-REVOKING - MANUAL]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, Cookie Jar (cleared by `RFR-E03`) | `allowSessionRevocationTests=true` | `401`, `"Invalid or expired refresh session"` | None | Manual Opt-In |
| RFR-E07 | `RFR-E07: Refresh Followed by Logout - Step 1 Refresh (200) [SESSION-REVOKING - MANUAL]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, Cookie Jar (fresh login first) | `allowSessionRevocationTests=true` | `200`, new `{{accessToken}}` + rotated cookie | Rotates session token prior to logout | Manual Opt-In |
| RFR-E08 | `RFR-E08: Refresh Followed by Logout - Step 2 Logout (200) [SESSION-REVOKING - MANUAL]` | `POST /api/auth/logout` | `Bearer {{accessToken}}`, Cookie Jar | `allowSessionRevocationTests=true` | `200`, deletes `cine_refresh_token` (`Max-Age=0`), clears `{{accessToken}}` | Increments `auth_version`, revokes rotated refresh session | Manual Opt-In |

### Subfolder F — Password Reset Revocation (9 Manual Opt-In Requests)

> **Opt-In Required:** `allowPasswordChangingTests = true` (`pm.execution.skipRequest()` skips automatically when `false`).

| ID | Request Name | Method & Path | Headers / Cookie Mode | Preconditions | Expected Status & Response | Session / DB Side Effects | Mode |
|---|---|---|---|---|---|---|---|
| RFR-F01 | `RFR-F01: Password Reset Flow 01 - Step 1 Login [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/login` | JSON `{email, password}` | `allowPasswordChangingTests=true` | `200`, `OTP_REQUIRED` | Issues `LOGIN_OTP` challenge | Manual Opt-In |
| RFR-F02 | `RFR-F02: Password Reset Flow 02 - Verify OTP & Capture Tokens [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/verify-otp` | `disableCookies=true`, JSON `{challengeId, otp}` | Manual `{{otp}}` copied | `200`, saves `{{oldAccessToken}}` & `{{previousRefreshToken}}` | Creates DB refresh session | Manual Opt-In |
| RFR-F03 | `RFR-F03: Password Reset Flow 03 - Request Password Recovery (202) [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/forgot-password` | JSON `{email}` | Copy link `#challengeId` & `token` into `{{challengeId}}`, `{{resetToken}}`; set `{{newPassword}}` | `202 Accepted` | Queues reset email | Manual Opt-In |
| RFR-F04 | `RFR-F04: Password Reset Flow 04 - Reset Password (200) [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/reset-password` | JSON `{challengeId, token, newPassword}` | Reset values from Gmail set | `200`, NO JWT/cookie | Updates BCrypt password hash, increments `cinema.auth_version`, invalidates challenges | Manual Opt-In |
| RFR-F05 | `RFR-F05: Password Reset Flow 05 - Verify Old Access JWT Rejected (401) [PASSWORD-CHANGING - MANUAL]` | `GET /api/cinema/profile` | `Bearer {{oldAccessToken}}`, `disableCookies=true` | Ran `RFR-F04` | `401`, `"Invalid or expired JWT"` | None (`ver` mismatch) | Manual Opt-In |
| RFR-F06 | `RFR-F06: Password Reset Flow 06 - Verify Old Refresh JWT Rejected (401) [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token={{previousRefreshToken}}`, `disableCookies=true` | Ran `RFR-F04` | `401`, `"Invalid or expired refresh session"` | Clears pre-reset secrets | Manual Opt-In |
| RFR-F07 | `RFR-F07: Password Reset Flow 07 - Login With Old Password Fails (401) [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/login` | JSON `{email, password: managerPassword}` | Ran `RFR-F04` | `401`, `"Invalid email or password"` | None | Manual Opt-In |
| RFR-F08 | `RFR-F08: Password Reset Flow 08 - Login With New Password Succeeds (200 OTP_REQUIRED) [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/login` | JSON `{email, password: newPassword}` | Copy new Gmail `{{otp}}` | `200`, `OTP_REQUIRED` | Issues OTP challenge | Manual Opt-In |
| RFR-F09 | `RFR-F09: Password Reset Flow 09 - Complete Fresh OTP Login After Reset (200) [PASSWORD-CHANGING - MANUAL]` | `POST /api/auth/verify-otp` | Cookie Jar enabled, JSON `{challengeId, otp}` | Manual `{{otp}}` set | `200`, restores new `{{accessToken}}` & fresh cookie | New session bound to updated `auth_version` | Manual Opt-In |

### Subfolder G — Rate Limiting and Concurrency (1 Manual Burst Request + Concurrency Analysis)

| ID | Request Name | Method & Path | Headers / Cookie Mode | Guard | Expected Status & Response | Session / DB Side Effects | Mode |
|---|---|---|---|---|---|---|---|
| RFR-G01 | `RFR-G01: Refresh Rate Limit Exceeded (429 After 60/15m) [MANUAL BURST TEST]` | `POST /api/auth/refresh` | `X-Cine-Refresh: 1`, `Cookie: cine_refresh_token=rate-limit-probe` | `disableCookies=true` + `allowRateLimitTests=true` | Iterations `1..60`: `401`; iteration `61+`: `429`, `"Too many refresh requests. Please try again later."` | Safely increments IP fixed window WITHOUT touching or revoking real refresh sessions | Manual Opt-In Burst |

**Frontend Concurrency & Single-Flight Notes (Not Validated by Sequential Postman):**
- [`frontend/src/lib/api.js`](../frontend/src/lib/api.js) deduplicates concurrent 401 refreshes via module-level `refreshPromise` (in-tab) and `navigator.locks.request('cine-refresh-token', ...)` (cross-tab), plus `sessionGeneration` against logout races.
- [`RefreshTokenService.java`](../backend/src/main/java/com/cinemaapp/cinema/auth/RefreshTokenService.java) locks the `Cinema` row (`PESSIMISTIC_WRITE`) during `refresh()`. If uncoordinated parallel requests ever submit the **same** refresh token A simultaneously, Request 1 rotates `H(A) -> H(B)` and commits, causing Request 2 to trip **replay detection** (`token_hash != H(A)`) and revoke every session for that manager account. Sequential Postman runs cannot validate browser multi-tab `navigator.locks` timing.

---

## ℹ️ Non-REST Protocols (Unchanged)

- **Apache Kafka (`9092`):** [`Cine_Cinema_Kafka.asyncapi.yaml`](./Cine_Cinema_Kafka.asyncapi.yaml)
- **gRPC (`9090`):** [`catalog.proto`](./catalog.proto) — see [`KAFKA_AND_GRPC_TESTING.md`](./KAFKA_AND_GRPC_TESTING.md)
