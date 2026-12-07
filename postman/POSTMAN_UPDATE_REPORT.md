# 📋 Cine Cinema — Postman Synchronization & Refresh JWT Update Report

> **Update Date:** 2026-12-07
> **Project:** Cine Cinema — Cinema-Side Backend (`http://localhost:8082`, Spring Boot 4.1.2, Java 21)
> **Scope:** Complete inspection and in-place synchronization of the Postman collection, local environment, test case matrix, and testing guide for Refresh JWT authentication, HttpOnly refresh cookie rotation, replay detection, logout revocation, password-reset revocation, and IP rate limiting.
> **Important Status Notice:** Backend and frontend source code were treated as read-only (`NOT modified`). Static validation and mocked unit tests ran cleanly; **live Postman Runner integration tests against running Spring Boot + PostgreSQL + n8n + Gmail were NOT executed**.

---

## 1. Files Inspected

### Backend Java, SQL, Properties & Infrastructure
- [`backend/src/main/java/com/cinemaapp/cinema/controller/AuthController.java`](../backend/src/main/java/com/cinemaapp/cinema/controller/AuthController.java)
- [`backend/src/main/java/com/cinemaapp/cinema/service/AuthService.java`](../backend/src/main/java/com/cinemaapp/cinema/service/AuthService.java)
- [`backend/src/main/java/com/cinemaapp/cinema/service/JwtService.java`](../backend/src/main/java/com/cinemaapp/cinema/service/JwtService.java)
- [`backend/src/main/java/com/cinemaapp/cinema/auth/RefreshTokenService.java`](../backend/src/main/java/com/cinemaapp/cinema/auth/RefreshTokenService.java)
- [`backend/src/main/java/com/cinemaapp/cinema/auth/AuthRateLimiter.java`](../backend/src/main/java/com/cinemaapp/cinema/auth/AuthRateLimiter.java)
- [`backend/src/main/java/com/cinemaapp/cinema/config/JwtAuthenticationFilter.java`](../backend/src/main/java/com/cinemaapp/cinema/config/JwtAuthenticationFilter.java)
- [`backend/src/main/java/com/cinemaapp/cinema/config/SecurityConfig.java`](../backend/src/main/java/com/cinemaapp/cinema/config/SecurityConfig.java)
- [`backend/src/main/java/com/cinemaapp/cinema/repository/CinemaRepository.java`](../backend/src/main/java/com/cinemaapp/cinema/repository/CinemaRepository.java)
- [`backend/src/main/java/com/cinemaapp/cinema/entity/Cinema.java`](../backend/src/main/java/com/cinemaapp/cinema/entity/Cinema.java)
- [`backend/src/main/java/com/cinemaapp/cinema/dto/LoginResponse.java`](../backend/src/main/java/com/cinemaapp/cinema/dto/LoginResponse.java)
- [`backend/src/main/java/com/cinemaapp/cinema/dto/ApiErrorResponse.java`](../backend/src/main/java/com/cinemaapp/cinema/dto/ApiErrorResponse.java)
- [`backend/src/main/java/com/cinemaapp/cinema/exception/ApiErrorResponseWriter.java`](../backend/src/main/java/com/cinemaapp/cinema/exception/ApiErrorResponseWriter.java)
- [`backend/src/main/java/com/cinemaapp/cinema/exception/GlobalExceptionHandler.java`](../backend/src/main/java/com/cinemaapp/cinema/exception/GlobalExceptionHandler.java)
- [`backend/src/main/resources/application.properties`](../backend/src/main/resources/application.properties)
- [`backend/src/main/resources/db/migration/V4__refresh_token_sessions.sql`](../backend/src/main/resources/db/migration/V4__refresh_token_sessions.sql)
- [`backend/src/main/resources/schema.sql`](../backend/src/main/resources/schema.sql) *(verified `refresh_token_session` absence)*
- [`backend/src/main/java/com/cinemaapp/cinema/automation/DailyReportController.java`](../backend/src/main/java/com/cinemaapp/cinema/automation/DailyReportController.java) *(plus full controller route inventory across all 10 controllers)*
- [`docker-compose.yml`](../docker-compose.yml)

### Frontend & Automated Tests
- [`frontend/src/lib/api.js`](../frontend/src/lib/api.js)
- [`frontend/src/App.jsx`](../frontend/src/App.jsx)
- [`frontend/src/pages/Login.jsx`](../frontend/src/pages/Login.jsx)
- [`frontend/src/lib/api.test.js`](../frontend/src/lib/api.test.js)
- [`backend/src/test/java/com/cinemaapp/cinema/controller/AuthControllerTest.java`](../backend/src/test/java/com/cinemaapp/cinema/controller/AuthControllerTest.java)
- [`backend/src/test/java/com/cinemaapp/cinema/service/JwtServiceTest.java`](../backend/src/test/java/com/cinemaapp/cinema/service/JwtServiceTest.java)
- [`backend/src/test/java/com/cinemaapp/cinema/auth/AuthRateLimiterTest.java`](../backend/src/test/java/com/cinemaapp/cinema/auth/AuthRateLimiterTest.java)
- [`backend/src/test/java/com/cinemaapp/cinema/service/AuthServiceSecurityTest.java`](../backend/src/test/java/com/cinemaapp/cinema/service/AuthServiceSecurityTest.java)

---

## 2. Files Modified

All updates were applied strictly in place inside `postman/` (preserving original collection `_postman_id: "cine-cinema-api-tests-collection"` and environment `id: "a1b2c3d4-e5f6-7890-abcd-ef1234567890"` without creating duplicates):

1. [`postman/Cine_Cinema_Complete_API_Tests.postman_collection.json`](./Cine_Cinema_Complete_API_Tests.postman_collection.json)
2. [`postman/Cine_Cinema_Local.postman_environment.json`](./Cine_Cinema_Local.postman_environment.json)
3. [`postman/API_TEST_CASES.md`](./API_TEST_CASES.md)
4. [`postman/README_POSTMAN_TESTING.md`](./README_POSTMAN_TESTING.md)
5. [`postman/POSTMAN_UPDATE_REPORT.md`](./POSTMAN_UPDATE_REPORT.md)

Unmodified per scope: `Cine_Cinema_Kafka.asyncapi.yaml`, `KAFKA_AND_GRPC_TESTING.md`, `catalog.proto`, `backend/*`, `frontend/*`, `.env`, and shared contracts.

---

## 3. Previous vs. Updated Collection Counts

| Metric | Previous Baseline | Updated State | Delta |
|---|---:|---:|---:|
| **Top-Level Folders** | **16** (`00`–`15`) | **17** (`00`–`16`) | **+1** |
| **Total Folder Nodes (Incl. Subfolders)** | **16** | **24** (`17` top-level + `7` in `16`) | **+8** |
| **Total Requests** | **232** | **279** | **+47** |
| **Environment Variables** | **67** | **84** | **+17** |
| **Script Blocks (`prerequest` + `test`)** | **253** | **339** | **+86** |
| **`pm.test()` Assertions** | **490** | **706** | **+216** |
| **Controller REST Endpoints Covered** | **40** / 40 *(at time)* | **41** / 41 *(across 10 controllers)* | **+1** (`POST /api/auth/refresh`) |

---

## 4. New Requests Added (`47` Total in Folder `16 - Refresh JWT and Session Lifecycle`)

| Subfolder | New Requests | Focus |
|---|---:|---|
| `A. Successful Refresh and Rotation` | **5** (`RFR-A01`..`RFR-A05`) | Cookie-jar `POST /api/auth/refresh` without `Authorization`, protected API calls with refreshed JWT, 2nd refresh verifying cookie digest & `jti` change while `sid`, `sub`, `ver`, and fixed `exp` remain constant, `Cache-Control: no-store`, no refresh token in JSON |
| `B. Missing and Invalid Credentials` | **9** (`RFR-B01`..`RFR-B09`) | Missing/empty/malformed/tampered cookies (`401`), access JWT as cookie (`401`), refresh JWT as Bearer (`401`), missing `X-Cine-Refresh` (`400`), wrong `X-Cine-Refresh: 0` (`403`), valid cookie + expired Bearer header rejected by filter (`401`) |
| `C. Expiration Testing` | **6** (`RFR-C01`..`RFR-C06`) | Manual expiry checks: expired access JWT (`401`) -> refresh recovers (`200`) -> protected call (`200`); expired refresh JWT (`401`, no token/cookie); DB-expired session (`401`) |
| `D. Refresh Token Replay Detection` | **9** (`RFR-D01`..`RFR-D09`) | 10-step isolated `[SESSION-REVOKING - MANUAL]` replay flow (`allowSessionRevocationTests=true`): Token A capture -> rotate to Token B -> replay Token A -> `401 "Refresh token reuse detected"` -> pre-replay access JWT rejected -> Token B rejected -> all sessions invalidated -> OTP re-login restore |
| `E. Logout and Revocation` | **8** (`RFR-E01`..`RFR-E08`) | Safe logout negative checks (no JWT `401`, expired JWT `401`); opt-in `[SESSION-REVOKING - MANUAL]` logout cookie deletion (`Max-Age=0`), old access/refresh rejection (`401`), post-delete cookie-jar refresh rejection (`401`), and refresh->logout flow |
| `F. Password Reset Revocation` | **9** (`RFR-F01`..`RFR-F09`) | 9-step `[PASSWORD-CHANGING - MANUAL]` flow (`allowPasswordChangingTests=true`): capture tokens -> forgot password -> reset password -> verify old access JWT & old refresh JWT fail (`401`) -> old password fails -> new password + OTP login succeeds |
| `G. Rate Limiting and Concurrency` | **1** (`RFR-G01`) + docs | Opt-in `[MANUAL BURST TEST]` (`allowRateLimitTests=true`, `disableCookies=true`) using safe invalid cookie probe for `60 req/15m` IP quota (`429`) without triggering replay revocation, plus React single-flight concurrency notes |

---

## 5. Existing Requests Updated

1. **Folder `03 - Login and OTP Authentication`:**
   - `Step 1 - Login Correct Credentials`: added checks confirming no `refreshToken` / `refresh_token` in JSON and no `Set-Cookie: cine_refresh_token=`.
   - `Step 2 - Verify OTP (Issues JWT) [MANUAL OTP FROM GMAIL]`: upgraded tests to check `accessToken`, `Bearer`, HS256 3-part structure, Base64URL claim inspection (`sub`, `ver`, `otp_verified=true`, `iat`, `exp`, `expectedAccessTokenLifetimeMs` ±1000ms), `Cache-Control: no-store`, absence of refresh token in JSON, `Set-Cookie: cine_refresh_token` attributes (`HttpOnly`, `SameSite=Strict`, `Path=/api/auth`, positive `Max-Age`, `Secure` vs `expectedSecureCookie`), `accessTokenExpiresAt`, and non-secret refresh metadata (`refreshSessionId`, `refreshJwtId`, `refreshExpiresAt`).
   - All negative/replacement requests in Folder `03`: added assertions verifying no `accessToken` or non-empty `cine_refresh_token` cookie is issued; guarded `AUTH-012` 429 burst test with `allowRateLimitTests`.
2. **Folder `05 - JWT and Session Security`:**
   - `Logout - Revoke All Active Sessions (200) [SESSION-REVOKING - MANUAL]`: added opt-in guard (`allowSessionRevocationTests`) and assertions verifying `Set-Cookie: cine_refresh_token=; Max-Age=0` deletion attributes.
3. **Safety Opt-In Guards Added (`pm.execution.skipRequest()` when flag !== `"true"`):**
   - `02 -> Resend Verification - Rate Limit Exceeded (429)` (`allowRateLimitTests`)
   - `04 -> Reset Password - Valid Token`, `Login With Old Password`, `Login With New Password` (`allowPasswordChangingTests`)
   - `07 -> Purge Archived Movie [DESTRUCTIVE]`, `Delete Movie (No Dependents) [DESTRUCTIVE]` (`allowDestructiveTests`)
   - `09 -> Delete Eligible Completed Showtime [DESTRUCTIVE - MANUAL]` (`allowDestructiveTests`)
   - `13 -> 20. Chatbot - Rate Limit Exceeded 429` (`allowRateLimitTests`)
4. **Bug Fixes Discovered in Existing Negative Tests:**
   - `06 -> Update Profile - Invalid Token`: changed `Authorization` header from `Bearer {{accessToken}}` to `Bearer invalid_token_here_12345` so it properly tests `401`.
   - `13 -> 19. Chatbot - Invalid JWT (401)`: changed `Authorization` header from `Bearer {{accessToken}}` to `Bearer invalid.jwt.token` so it properly tests `401`.

---

## 6. New Environment Variables (`17` Added -> `84` Total)

All credential variables are `type: "secret"` with **empty (`""`)** values:
- **Secret Credential / Replay Isolation Variables (empty):** `refreshToken`, `previousRefreshToken`, `rotatedRefreshToken`, `expiredRefreshToken`, `tamperedRefreshToken`
- **Non-Secret Cookie / Token Metadata (empty):** `refreshSessionId`, `refreshJwtId`, `refreshExpiresAt`, `accessTokenExpiresAt`
- **Non-Sensitive Expected Contract Defaults:** `expectedAccessTokenLifetimeMs="900000"`, `expectedRefreshTokenLifetimeMs="604800000"`, `refreshHeaderValue="1"`, `expectedSecureCookie="false"`
- **Opt-In Runner Guard Defaults:** `allowSessionRevocationTests="false"`, `allowPasswordChangingTests="false"`, `allowRateLimitTests="false"`, `allowDestructiveTests="false"`

---

## 7. Refresh-Token Test Coverage Summary

- Cookie issuance on Step 2 OTP (`/api/auth/verify-otp`), never on Step 1 (`/api/auth/login`) or failure paths.
- Cookie security flags: `HttpOnly`, `SameSite=Strict`, `Path=/api/auth`, positive `Max-Age`, environment-matched `Secure`, plus `Cache-Control: no-store`.
- Refresh rotation mechanics (`RFR-A01..A05`): token & `jti` rotate on every refresh, `sid` & account identity remain stable, and original `exp` does not slide/extend.
- Negative/isolated refresh matrix (`RFR-B01..B09`) using `protocolProfileBehavior.disableCookies: true` to prevent cookie-jar leakage or duplicate `Cookie` headers.
- Expiration (`RFR-C`), replay detection (`RFR-D`), logout revocation (`RFR-E`), password-reset revocation (`RFR-F`), and safe IP rate-limit burst testing (`RFR-G`, 60/15m).

---

## 8. Validation Results (Strictly Categorized)

### Static Validation Passed
- Parsed `Cine_Cinema_Complete_API_Tests.postman_collection.json` and `Cine_Cinema_Local.postman_environment.json` cleanly via Node.js (`v26.13.1`).
- Verified Postman Collection v2.1.0 schema structure (`schemaErrors: []`), `279` requests, `17` top-level folders, `24` folder nodes, `84` environment variables, `95` enumerated Doc IDs (`dupDocIds: []`), `0` duplicate request names (`dupNames: []`).
- Compiled all `339` pre-request and test JavaScript scripts (`706` `pm.test()` calls) using `vm.Script` with **0 syntax errors** (`jsErrors: []`).
- Verified all `{{var}}` & `pm.environment` keys exist in environment (`missingVars: []`), zero non-empty exported secrets (`nonEmptySecrets: []`), all refresh endpoints use `auth.type = "noauth"`, all positive protected endpoints use `Authorization: Bearer {{accessToken}}`, all unsafe/revoking/burst/destructive items require explicit opt-in guards (`unguardedUnsafeRequests: []`), and all **41/41** implemented backend `@RestController` routes map cleanly.

### Mocked Validation Passed
- **Frontend Unit Tests:** `node --test frontend/src/lib/api.test.js` -> **15 passed, 0 failed**.
- **Backend Mocked MVC/Unit Auth Suite (`./gradlew --offline test`):** **30 passed, 0 failed, 0 errors, 0 skipped**:
  - `AuthRateLimiterTest`: 5 passed
  - `AuthControllerTest`: 6 passed
  - `AuthServiceOtpTest`: 3 passed
  - `AuthServiceSecurityTest`: 7 passed
  - `JwtServiceTest`: 9 passed

### Live Integration Tests & Manual Tests Required
- **Not Live Tested in Postman Runner (`Not tested because live interactive session / Gmail / full stack runner not invoked`):** End-to-end live execution against running Spring Boot (`8082`) + PostgreSQL (`5432`) + n8n (`5678`) + Gmail inbox.
- **Manual Tests Required:** Any request requiring real Gmail delivery (`02`, `03 AUTH-002`, `04`, `15`, `16 -> D02/D09/F02/F09`), short-TTL expiry waits (`16 -> C`), `[SESSION-REVOKING - MANUAL]` flows (`05`, `16 -> D/E`), `[PASSWORD-CHANGING - MANUAL]` flows (`04`, `16 -> F`), `[MANUAL BURST TEST]` rate limits (`02`, `03`, `13`, `16 -> G`), file-upload poster negative checks (`08`), and `[DESTRUCTIVE]` cleanups (`07`, `09`).

---

## 9. Security Observations

1. **Refresh Cookie Isolation:** `Path=/api/auth`, `HttpOnly`, `SameSite=Strict`, and custom anti-CSRF header `X-Cine-Refresh: 1` ensure refresh cookies are never attached to `/api/movies`, `/api/cinema/profile`, `/api/showtimes`, or `/api/reservations` and resist cross-origin CSRF.
2. **Postman Isolation:** Negative/replay tests use `protocolProfileBehavior.disableCookies: true` so Postman's valid Cookie Jar never bleeds into missing/malformed/replayed cookie tests.
3. **Credential Hygiene:** Zero real secrets, passwords, OTPs, JWTs, or signing keys are stored or printed in Postman scripts or exported files. Normal refresh flows rely on Postman's Cookie Jar and record only non-secret claims (`sid`, `jti`, `exp`, SHA-256 digest in memory).
4. **Host Boundary:** Postman's Cookie Jar and Chrome's browser cookies are isolated stores, and `localhost` cookies will not match LAN IPs (`10.20.11.179`).

---

## 10. Existing Backend / Frontend Limitations Discovered (Unmodified — Reported Separately)

1. **`Secure` Cookie Default Over Local HTTP (`application.properties:38`, `AuthController.java:42`):**
   - *Reason:* `app.auth.refresh-cookie-secure=${AUTH_REFRESH_COOKIE_SECURE:true}` defaults `secureCookie` to `true`.
   - *Impact:* When testing locally over plain `http://localhost:8082` without setting `AUTH_REFRESH_COOKIE_SECURE=false` in `.env`, Spring emits `; Secure`, which HTTP clients / Postman HTTP requests may refuse to persist or return. Meanwhile the collection uses `expectedSecureCookie=false` for local HTTP unless updated.
   - *Recommendation:* Set `AUTH_REFRESH_COOKIE_SECURE=false` in local `.env` (or update `expectedSecureCookie=true` when testing over HTTPS).
2. **Missing `X-Cine-Refresh` Header Returns Spring MVC `400` Instead of `403` (`AuthController.java:366`, `GlobalExceptionHandler.java`):**
   - *Reason:* `@RequestHeader("X-Cine-Refresh") String refreshHeader` defaults to `required = true`, and `GlobalExceptionHandler` has no `MissingRequestHeaderException` handler.
   - *Impact:* Omitting `X-Cine-Refresh` returns Spring MVC default `400 Bad Request` rather than `AuthController`'s `403 "Invalid refresh request"`.
   - *Recommendation:* Set `required = false` on `@RequestHeader` if consistent `403 "Invalid refresh request"` (or a uniform `ApiErrorResponse`) is preferred.
3. **`JwtAuthenticationFilter` Runs Before `/api/auth/refresh` (`JwtAuthenticationFilter.java`):**
   - *Reason:* Filter has no `shouldNotFilter()` exclusion for `/api/auth/refresh`.
   - *Impact:* Sending an expired/invalid `Authorization: Bearer` header alongside a valid `cine_refresh_token` returns `401 "Invalid or expired JWT"` from the filter before `AuthController.refresh()` runs.
   - *Recommendation:* Keep `No Auth` on refresh requests (as implemented in `frontend/src/lib/api.js` and Postman Folder `16`), or exempt `/api/auth/refresh` in `shouldNotFilter` if stale `Authorization` headers should be ignored.
4. **Same-Second Access JWT Strings Can Repeat (`JwtService.java:110 generateToken`):**
   - *Reason:* Access JWTs omit `jti` and use 1-second `Date` `iat`/`exp` precision.
   - *Impact:* Two access JWTs minted within the same second are identical strings. Callers must not fail tests assuming string inequality across sub-second refreshes.
   - *Recommendation:* Keep tests validating claim integrity/expiry (as updated in `RFR-A01`/`RFR-A04`), or add `.id(UUID.randomUUID().toString())` if per-token `jti` uniqueness is desired later.
5. **Baseline `schema.sql` Lacks `refresh_token_session` (`backend/src/main/resources/schema.sql` vs `V4__refresh_token_sessions.sql`):**
   - *Reason:* `V4__refresh_token_sessions.sql` creates `refresh_token_session`, while `schema.sql` has not been updated and Hibernate DDL is `none`.
   - *Impact:* Fresh databases initialized from `schema.sql` alone lack `refresh_token_session`; existing databases must run `V4` manually via `psql`.
   - *Recommendation:* Apply `V4__refresh_token_sessions.sql` via Docker `psql` and append its DDL to `schema.sql`.
6. **Stale Session Rows Remain Until Expiry on Logout/Reset (`AuthService.java:323,702` vs `RefreshTokenService.java`):**
   - *Reason:* `logout()` and `resetPassword()` increment `cinema.auth_version` (immediately blocking old refresh tokens via `auth_version` checks) without executing `DELETE FROM refresh_token_session WHERE cinema_id = ?`.
   - *Impact:* Security is intact (old sessions cannot refresh), though revoked rows remain in PostgreSQL until overwritten or expired.
   - *Recommendation:* Optionally delete `refresh_token_session` rows for `cinemaId` inside `logout()` and `resetPassword()` cleanly.
7. **Automated Refresh Test Coverage Gaps (`AuthControllerTest.java`, `RefreshTokenService.java`, `frontend/src/lib/api.test.js`, `frontend/src/App.jsx:185-212`):**
   - *Reason:* No unit/MVC test currently exercises `POST /api/auth/refresh` or `RefreshTokenService` replay/rotation/expiry, and `api.test.js` does not yet test `refreshAccessToken()` single-flight behavior. Also in `App.jsx` (`signOut`), if `logoutSession(token)` throws `401` on an already-revoked session, local state stays signed in rather than falling back to `disconnect()`.
   - *Recommendation:* Add dedicated `RefreshTokenServiceTest` + `AuthControllerTest` `/refresh` MVC cases and `api.test.js` refresh concurrency tests.

---

## 11. Exact Instructions for Importing & Running

1. Start infrastructure: `docker compose up -d` (Postgres) + `docker compose -f compose.kafka.yml up -d` (Kafka) + n8n (`5678`).
2. Apply V4 migration once (only if not yet applied):
   ```bash
   docker exec -i cine-cinema-postgres \
   psql -v ON_ERROR_STOP=1 -U cinema_user -d cinema_db \
   < backend/src/main/resources/db/migration/V4__refresh_token_sessions.sql
   ```
3. Ensure `.env` sets `JWT_REFRESH_SECRET` and (for plain local HTTP) `AUTH_REFRESH_COOKIE_SECURE=false`.
4. Start Spring Boot (`./gradlew bootRun` in `backend/`, or add `--spring.profiles.active=dev` for Folder `11` `/api/dev/*`).
5. Import `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json` and `postman/Cine_Cinema_Local.postman_environment.json` into Postman Desktop (choose **Replace** on matching IDs).
6. Select **`Cine Cinema - Local Development`**, fill `managerEmail`, `managerPassword`, `enrollmentKey`, `dailyReportApiKey`, `authEmailWebhookSecret` in **Current Value only**.
7. Run Folder `03` Step 1 (`POST /api/auth/login`), copy Gmail OTP into `{{otp}}`, run Folder `03` Step 2 (`POST /api/auth/verify-otp`).
8. Run **`16 - Refresh JWT and Session Lifecycle -> A. Successful Refresh and Rotation`** and **`B. Missing and Invalid Credentials`** (plus normal workspace Folders `00`, `06`–`12`, `14`).
9. Opt-in manually (`true` temporarily, then reset `false`) when running `[SESSION-REVOKING - MANUAL]`, `[PASSWORD-CHANGING - MANUAL]`, `[MANUAL BURST TEST]`, or `[DESTRUCTIVE]` suites.
