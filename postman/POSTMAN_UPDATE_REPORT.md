# 📋 Cine Cinema — Postman Synchronization & Update Report

> **Update Date:** 2026-12-04
> **Scope:** Full synchronization of Postman Collection & Environment with Cinema-Side Spring Boot authentication security, profile restrictions, logout, and n8n auth email webhook testing.
> **Verification Mode:** Offline validation against actual backend controllers, DTOs, services, and Node JS syntax check (`NOT LIVE VERIFIED` against a running server inside Postman Runner).

---

## A. Collection Summary

- **Total Requests:** **232** across **16 folders** (`00` – `15`)
- **Total `pm.test()` Assertions:** **490** across **253** script blocks
- **Total Environment Variables:** **67** (zero hardcoded secrets, tokens, OTPs, or passwords)
- **Implemented HTTP Endpoints Covered:** **40** across **10** controllers (+ 1 whitelisted `/api/hello` probe + 3 direct n8n webhook tests)

| Folder | Requests | Key Coverage |
|---|---:|---|
| `00 - Health and Connectivity` | 1 | `GET /api/hello` reachability probe |
| `01 - Manager Registration` | 9 | `POST /api/auth/register`, `X-Cine-Enrollment-Key`, 403/409/400, 72-byte limit |
| `02 - Email Verification` | 8 | `POST /api/auth/verify-email`, `POST /api/auth/resend-verification`, 429 burst |
| `03 - Login and OTP Authentication` | 12 | Step 1 `OTP_REQUIRED` (asserts NO JWT), Step 2 `verify-otp` (captures `{{accessToken}}`), 403/401/400/429 |
| `04 - Forgot and Reset Password` | 9 | `POST /api/auth/forgot-password` (202 enumeration-safe), `POST /api/auth/reset-password`, old vs new login |
| `05 - JWT and Session Security` | 13 | Missing/invalid/expired/legacy/revoked JWTs, `POST /api/auth/logout`, HTTP/JSON negative security |
| `06 - Cinema Profile` | 10 | `GET / PUT /api/cinema/profile`, rejects direct email change (`400`) |
| `07 - Movies` | 29 | CRUD, `?archived=`, `PATCH /archive`, `POST /purge`, negative checks |
| `08 - Movie Posters` | 16 | Upload, retrieve, replace, delete, validation |
| `09 - Showtimes` | 37 | CRUD, filters, lifecycle, `PATCH /status`, `PATCH /price`, overlap & delete checks |
| `10 - Seat Availability` | 3 | `GET /api/showtimes/{id}/seats` |
| `11 - Reservations` | 56 | Manager list/filter/details/`PUT /paid`/`POST /cancel` + `DEV ONLY` `/api/dev/*` |
| `12 - Archived Records and History` | 3 | `GET /api/reservations/archive` & `GET /api/movies?archived=true` |
| `13 - AI Chatbot` | 20 | `POST /api/chatbot/message`, history/length checks, 429 rate limit |
| `14 - Daily Report Automation` | 3 | `GET /api/automation/daily-report` (`X-Cine-Report-Key`) |
| `15 - n8n Authentication Webhook Testing` | 3 | Manual tests for `LOGIN_OTP`, `VERIFY_EMAIL`, `RESET_PASSWORD` |

---

## B. Key Synchronization Changes (vs. Previous 198-Request Collection)

1. **Replaced outdated single-step password login:**
   - Old `Login Cinema` asserted `accessToken` directly from `POST /api/auth/login`.
   - Updated to 2-step flow: Step 1 (`POST /api/auth/login`) asserts `status == "OTP_REQUIRED"`, captures `{{challengeId}}`, and asserts **absence** of JWT fields; Step 2 (`POST /api/auth/verify-otp`) submits `{{challengeId}}` + `{{otp}}` and captures `{{accessToken}}`.
2. **Removed obsolete Profile email-change expectations:**
   - Deleted outdated `Update Profile - Update Email` (`200`) and `Update Profile - Duplicate Email Conflict` (`409`) tests that contradicted `CinemaProfileService`.
   - Added `Update Profile - Reject Direct Email Change (400)` matching `"Login email cannot be changed directly"`, and updated `Update Cinema Profile` to reuse `{{profileEmail}}` captured from `GET /api/cinema/profile`.
3. **Added full coverage for new auth endpoints & security controls:**
   - `X-Cine-Enrollment-Key` registration tests (`403` missing/wrong, `400` >72 UTF-8 bytes)
   - Email verification (`POST /api/auth/verify-email`) & resend (`POST /api/auth/resend-verification`)
   - Forgot password (`202` enumeration-safe) & reset password (`POST /api/auth/reset-password`)
   - Legacy/expired/revoked JWT checks and server-side `POST /api/auth/logout` (`auth_version` bump)
   - Direct manual n8n webhook tests (`15 - n8n Authentication Webhook Testing`)
4. **Standardized environment variable names:**
   - Added `frontendUrl`, `n8nBaseUrl`, `managerEmail`, `managerPassword`, `newPassword`, `enrollmentKey`, `accessToken`, `oldAccessToken`, `challengeId`, `otp`, `verificationToken`, `resetToken`, `reservationId`, `dailyReportApiKey`, `authEmailWebhookSecret`, `profileEmail`, `expiredJwt`, `legacyJwt`.
5. **Preserved Kafka & gRPC artifacts unchanged:**
   - `postman/Cine_Cinema_Kafka.asyncapi.yaml`, `postman/catalog.proto`, and `postman/KAFKA_AND_GRPC_TESTING.md` remain intact and valid.
