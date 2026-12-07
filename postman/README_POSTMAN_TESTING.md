# 🎬 Cine Cinema — Postman API Testing Guide

> **Beginner-friendly, security-focused guide for importing, configuring, migrating, and testing the Cine Cinema (Cinema-Side) backend in Postman.**
>
> **Stack:** Java 21 · Spring Boot 4.1.2 · Spring Security + JJWT · PostgreSQL 18 (Docker) · Apache Kafka (`9092`) · gRPC (`9090`) · n8n (`5678`) · React/Vite (`5173`)
> **Backend URL:** `http://localhost:8082` · **Collection Requests:** **279** across **17 folders** (`00` – `16`) · **Environment Variables:** **84**
> **Verification Status:** Collection & environment validated statically offline against local source code (`NOT LIVE VERIFIED` inside Postman Runner).

---

## Table of Contents

1. [1. Importing Collection & Environment Without Duplicates](#1-importing-collection--environment-without-duplicates)
2. [2. Configuring Environment Variables Safely](#2-configuring-environment-variables-safely)
3. [3. Starting PostgreSQL, Kafka, n8n, and Spring Boot](#3-starting-postgresql-kafka-n8n-and-spring-boot)
4. [4. Executing the V4 Refresh Session Database Migration](#4-executing-the-v4-refresh-session-database-migration)
5. [5. Completing Two-Step Password + OTP Login](#5-completing-two-step-password--otp-login)
6. [6. Viewing & Understanding Postman's Cookie Jar](#6-viewing--understanding-postmans-cookie-jar)
7. [7. Sending Refresh Requests & Verifying Claims](#7-sending-refresh-requests--verifying-claims)
8. [8. Testing Access Token & Refresh Token Expiration](#8-testing-access-token--refresh-token-expiration)
9. [9. Testing Refresh Token Rotation](#9-testing-refresh-token-rotation)
10. [10. Testing Replay Detection (Account-Wide Revocation)](#10-testing-replay-detection-account-wide-revocation)
11. [11. Testing Logout & Revocation](#11-testing-logout--revocation)
12. [12. Testing Password Reset Revocation](#12-testing-password-reset-revocation)
13. [13. Clearing Cookies, Opt-In Flags & Secrets Safely](#13-clearing-cookies-opt-in-flags--secrets-safely)
14. [14. Safe Execution Matrix & Opt-In Guards](#14-safe-execution-matrix--opt-in-guards)
15. [15. Troubleshooting Refresh JWT & Auth Issues](#15-troubleshooting-refresh-jwt--auth-issues)
16. [16. Test Image Setup for Poster Testing](#16-test-image-setup-for-poster-testing)

---

## 1. Importing Collection & Environment Without Duplicates

### Recommended Postman Version
- **Postman Desktop v11+** (or v10.22+ minimum for `pm.execution.skipRequest()` opt-in skipping in Collection Runner; older Postman versions require manually unchecking `[SESSION-REVOKING - MANUAL]`, `[PASSWORD-CHANGING - MANUAL]`, `[MANUAL BURST TEST]`, and `[DESTRUCTIVE]` items before clicking **Run**).

### Files to Import
- [`postman/Cine_Cinema_Complete_API_Tests.postman_collection.json`](./Cine_Cinema_Complete_API_Tests.postman_collection.json) *(279 requests / 17 top-level folders)*
- [`postman/Cine_Cinema_Local.postman_environment.json`](./Cine_Cinema_Local.postman_environment.json) *(84 environment variables, zero exported secrets)*
- Optional non-REST specs (unchanged): [`Cine_Cinema_Kafka.asyncapi.yaml`](./Cine_Cinema_Kafka.asyncapi.yaml) & [`catalog.proto`](./catalog.proto)

### Replace In Place (Never Duplicate)
1. Open Postman Desktop -> **Import** (`Ctrl+O`).
2. Select both `Cine_Cinema_Complete_API_Tests.postman_collection.json` and `Cine_Cinema_Local.postman_environment.json`.
3. When Postman detects matching IDs (`cine-cinema-api-tests-collection` / `a1b2c3d4-e5f6-7890-abcd-ef1234567890`), click **Replace** (NEVER **Import as Copy**).
4. In the top-right environment selector, choose **Cine Cinema - Local Development**.

---

## 2. Configuring Environment Variables Safely

> **Golden Security Rule:** Populate secrets in Postman's **Current Value** column ONLY — leave **Initial Value** empty so exporting or syncing never leaks credentials.

Configure before testing:

| Variable | Type | Purpose / Source |
|---|---|---|
| `baseUrl` | `default` | `http://localhost:8082` (keep `localhost` consistent; see Section 6) |
| `managerEmail` / `managerPassword` | `default` / `secret` | Verified manager account credentials (**Current Value only**) |
| `enrollmentKey` | `secret` | Matches `AUTH_MANAGER_ENROLLMENT_KEY` in `.env` (for Folder `01` registration) |
| `dailyReportApiKey` | `secret` | Matches `CINE_REPORT_API_KEY` in `.env` (for Folder `14`) |
| `authEmailWebhookSecret` | `secret` | Matches `N8N_AUTH_EMAIL_WEBHOOK_SECRET` in `.env` (for Folder `15`) |
| `expectedAccessTokenLifetimeMs` | `default` | Default `"900000"` (`app.jwt.expiration-ms`) |
| `expectedRefreshTokenLifetimeMs` | `default` | Default `"604800000"` (`app.jwt.refresh-expiration-ms`) |
| `refreshHeaderValue` | `default` | Default `"1"` (`X-Cine-Refresh: 1`) |
| `expectedSecureCookie` | `default` | Default `"false"`. **Must match backend `.env`!** See warning below. |
| `allowSessionRevocationTests` | `default` | `"false"` (set `"true"` only when running Folder `16 -> D`, `16 -> E03..E08`, or `05 -> Logout`) |
| `allowPasswordChangingTests` | `default` | `"false"` (set `"true"` only when running Folder `04` or `16 -> F` password resets) |
| `allowRateLimitTests` | `default` | `"false"` (set `"true"` only when running `429` burst tests) |
| `allowDestructiveTests` | `default` | `"false"` (set `"true"` only when purging/deleting test movies/showtimes) |

> **Important Note About `expectedSecureCookie` (`AUTH_REFRESH_COOKIE_SECURE`):**
> [`application.properties`](../backend/src/main/resources/application.properties) defaults to `app.auth.refresh-cookie-secure=${AUTH_REFRESH_COOKIE_SECURE:true}`. For local plain HTTP (`http://localhost:8082`) Postman testing, ensure your `.env` sets `AUTH_REFRESH_COOKIE_SECURE=false` (matching `expectedSecureCookie = false`), OR set `expectedSecureCookie = true` if intentionally testing HTTPS/`Secure` cookie emission.

---

## 3. Starting PostgreSQL, Kafka, n8n, and Spring Boot

Run services from the project root (`~/Desktop/Cine Cinema/cinema-app-cinema-side`):

1. **PostgreSQL 18 (Docker container `cine-cinema-postgres`, port `5432`):**
   ```bash
   docker compose up -d
   ```
2. **Apache Kafka (Docker container `cine-kafka`, port `9092`):**
   ```bash
   docker compose -f compose.kafka.yml up -d
   ```
3. **n8n (port `5678`):** Ensure your local n8n instance and Gmail OAuth credentials are active for OTP/verification/reset emails and Chatbot tests.
4. **Spring Boot Backend (from `backend/`, port `8082`):**
   - Standard mode:
     ```bash
     ./gradlew bootRun
     ```
   - Dev mode (required only for `/api/dev/*` items inside Folder `11`):
     ```bash
     ./gradlew bootRun --args='--spring.profiles.active=dev'
     ```

---

## 4. Executing the V4 Refresh Session Database Migration

> **Why this is mandatory:** [`application.properties`](../backend/src/main/resources/application.properties) sets `spring.jpa.hibernate.ddl-auto=none` and `spring.sql.init.mode=never`. Adding [`V4__refresh_token_sessions.sql`](../backend/src/main/resources/db/migration/V4__refresh_token_sessions.sql) to the codebase does **not** automatically apply it to PostgreSQL (`cine-cinema-postgres`), and [`schema.sql`](../backend/src/main/resources/schema.sql) does not yet include `refresh_token_session`.

Run the migration once before testing OTP login or refresh endpoints (adjust `-U` / `-d` only if your `.env` overrides `POSTGRES_USER=cinema_user` / `POSTGRES_DB=cinema_db`):

```bash
docker exec -i cine-cinema-postgres \
psql -v ON_ERROR_STOP=1 -U cinema_user -d cinema_db \
< backend/src/main/resources/db/migration/V4__refresh_token_sessions.sql
```

### Safe Read-Only Database Verification Queries

Verify the table exists and inspect active session metadata **without ever printing secrets or modifying rows**:

```sql
SELECT
    id,
    cinema_id,
    auth_version,
    created_at,
    expires_at
FROM refresh_token_session;
```

Also inspect account `auth_version` (incremented on logout, password reset, and replay detection):

```sql
SELECT
    id,
    email,
    email_verified,
    auth_version
FROM cinema;
```

*(Never `INSERT`, `UPDATE`, or `DELETE` PostgreSQL rows directly during normal testing.)*

---

## 5. Completing Two-Step Password + OTP Login

1. Open **Folder `03 - Login and OTP Authentication`**.
2. Run **`Step 1 - Login Correct Credentials (Returns OTP Challenge, No JWT)`**:
   - Sends `POST /api/auth/login` with `{{managerEmail}}` and `{{managerPassword}}`.
   - Saves `{{challengeId}}`, verifies `status === "OTP_REQUIRED"`, and confirms **no** `accessToken`, `refreshToken`, or `cine_refresh_token` cookie was issued.
3. Open Gmail, find the 6-digit OTP email (preserve any leading zero like `048291`), and paste it into `{{otp}}` (**Current Value only**).
4. Run **`Step 2 - Verify OTP (Issues JWT) [MANUAL OTP FROM GMAIL]`**:
   - Sends `POST /api/auth/verify-otp`.
   - Verifies HTTP `200`, `Cache-Control: no-store`, Bearer `accessToken` structure & claims (`sub`, `ver`, `otp_verified=true`, `iat`, `exp`), **no** refresh token in JSON, and `Set-Cookie: cine_refresh_token` (`HttpOnly`, `SameSite=Strict`, `Path=/api/auth`, positive `Max-Age`, `Secure` flag per `expectedSecureCookie`).
   - Saves `{{accessToken}}` and non-secret metadata (`{{refreshSessionId}}`, `{{refreshJwtId}}`, `{{refreshExpiresAt}}`), while letting **Postman's Cookie Jar** hold the `cine_refresh_token` cookie automatically.
   - *(Note: Client-side Base64URL decoding in test scripts inspects claims only; it does not cryptographically verify HMAC signatures.)*

---

## 6. Viewing & Understanding Postman's Cookie Jar

1. In Postman Desktop, click **Cookies** (top-right below **Send**).
2. Inspect domain **`localhost`**:
   - You will see `cine_refresh_token` stored with `Path=/api/auth`, `HttpOnly`, and expiry matching `Max-Age`.
3. **Important Cookie Rules:**
   - **Postman's Cookie Jar and your browser (Chrome/Firefox) cookie store are completely separate.** Logging in on `http://localhost:5173` in Chrome does NOT populate Postman's Cookie Jar, and logging out in Postman does not automatically delete Chrome's cookie file (though incrementing `auth_version` on the server invalidates Chrome's tokens on next API/refresh call!).
   - **`localhost` and `127.0.0.1` or `10.20.11.179` are distinct cookie hosts.** Keep `{{baseUrl}}` consistently set to `http://localhost:8082`.
   - Requests inside Folder `16 -> B`, `D02..D07`, `F02`/`F06`, and `G01` set `protocolProfileBehavior.disableCookies = true` so your valid Cookie Jar session never leaks into negative tests and never triggers duplicate `Cookie` headers.

---

## 7. Sending Refresh Requests & Verifying Claims

1. Open **`16 - Refresh JWT and Session Lifecycle -> A. Successful Refresh and Rotation`**.
2. Run **`RFR-A01: Refresh Session - Valid Cookie Without Authorization Header (200)`**:
   - Uses **No Auth** (NO `Authorization: Bearer` header!) + `X-Cine-Refresh: {{refreshHeaderValue}}` (`1`) + automatic Cookie Jar `cine_refresh_token`.
   - Verifies `200 OK`, new `accessToken`, `Cache-Control: no-store`, and updated `Set-Cookie: cine_refresh_token`.
3. Run **`RFR-A02`** (`GET /api/cinema/profile`) and **`RFR-A03`** (`GET /api/movies`) to verify the refreshed access JWT accesses protected endpoints immediately.

---

## 8. Testing Access Token & Refresh Token Expiration

> Do **NOT** permanently edit backend configuration and do **NOT** generate fabricated expired signatures.

### Access Token Expiration (`RFR-C01` .. `RFR-C03`)
1. Temporarily run backend with a 30-second access token TTL:
   ```bash
   ./gradlew bootRun --args='--app.jwt.expiration-ms=30000'
   ```
2. Complete Step 1 + Step 2 OTP login (`03`).
3. Wait **> 30 seconds**.
4. Run **`RFR-C01`** -> expects `401 Invalid or expired JWT`.
5. Immediately run **`RFR-C02`** (`POST /api/auth/refresh`) -> succeeds `200 OK` and saves a new `{{accessToken}}`.
6. Run **`RFR-C03`** (`GET /api/cinema/profile`) -> succeeds `200 OK`.

### Refresh Token & DB Session Expiration (`RFR-C04` .. `RFR-C06`)
1. Temporarily run backend with a 30-second refresh TTL:
   ```bash
   ./gradlew bootRun --args='--app.jwt.refresh-expiration-ms=30000'
   ```
2. Complete Step 1 + Step 2 OTP login (`03`), inspect the `Set-Cookie` response header (`cine_refresh_token=...`), and temporarily paste that raw test value into `{{expiredRefreshToken}}` (**Current Value only**).
3. Wait **> 30 seconds** until both the JWT `exp` claim and `refresh_token_session.expires_at` pass (verify via the read-only `SELECT` query in Section 4).
4. Run **`RFR-C04`**, **`RFR-C05`**, and **`RFR-C06`** -> all return `401 Invalid or expired refresh session` with no tokens/cookies issued.
5. **Restore normal backend configuration defaults immediately afterward (`app.jwt.expiration-ms=900000`, `app.jwt.refresh-expiration-ms=604800000`), restart Spring Boot, and clear `{{expiredRefreshToken}}`.**

---

## 9. Testing Refresh Token Rotation

Run **`RFR-A01`** then **`RFR-A04`**:
- `RFR-A04` sends the rotated `cine_refresh_token` stored by `RFR-A01` in Postman's Cookie Jar and asserts:
  1. New refresh cookie SHA-256 digest differs from `RFR-A01` (every refresh rotates the token).
  2. Refresh claim **`jti` changed**.
  3. Refresh claim **`sid` remained identical** (same session row updated in PostgreSQL).
  4. Refresh claim **`exp` remained identical** to original session expiration (**fixed lifetime — never extended indefinitely**).
  5. Account `sub` and `ver` match.
  - *(Note: Two `accessToken` strings issued within the same second can legitimately be identical because `JwtService` does not include `jti` on access tokens.)*

---

## 10. Testing Replay Detection (Account-Wide Revocation)

> **Warning (`[SESSION-REVOKING - MANUAL]`):** Replaying an old refresh token **revokes every active session** for that manager account (`auth_version` increments and all rows in `refresh_token_session` for that `cinema_id` are deleted).

1. Set `allowSessionRevocationTests` = **`true`** in **Current Value**.
2. Run **`16 -> D. Refresh Token Replay Detection`** step-by-step:
   - **`RFR-D01` -> `RFR-D02`** *(copy Gmail OTP into `{{otp}}` before `RFR-D02`)*: Captures disposable **Token A** (`{{previousRefreshToken}}`) + Access JWT.
   - **`RFR-D03`**: Refreshes with **Token A** -> captures replacement **Token B** (`{{rotatedRefreshToken}}`) + pre-replay Access JWT (`{{oldAccessToken}}`).
   - **`RFR-D04`**: **Replays original Token A** -> backend returns **`401 "Refresh token reuse detected"`** and revokes all sessions in DB.
   - **`RFR-D05`**: Confirms pre-replay Access JWT fails (`401`).
   - **`RFR-D06`**: Confirms replacement Token B now fails (`401`).
   - **`RFR-D07`**: Confirms account-wide session invalidation (`401`) and clears temporary replay variables.
   - **`RFR-D08` -> `RFR-D09`** *(copy fresh Gmail OTP)*: Restores valid access and Postman Cookie Jar session.
3. Reset `allowSessionRevocationTests` = **`false`** when done.

---

## 11. Testing Logout & Revocation

1. Safe negative logout tests **`RFR-E01`** (no Authorization -> `401`) and **`RFR-E02`** (expired JWT -> `401`) run anytime without affecting your session.
2. For **`RFR-E03` .. `RFR-E08`**:
   - Set `allowSessionRevocationTests` = **`true`** in **Current Value**.
   - *(Tip for `RFR-E05`: Because `cine_refresh_token` is `HttpOnly`, Postman scripts can read it via `pm.cookies.get()` only if `localhost` is allowed under **Cookies -> Domains Allowlist**, or by temporarily pasting pre-logout cookie value into `{{previousRefreshToken}}` before `RFR-E03`.)*
   - Run **`RFR-E03`** (`POST /api/auth/logout`) -> verifies `200`, `Set-Cookie: cine_refresh_token=; Max-Age=0`, and `auth_version` increment.
   - Run **`RFR-E04`..`RFR-E06`** -> verify old access JWT, old refresh JWT, and cleared cookie jar all fail with `401`.
   - Re-authenticate (`03`), then test **`RFR-E07` -> `RFR-E08`** (refresh followed immediately by logout).
   - Reset `allowSessionRevocationTests` = **`false`**.
   - *(Note: Logout invalidates refresh tokens via `cinema.auth_version` increment and clears the browser/Postman cookie; existing DB rows in `refresh_token_session` fail `auth_version` checks immediately without requiring immediate physical `DELETE`.)*

---

## 12. Testing Password Reset Revocation

> **Warning (`[PASSWORD-CHANGING - MANUAL]`):** Changes your manager password in PostgreSQL.

1. Set `allowPasswordChangingTests` = **`true`** and `newPassword` in **Current Value**.
2. Run **`16 -> F. Password Reset Revocation`** step-by-step:
   - `RFR-F01` -> `RFR-F02` *(copy Gmail OTP)*: captures pre-reset Access JWT & Refresh JWT (`{{previousRefreshToken}}`).
   - `RFR-F03`: requests password reset (`202 Accepted`). **Pause:** open Gmail, copy `#challengeId=<UUID>&token=<43_CHAR>` into `{{challengeId}}` and `{{resetToken}}`.
   - `RFR-F04`: resets password (`200 OK`, no JWT/cookie).
   - `RFR-F05` & `RFR-F06`: prove BOTH old Access JWT and old Refresh JWT fail (`401`).
   - `RFR-F07`: proves old password fails (`401`).
   - `RFR-F08` -> `RFR-F09` *(copy new Gmail OTP)*: logs in with `{{newPassword}}` and restores fresh session!
3. Update `{{managerPassword}}` (or change password back) and reset `allowPasswordChangingTests` = **`false`**.

---

## 13. Clearing Cookies, Opt-In Flags & Secrets Safely

After finishing a test session:
1. Open Postman **Cookies** -> delete `localhost` cookies (clears `cine_refresh_token`).
2. Clear **Current Value** on all credential variables: `accessToken`, `oldAccessToken`, `refreshToken`, `previousRefreshToken`, `rotatedRefreshToken`, `expiredRefreshToken`, `tamperedRefreshToken`, `expiredJwt`, `legacyJwt`, `otp`, `challengeId`, `verificationToken`, `resetToken` (plus `managerPassword`/`newPassword`/`enrollmentKey` if sharing workstation).
3. Ensure safety flags are reset to **`"false"`**:
   - `allowSessionRevocationTests = false`
   - `allowPasswordChangingTests = false`
   - `allowRateLimitTests = false`
   - `allowDestructiveTests = false`
4. Keep **Initial Value** empty for every sensitive variable before any export.

---

## 14. Safe Execution Matrix & Opt-In Guards

| Execution Group | Folders / Items | Default Collection Runner Behavior |
|---|---|---|
| **Safe Read/Validation & Refresh Smoke** | `00`, `06`, `07` (non-destructive), `08` (with images), `09` (non-destructive), `10`, `12`, `14`, `16 -> A`, `16 -> B`, `16 -> E01..E02` | Runs safely after OTP login |
| **Manual Email / Time Tests** | `02 -> VER-001/002/005`, `03 -> AUTH-002/003/007/008`, `04 -> PWD-005/007`, `15`, `16 -> C` | Needs Gmail input or temporary TTL expiry wait |
| **Session-Revoking (`allowSessionRevocationTests=true`)** | `05 -> SEC-007`, `16 -> D`, `16 -> E03..E08` | **Skipped automatically** via `pm.execution.skipRequest()` unless opted in |
| **Password-Changing (`allowPasswordChangingTests=true`)** | `04 -> PWD-004/008/009`, `16 -> F` | **Skipped automatically** unless opted in |
| **Rate-Limit Bursts (`allowRateLimitTests=true`)** | `02 -> VER-008`, `03 -> AUTH-012`, `13 -> #20`, `16 -> G01` | **Skipped automatically** unless opted in |
| **Destructive DB Cleanup (`allowDestructiveTests=true`)** | `07 -> Purge/Delete [DESTRUCTIVE]`, `09 -> Delete Completed Showtime` | **Skipped automatically** unless opted in |

---

## 15. Troubleshooting Refresh JWT & Auth Issues

| Problem / Symptom | Root Cause | Resolution |
|---|---|---|
| **Refresh cookie not stored in Postman** | Running HTTPS/Secure cookie over plain HTTP, host mismatch, or `disableCookies=true` | Check `Cookies -> localhost` and ensure `.env` sets `AUTH_REFRESH_COOKIE_SECURE=false` for local HTTP (`expectedSecureCookie=false`). |
| **`Secure` cookie incompatible with local HTTP** | `application.properties` defaults `app.auth.refresh-cookie-secure=true` | Set `AUTH_REFRESH_COOKIE_SECURE=false` in `.env` for `http://localhost:8082` (or set `expectedSecureCookie=true` if testing HTTPS). |
| **Mixing `localhost` and LAN IP (`10.20.11.179`)** | Cookie stores key by exact hostname; logging in on `localhost` won't send cookie to `10.20.11.179` | Always keep `{{baseUrl}}` on `http://localhost:8082` across Login, OTP, and Refresh. |
| **Browser cookie works, Postman 401 (or vice versa)** | Postman Cookie Jar and Chrome/Vite cookie store are isolated | Complete Folder `03` Step 1 + Step 2 directly inside Postman. |
| **Cookie sent on `/api/movies`? Not sent!** | Intentional security design: `Path=/api/auth` restricts cookie ONLY to `/api/auth/*` | Protected endpoints use `Authorization: Bearer {{accessToken}}`; only `/api/auth/refresh` uses `cine_refresh_token`. |
| **`400 Bad Request` on `/api/auth/refresh`** | Missing `X-Cine-Refresh` header (`MissingRequestHeaderException`) | Add header `X-Cine-Refresh: {{refreshHeaderValue}}` (`1`). |
| **`403 Forbidden` `"Invalid refresh request"`** | `X-Cine-Refresh` header is not `"1"` | Set `refreshHeaderValue = 1`. |
| **`401` `"Invalid or expired JWT"` on `/api/auth/refresh`** | Expired/invalid `Authorization: Bearer` header attached (`JwtAuthenticationFilter` runs before controller!) | Set Authorization tab on `/api/auth/refresh` to **No Auth** and ensure no `Authorization` header is present. |
| **Accidentally sending two `Cookie` headers** | Both Postman Cookie Jar AND manual `Cookie` header active | Set `disableCookies: true` (under Settings) whenever specifying a manual `Cookie` header. |
| **Access JWT expired during testing (`401`)** | 15-minute `accessToken` TTL elapsed | Run `16 -> RFR-A01` once to rotate cookie and refresh `{{accessToken}}`. |
| **Expired refresh session (`401`)** | 7-day `refresh_token_session` TTL elapsed (or temporary short TTL elapsed) | Re-authenticate via Folder `03` (`login` + `verify-otp`). |
| **Stale Postman environment variables** | Old `challengeId`, `otp`, `oldAccessToken`, or `previousRefreshToken` left from earlier runs | Clear dynamic variables (Section 13) and re-run Step 1 + Step 2. |
| **`500` / SQL `relation "refresh_token_session" does not exist`** | V4 SQL migration was not executed (`ddl-auto=none`) | Execute Section 4 `psql` command against `cine-cinema-postgres`. |
| **Backend fails to start (`app.jwt.refresh-secret` missing)** | `JWT_REFRESH_SECRET` missing/unconfigured in `.env` | Add Base64-encoded HMAC secret (>=32 bytes) as `JWT_REFRESH_SECRET` in `.env` and restart Spring Boot. |
| **`401` `"Refresh token reuse detected"` / all sessions suddenly fail** | Old rotated refresh cookie was replayed (or uncoordinated parallel refresh calls raced!) | Re-run Step 1 + Step 2 OTP login cleanly (`auth_version` bumped & DB sessions cleared). |
| **`429` `"Too many refresh requests"` (or auth 429)** | `AuthRateLimiter` fixed window hit (e.g., >60 refreshes/15m per IP, >5 logins/15m per email) | Wait up to 15 minutes (or restart local dev Spring Boot process). Keep `allowRateLimitTests=false`. |
| **OTP / reset email not delivered** | n8n (`5678`) stopped, `X-Cine-Auth-Key` mismatch, or Gmail OAuth expired | Verify n8n workflow active via Folder `15` webhook test. |
| **Tokens fail immediately after Password Reset** | `AuthService.resetPassword` incremented `cinema.auth_version` intentionally | Expected security behavior — complete fresh Step 1 + Step 2 login with new password. |

---

## 16. Test Image Setup for Poster Testing

In `08 - Movie Posters -> Upload Poster` and `Replace Poster`:
1. Open **Body -> form-data**.
2. Set key `file` to **File**.
3. Select `test_image/test.jpeg` (or `test_image/test2.jpeg`). Do not add a manual `Content-Type` header.
