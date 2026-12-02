# 🎬 Cine Cinema — API Test Case Matrix

> **Project:** Cine Cinema (Cinema-Side Backend, Spring Boot 4.1.2, Port `8082`)  
> **Collection:** `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json`  
> **Base URL:** `{{baseUrl}}` (`http://localhost:8082`)  
> **Total Postman Collection Requests:** **198** across **14 folders** (`00` – `13`)  
> **Live Execution Status:** `NOT LIVE VERIFIED` (generated/updated by inspecting local source code; no live HTTP requests executed)

---

## 📖 Status Legend

| Label / Tag | Meaning |
|---|---|
| `IMPLEMENTED` | Endpoint exists in local Spring Boot controllers and is configured in Postman (`NOT LIVE VERIFIED`) |
| `DEV ONLY` | Endpoint uses `@Profile("dev")`; requires `--spring.profiles.active=dev` (returns `404` otherwise) |
| `REQUIRES MANUAL SETUP` | Requires manual precondition (e.g., selecting image files, second DB account, completed showtime ID, or manual rate-limit burst) |
| `NOT IMPLEMENTED` | Route is whitelisted or mentioned in docs/specs, but no controller method implements it |
| `NOT LIVE VERIFIED` | Offline-verified against Java source code & JSON schema; not executed against running server |

---

## 00. Health & Connection Tests (1 Request)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| HEALTH-001 | Check `/api/hello` reachability | `GET` | `/api/hello` | No (`permitAll`) | — | `404` (or `200` if added) | Whitelisted in `SecurityConfig`; no controller currently maps `/api/hello` | Backend running | `GET Hello Endpoint` | `NOT IMPLEMENTED` (Route whitelisted only) · `NOT LIVE VERIFIED` |

---

## 01. Authentication Tests (13 Requests)

> **Source Note (`AuthService.java`):** The single-cinema `cinemaRepository.count() > 0` check is currently commented out in `AuthService.java`; duplicate registration currently returns `409 Conflict` on duplicate email (`cinemaRepository.existsByEmail`).

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| AUTH-001 | Register cinema — valid data | `POST` | `/api/auth/register` | No | `{name, address, email, password}` | `201 Created` | Returns `CinemaResponse` (`id, name, address, email`); no `password`; saves `cinemaId` | Unique email | `Register Cinema Account` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-002 | Login cinema — valid credentials | `POST` | `/api/auth/login` | No | `{email, password}` | `200 OK` | Returns `{accessToken, tokenType:"Bearer"}`; saves `{{token}}` | Account exists | `Login Cinema` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-003 | Login — invalid email | `POST` | `/api/auth/login` | No | Unknown email | `401 Unauthorized` | `ApiErrorResponse`: `"Invalid email or password"` | None | `Login - Invalid Email` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-004 | Login — wrong password | `POST` | `/api/auth/login` | No | Wrong password | `401 Unauthorized` | `ApiErrorResponse`: `"Invalid email or password"` | Account exists | `Login - Wrong Password` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-005 | Login — missing/blank email | `POST` | `/api/auth/login` | No | `{email:"", password}` | `400 Bad Request` | Validation error map with `email` | None | `Login - Missing Email` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-006 | Login — missing/blank password | `POST` | `/api/auth/login` | No | `{email, password:""}` | `400 Bad Request` | Validation error map with `password` | None | `Login - Missing Password` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-007 | Login — invalid email format | `POST` | `/api/auth/login` | No | `{email:"not-an-email", password}` | `400 Bad Request` | Validation error map with `email` | None | `Login - Invalid Email Format` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-008 | Register — duplicate email | `POST` | `/api/auth/register` | No | Same `{{testEmail}}` | `409 Conflict` | `ApiErrorResponse`: `"This email is already registered"` | Email registered | `Register - Duplicate Cinema` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-009 | Register — missing/blank name | `POST` | `/api/auth/register` | No | `{name:"", ...}` | `400 Bad Request` | Validation error map with `name` | None | `Register - Missing Name` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-010 | Register — short password (<8 chars) | `POST` | `/api/auth/register` | No | `{password:"short", ...}` | `400 Bad Request` | Validation error map with `password` | None | `Register - Short Password` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-011 | Register — invalid email format | `POST` | `/api/auth/register` | No | `{email:"not-an-email", ...}` | `400 Bad Request` | Validation error map with `email` | None | `Register - Invalid Email Format` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-012 | Register — missing email | `POST` | `/api/auth/register` | No | `{email:"", ...}` | `400 Bad Request` | Validation error map with `email` | None | `Register - Missing Email` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| AUTH-013 | Register — missing password | `POST` | `/api/auth/register` | No | `{password:"", ...}` | `400 Bad Request` | Validation error map with `password` | None | `Register - Missing Password` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 02. Cinema Profile Management Tests (11 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| PROFILE-001 | Get cinema profile | `GET` | `/api/cinema/profile` | JWT | — | `200 OK` | Returns `{id, name, address, email}`; no `password` | Valid JWT | `Get Cinema Profile` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-002 | Update cinema profile (name, address) | `PUT` | `/api/cinema/profile` | JWT | `{name, address, email}` | `200 OK` | Updated `CinemaResponse`; no `password` | Valid JWT | `Update Cinema Profile` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-003 | Get profile — no JWT | `GET` | `/api/cinema/profile` | No | — | `401 Unauthorized` | `ApiErrorResponse`: `"Authentication required"` | None | `Get Profile - No Token` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-004 | Get profile — invalid JWT | `GET` | `/api/cinema/profile` | Invalid JWT | `Bearer invalid_token...` | `401 Unauthorized` | `ApiErrorResponse`: `"Invalid or expired JWT"` | None | `Get Profile - Invalid Token` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-005 | Update profile — missing name | `PUT` | `/api/cinema/profile` | JWT | `{name:"", ...}` | `400 Bad Request` | Validation error map with `name` | Valid JWT | `Update Profile - Missing Name` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-006 | Update profile — invalid email | `PUT` | `/api/cinema/profile` | JWT | `{email:"not-a-valid-email", ...}` | `400 Bad Request` | Validation error map with `email` | Valid JWT | `Update Profile - Invalid Email` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-007 | Update profile — update email | `PUT` | `/api/cinema/profile` | JWT | `{name, address, email: newEmail}` | `200 OK` | Email updated & lowercased; syncs `{{testEmail}}` | Valid JWT | `Update Profile - Update Email` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-008 | Update profile — no JWT | `PUT` | `/api/cinema/profile` | No | Valid JSON | `401 Unauthorized` | `ApiErrorResponse`: `"Authentication required"` | None | `Update Profile - No Token` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-009 | Update profile — invalid JWT | `PUT` | `/api/cinema/profile` | Invalid JWT | Valid JSON | `401 Unauthorized` | `ApiErrorResponse`: `"Invalid or expired JWT"` | None | `Update Profile - Invalid Token` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| PROFILE-010 | Update profile — duplicate email conflict | `PUT` | `/api/cinema/profile` | JWT | Email owned by 2nd cinema | `409 Conflict` | `"This email is already registered"` if 2nd account exists | 2nd cinema in DB | `Update Profile - Duplicate Email Conflict [REQUIRES MANUAL 2ND ACCOUNT]` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| PROFILE-011 | Update profile — missing email | `PUT` | `/api/cinema/profile` | JWT | `{name, address, email:""}` | `400 Bad Request` | Validation error map with `email` | Valid JWT | `Update Profile - Missing Email (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 03. Movie Management Tests (29 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| MOVIE-001 | Create movie | `POST` | `/api/movies` | JWT | `{title, description, durationMinutes}` | `201 Created` | Returns `MovieResponse` (`archived:false, archivedAt:null`); saves `movieId` | Valid JWT | `Create Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-002 | Get movie by ID | `GET` | `/api/movies/{{movieId}}` | JWT | Path `movieId` | `200 OK` | Returns `MovieResponse` including `posterUrl, archived, archivedAt` | `movieId` exists | `Get Movie by ID` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-003 | Get all movies | `GET` | `/api/movies` | JWT | — | `200 OK` | Array of `MovieResponse` | Valid JWT | `Get All Movies` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-004 | Update movie | `PUT` | `/api/movies/{{movieId}}` | JWT | `{title, description, durationMinutes:150}` | `200 OK` | Updated `MovieResponse`; triggers Kafka catalog refresh if showtimes exist | `movieId` exists | `Update Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-005 | Create movie — missing title | `POST` | `/api/movies` | JWT | `{title:"", durationMinutes:120}` | `400 Bad Request` | Validation error `title` | Valid JWT | `Create Movie - Missing Title` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-006 | Create movie — negative duration | `POST` | `/api/movies` | JWT | `{durationMinutes:-1}` | `400 Bad Request` | Validation error `durationMinutes` | Valid JWT | `Create Movie - Negative Duration` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-007 | Create movie — zero duration | `POST` | `/api/movies` | JWT | `{durationMinutes:0}` | `400 Bad Request` | Validation error `durationMinutes` | Valid JWT | `Create Movie - Zero Duration` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-008 | Get movie — invalid ID | `GET` | `/api/movies/99999` | JWT | Path `99999` | `404 Not Found` | `"Movie not found with id: 99999"` | Valid JWT | `Get Movie - Invalid ID` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-009 | Create movie — no auth | `POST` | `/api/movies` | No | Valid JSON | `401 Unauthorized` | `"Authentication required"` | None | `Create Movie - No Auth` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-010 | Create movie — description > 500 chars | `POST` | `/api/movies` | JWT | 501-char `description` | `400 Bad Request` | Validation error `description` | Valid JWT | `Create Movie - Description Too Long` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-011 | List active movies (`?archived=false`) | `GET` | `/api/movies?archived=false` | JWT | Query `archived=false` | `200 OK` | All returned items have `archived=false` | Valid JWT | `Get Active Movies (?archived=false)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-012 | List archived movies (`?archived=true`) | `GET` | `/api/movies?archived=true` | JWT | Query `archived=true` | `200 OK` | All returned items have `archived=true` | Valid JWT | `Get Archived Movies (?archived=true)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-013 | Create disposable movie for archive/purge | `POST` | `/api/movies` | JWT | Valid `MovieRequest` | `201 Created` | Saves `{{disposableMovieId}}` | Valid JWT | `Create Disposable Movie for Archive and Purge` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-014 | Purge non-archived movie rejected | `POST` | `/api/movies/{{disposableMovieId}}/purge` | JWT | Path `disposableMovieId` | `409 Conflict` | `"Archive the movie first before permanently purging it"` | Movie not archived | `Purge Movie - Reject Non-Archived Movie (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-015 | Archive movie | `PATCH` | `/api/movies/{{disposableMovieId}}/archive` | JWT | `{"archived":true}` | `200 OK` | `archived=true`, `archivedAt!=null`; deactivates active showtimes | Movie exists | `Archive Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-016 | Restore (unarchive) movie | `PATCH` | `/api/movies/{{disposableMovieId}}/archive` | JWT | `{"archived":false}` | `200 OK` | `archived=false`, `archivedAt=null` | Movie exists | `Restore (Unarchive) Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-017 | Archive movie — missing `archived` field | `PATCH` | `/api/movies/{{disposableMovieId}}/archive` | JWT | `{}` | `400 Bad Request` | Validation error `archived` | Movie exists | `Archive Movie - Missing Archived Flag (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-018 | Archive movie — invalid ID | `PATCH` | `/api/movies/99999/archive` | JWT | `{"archived":true}` | `404 Not Found` | `"Movie not found with id: 99999"` | Valid JWT | `Archive Movie - Invalid Movie ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-019 | Purge movie — invalid ID | `POST` | `/api/movies/99999/purge` | JWT | Path `99999` | `404 Not Found` | `"Movie not found with id: 99999"` | Valid JWT | `Purge Movie - Invalid Movie ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-020 | Re-archive disposable movie for purge | `PATCH` | `/api/movies/{{disposableMovieId}}/archive` | JWT | `{"archived":true}` | `200 OK` | Sets `archived=true` | Movie exists | `Re-archive Disposable Movie for Purge [MUTATION]` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-021 | Purge archived eligible movie `[DESTRUCTIVE]` | `POST` | `/api/movies/{{disposableMovieId}}/purge` | JWT | Path `disposableMovieId` | `200 OK` | Returns `MoviePurgeResponse` (409 if active/unsettled showtimes) | Archived & eligible | `Purge Archived Movie [DESTRUCTIVE]` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-022 | Create disposable movie for delete | `POST` | `/api/movies` | JWT | Valid `MovieRequest` | `201 Created` | Saves `{{disposableDeleteMovieId}}` | Valid JWT | `Create Disposable Movie for Delete Test` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-023 | Delete movie without dependents `[DESTRUCTIVE]` | `DELETE` | `/api/movies/{{disposableDeleteMovieId}}` | JWT | Path `disposableDeleteMovieId` | `204 No Content` | Permanently deletes movie row | No poster or showtimes | `Delete Movie (No Dependents) [DESTRUCTIVE]` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-024 | Delete movie — invalid ID | `DELETE` | `/api/movies/99999` | JWT | Path `99999` | `404 Not Found` | `"Movie not found with id: 99999"` | Valid JWT | `Delete Movie - Invalid ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-025 | Update movie — invalid ID | `PUT` | `/api/movies/99999` | JWT | Valid movie JSON | `404 Not Found` | `"Movie not found with id: 99999"` | Valid JWT | `Update Movie - Invalid ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-026 | Update movie — no auth | `PUT` | `/api/movies/{{movieId}}` | No | Valid movie JSON | `401 Unauthorized` | `"Authentication required"` | None | `Update Movie - No Auth (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-027 | Get movies — invalid `archived` filter | `GET` | `/api/movies?archived=invalid` | JWT | Query `archived=invalid` | `400 Bad Request` | `"Invalid value for parameter 'archived'"` | Valid JWT | `Get Movies - Invalid Archived Filter (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-028 | Archive movie — no auth | `PATCH` | `/api/movies/{{movieId}}/archive` | No | `{"archived":true}` | `401 Unauthorized` | `"Authentication required"` | None | `Archive Movie - No Auth (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MOVIE-029 | Delete movie — no auth | `DELETE` | `/api/movies/{{movieId}}` | No | — | `401 Unauthorized` | `"Authentication required"` | None | `Delete Movie - No Auth (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 04. Movie Poster Management Tests (16 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| POSTER-001 | Upload poster | `POST` | `/api/movies/{{movieId}}/poster` | JWT | `form-data` `file` (`test_image/test.jpeg`) | `201 Created` | Returns `{movieId, contentType, posterUrl, sizeBytes}` | Movie exists, no poster, file selected | `Upload Poster` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| POSTER-002 | Get poster (public) | `GET` | `/api/movies/{{movieId}}/poster` | No (`permitAll`) | — | `200 OK` | Binary image bytes + image `Content-Type` | Poster uploaded | `Get Poster (Public)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-003 | Replace poster | `PUT` | `/api/movies/{{movieId}}/poster` | JWT | `form-data` `file` (`test_image/test2.jpeg`) | `200 OK` | Updated `MoviePosterResponse` | Poster exists, file selected | `Replace Poster` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| POSTER-004 | Upload poster — already exists | `POST` | `/api/movies/{{movieId}}/poster` | JWT | `form-data` `file` | `409 Conflict` | `"This movie already has a poster"` | Poster exists, file selected | `Upload Poster - Already Exists` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| POSTER-005 | Setup temp movie without poster | `POST` | `/api/movies` | JWT | Valid `MovieRequest` | `201 Created` | Saves `{{noPosterMovieId}}` synchronously | Valid JWT | `Create Temp Movie Without Poster (Setup)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-006 | Get poster — missing poster | `GET` | `/api/movies/{{noPosterMovieId}}/poster` | No (`permitAll`) | — | `404 Not Found` | `"Poster not found for movie id: ..."` | `noPosterMovieId` exists | `Get Poster - No Poster Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-007 | Delete poster | `DELETE` | `/api/movies/{{movieId}}/poster` | JWT | — | `204 No Content` | Poster row deleted; Kafka refresh requested | Poster exists | `Delete Poster` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-008 | Delete poster — already deleted | `DELETE` | `/api/movies/{{movieId}}/poster` | JWT | — | `404 Not Found` | `"Poster not found for movie id: ..."` | Poster deleted | `Delete Poster - Already Deleted` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-009 | Upload poster — invalid movie ID | `POST` | `/api/movies/99999/poster` | JWT | `form-data` `file` | `404 Not Found` | `"Movie not found with id: 99999"` | File selected | `Upload Poster - Invalid Movie ID` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| POSTER-010 | Upload poster — no auth | `POST` | `/api/movies/{{movieId}}/poster` | No | `form-data` `file` | `401 Unauthorized` | `"Authentication required"` | None | `Upload Poster - No Auth` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-011 | Upload poster — missing/empty file | `POST` | `/api/movies/{{movieId}}/poster` | JWT | Empty `file` part | `400 Bad Request` | Missing part / `"Please select a poster image"` | Movie exists | `Upload Poster - Missing File` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-012 | Upload poster — unsupported / invalid image | `POST` | `/api/movies/{{movieId}}/poster` | JWT | `.txt` / `.pdf` / invalid bytes | `400 Bad Request` | `"Invalid image. Only valid JPEG, PNG and WebP images are allowed."` | Non-image file attached | `Upload Poster - Unsupported or Invalid File [MANUAL FILE]` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| POSTER-013 | Upload poster — oversized file (>2MB) | `POST` | `/api/movies/{{movieId}}/poster` | JWT | Image > 2 MB | `400` or `413` | Rejected by `MoviePosterService` (2 MiB) or multipart filter | >2MB file attached | `Upload Poster - Oversized File (>2MB) [MANUAL FILE]` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| POSTER-014 | Replace poster — no auth | `PUT` | `/api/movies/{{movieId}}/poster` | No | `form-data` `file` | `401 Unauthorized` | `"Authentication required"` | None | `Replace Poster - No Auth` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-015 | Delete poster — no auth | `DELETE` | `/api/movies/{{movieId}}/poster` | No | — | `401 Unauthorized` | `"Authentication required"` | None | `Delete Poster - No Auth` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| POSTER-016 | Get poster — invalid movie ID | `GET` | `/api/movies/99999/poster` | No | Path `99999` | `404 Not Found` | `"Poster not found for movie id: 99999"` | None | `Get Poster - Invalid Movie ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 05. Showtime Management Tests (33 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| SHOWTIME-001 | Create showtime | `POST` | `/api/showtimes` | JWT | `{movieId, showDate:+30d, showTime:10:00, price:1500, totalSeats:100, seatsPerRow:10}` | `201 Created` | Returns `ShowtimeResponse` with `lifecycleStatus="UPCOMING"`, `bookable=true`; saves `showtimeId` | `movieId` active | `Create Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-002 | Get showtime by ID | `GET` | `/api/showtimes/{{showtimeId}}` | JWT | — | `200 OK` | `ShowtimeResponse` with `lifecycleStatus` & `bookable` | `showtimeId` exists | `Get Showtime by ID` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-003 | Get all showtimes | `GET` | `/api/showtimes` | JWT | — | `200 OK` | Chronologically sorted array of `ShowtimeResponse` | Valid JWT | `Get All Showtimes` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-004 | Filter showtimes by date | `GET` | `/api/showtimes?date={{testShowDate}}` | JWT | `date` ISO string | `200 OK` | Matching showtimes only | Showtime exists | `Filter Showtimes by Date` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-005 | Filter showtimes by movie | `GET` | `/api/showtimes?movieId={{movieId}}` | JWT | `movieId` | `200 OK` | Matching showtimes only | Showtime exists | `Filter Showtimes by Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-006 | Filter by date and movie | `GET` | `/api/showtimes?date=...&movieId=...` | JWT | `date` + `movieId` | `200 OK` | Matching showtimes only | Showtime exists | `Filter by Date and Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-007 | Update showtime (no bookings) | `PUT` | `/api/showtimes/{{showtimeId}}` | JWT | Updated `price=1800.00` | `200 OK` | Updated `ShowtimeResponse` (`lifecycleStatus="UPCOMING"`) | No committed bookings | `Update Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-008 | Create showtime — past date | `POST` | `/api/showtimes` | JWT | `showDate: 2020-01-01` | `400 Bad Request` | `"Showtime must be scheduled in the future"` | `movieId` exists | `Create Showtime - Past Date` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-009 | Create showtime — invalid movie ID | `POST` | `/api/showtimes` | JWT | `movieId: 99999` | `404 Not Found` | `"Movie not found with id: 99999"` | Valid JWT | `Create Showtime - Invalid Movie ID` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-010 | Create showtime — `seatsPerRow > totalSeats` | `POST` | `/api/showtimes` | JWT | `totalSeats:5, seatsPerRow:10` | `400 Bad Request` | `"Seats per row cannot exceed total seats"` | `movieId` exists | `Create Showtime - Seats Per Row > Total` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-011 | Create showtime — zero price | `POST` | `/api/showtimes` | JWT | `price: 0` | `400 Bad Request` | Validation error `price` | `movieId` exists | `Create Showtime - Zero Price` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-012 | Create showtime — negative totalSeats | `POST` | `/api/showtimes` | JWT | `totalSeats: -1` | `400 Bad Request` | Validation error `totalSeats` | `movieId` exists | `Create Showtime - Negative Total Seats` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-013 | Create showtime — missing fields | `POST` | `/api/showtimes` | JWT | `{}` | `400 Bad Request` | Field validation error map | Valid JWT | `Create Showtime - Missing Fields` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-014 | Create overlapping showtime (single hall) | `POST` | `/api/showtimes` | JWT | Same `showDate` & `showTime` | `409 Conflict` | `"Showtime overlaps with existing showtime ID: ..."` | `showtimeId` exists | `Create Overlapping Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-015 | Filter showtimes — non-positive `movieId` | `GET` | `/api/showtimes?movieId=-1` | JWT | `movieId=-1` | `400 Bad Request` | `"Movie ID must be positive"` | Valid JWT | `Get Showtimes - Invalid Movie ID Filter` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-016 | Get showtime — invalid ID | `GET` | `/api/showtimes/99999` | JWT | Path `99999` | `404 Not Found` | `"Showtime not found with id: 99999"` | Valid JWT | `Get Showtime - Invalid ID` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-017 | Correct ticket price (`PATCH /price`) | `PATCH` | `/api/showtimes/{{showtimeId}}/price` | JWT | `{"price":1950.00}` | `200 OK` | Price updated to `1950.00`; existing bookings unaffected | Future showtime | `Update Showtime Ticket Price (PATCH)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-018 | Patch price — zero/negative price | `PATCH` | `/api/showtimes/{{showtimeId}}/price` | JWT | `{"price":0.00}` | `400 Bad Request` | Validation error `price` | Valid JWT | `Update Showtime Price - Zero or Negative (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-019 | Patch price — invalid showtime ID | `PATCH` | `/api/showtimes/99999/price` | JWT | `{"price":1500.00}` | `404 Not Found` | `"Showtime not found with id: 99999"` | Valid JWT | `Update Showtime Price - Invalid Showtime ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-020 | Create showtime — invalid date/time | `POST` | `/api/showtimes` | JWT | `showDate:"2026/99/99"` | `400 Bad Request` | `HttpMessageNotReadableException` JSON error | Valid JWT | `Create Showtime - Invalid Date/Time Format (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-021 | Create showtime — zero seatsPerRow | `POST` | `/api/showtimes` | JWT | `seatsPerRow: 0` | `400 Bad Request` | Validation error `seatsPerRow` | Valid JWT | `Create Showtime - Zero Seats Per Row (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-022 | Create showtime — malformed JSON body | `POST` | `/api/showtimes` | JWT | `{invalid_json` | `400 Bad Request` | `HttpMessageNotReadableException` | Valid JWT | `Create Showtime - Malformed Request Body (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-023 | Delete upcoming showtime rejected | `DELETE` | `/api/showtimes/{{showtimeId}}` | JWT | Path `showtimeId` | `409 Conflict` | `"Cannot permanently delete upcoming or in-progress showtime ID: ..."` | Showtime is UPCOMING | `Delete Showtime - Reject Upcoming Showtime (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-024 | Delete completed eligible showtime `[DESTRUCTIVE]` | `DELETE` | `/api/showtimes/{{completedShowtimeId}}` | JWT | Path `completedShowtimeId` | `204 No Content` | Deletes completed showtime & archives history | `COMPLETED` & no `CONFIRMED` bookings | `Delete Eligible Completed Showtime [DESTRUCTIVE - MANUAL]` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| SHOWTIME-025 | Create temp movie for archived showtime test | `POST` | `/api/movies` | JWT | `{title, description, durationMinutes:100}` | `201 Created` | Saves `archivedShowtimeMovieId` | Valid JWT | `Create Temp Movie for Archived Showtime Test` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-026 | Archive temp movie | `PATCH` | `/api/movies/{{archivedShowtimeMovieId}}/archive` | JWT | `{"archived":true}` | `200 OK` | Temp movie marked `archived=true` | `archivedShowtimeMovieId` set | `Archive Temp Movie for Showtime Test` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-027 | Create showtime — reject archived movie | `POST` | `/api/showtimes` | JWT | `{movieId:{{archivedShowtimeMovieId}}, ...}` | `409 Conflict` | Rejects scheduling archived movie (`"archived movie"`) | Movie archived | `Create Showtime - Reject Archived Movie (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-028 | Cleanup temp archived movie | `DELETE` | `/api/movies/{{archivedShowtimeMovieId}}` | JWT | Path `archivedShowtimeMovieId` | `204 No Content` | Deletes temp archived movie cleanly | Temp movie unused | `Cleanup Temp Archived Movie` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-029 | Update showtime — invalid ID | `PUT` | `/api/showtimes/99999` | JWT | Valid showtime JSON | `404 Not Found` | `"Showtime not found with id: 99999"` | Valid JWT | `Update Showtime - Invalid ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-030 | Patch price — missing price | `PATCH` | `/api/showtimes/{{showtimeId}}/price` | JWT | `{}` | `400 Bad Request` | Validation error for `price` field | Valid JWT | `Update Showtime Price - Missing Price (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-031 | Patch price — no auth | `PATCH` | `/api/showtimes/{{showtimeId}}/price` | No | `{"price":1750.00}` | `401 Unauthorized` | `"Authentication required"` | None | `Update Showtime Price - No Auth (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-032 | Delete showtime — invalid ID | `DELETE` | `/api/showtimes/99999` | JWT | Path `99999` | `404 Not Found` | `"Showtime not found with id: 99999"` | Valid JWT | `Delete Showtime - Invalid ID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SHOWTIME-033 | Delete showtime — no auth | `DELETE` | `/api/showtimes/{{showtimeId}}` | No | Path `showtimeId` | `401 Unauthorized` | `"Authentication required"` | None | `Delete Showtime - No Auth (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 06. Showtime Seat Availability Tests (3 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| SEAT-001 | Get seat availability | `GET` | `/api/showtimes/{{showtimeId}}/seats` | JWT | — | `200 OK` | `ShowtimeSeatAvailabilityResponse` including `lifecycleStatus` & `bookable` | `showtimeId` exists | `Get Seat Availability` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SEAT-002 | Verify initial empty availability | `GET` | `/api/showtimes/{{showtimeId}}/seats` | JWT | — | `200 OK` | `reservedSeats=[]`, `availableSeats==totalSeats`, `lifecycleStatus="UPCOMING"`, `bookable=true` | No reservations yet | `Verify Initial Availability` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SEAT-003 | Get seats — invalid showtime ID | `GET` | `/api/showtimes/99999/seats` | JWT | — | `404 Not Found` | `"Showtime not found with id: 99999"` | Valid JWT | `Get Seats - Invalid Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 07. Reservation Testing — Dev Profile (23 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| RESERVATION-001 | Create 2nd showtime for reservations | `POST` | `/api/showtimes` | JWT | `+31d`, `14:00`, `price:1500` | `201 Created` | Saves `{{reservationShowtimeId}}` (`UPCOMING`, `bookable=true`) | `movieId` active | `Create Second Test Showtime for Reservations` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| RESERVATION-002 | Confirm valid reservation | `POST` | `/api/dev/reservations` | JWT | UUID, seats `[1, 2]` | `200 OK` | `{status:"CONFIRMED", reason:null}`; saves `confirmedReservationId` | `dev` profile | `Confirm Valid Reservation` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-003 | Check seats after reservation | `GET` | `/api/showtimes/{{reservationShowtimeId}}/seats` | JWT | — | `200 OK` | `reservedSeats` includes `1, 2`; `availableSeats = totalSeats - 2` | RESERVATION-002 | `Check Seats After Reservation` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| RESERVATION-004 | Reject already-reserved seats | `POST` | `/api/dev/reservations` | JWT | New UUID, seats `[1, 2]` | `200 OK` | `{status:"REJECTED", reason:"Seat 1 is already reserved"}`; saves `duplicateSeatReservationId` | `dev` profile | `Reject Duplicate Seats` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-005 | Verify available seats unchanged | `GET` | `/api/showtimes/{{reservationShowtimeId}}/seats` | JWT | — | `200 OK` | `availableSeats` unchanged after rejection | RESERVATION-004 | `Verify Available Seats Not Decreased Again` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| RESERVATION-006 | Idempotent resend of confirmed UUID | `POST` | `/api/dev/reservations` | JWT | Same `confirmedReservationId` | `200 OK` | Returns `{status:"CONFIRMED"}` without double booking | `dev` profile | `Resend Original Reservation ID (Idempotent)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-007 | Reject duplicate seats in same request | `POST` | `/api/dev/reservations` | JWT | `seatNumbers: [3, 3]` | `200 OK` | `{status:"REJECTED", reason:"Reservation contains duplicate seat numbers"}` | `dev` profile | `Reject Duplicate Seat Numbers in Request` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-008 | Reject seat exceeding capacity | `POST` | `/api/dev/reservations` | JWT | `seatNumbers: [999]` | `200 OK` | `{status:"REJECTED", reason:"Invalid seat number: 999"}` | `dev` profile | `Reject Invalid Seat Number` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-009 | Reject blank `customerName` | `POST` | `/api/dev/reservations` | JWT | `customerName: ""` | `400 Bad Request` | Validation error `customerName` | `dev` profile | `Reject Missing Customer Name` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-010 | Reject invalid UUID format | `POST` | `/api/dev/reservations` | JWT | `reservationId: "not-a-valid-uuid"` | `400 Bad Request` | Validation error `reservationId` | `dev` profile | `Reject Invalid Reservation ID Format` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-011 | Reject non-existent showtimeId | `POST` | `/api/dev/reservations` | JWT | `showtimeId: 99999` | `404 Not Found` | `"Showtime not found with id: 99999"` | `dev` profile | `Reject Invalid Showtime ID` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-012 | Reject stale `expectedPrice` | `POST` | `/api/dev/reservations` | JWT | `seatNumbers:[4], expectedPrice:999.00` | `200 OK` | `{status:"REJECTED", reason:"Ticket price has changed..."}` | `dev` profile | `Reject Stale Expected Price (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-013 | Confirm reservation for customer cancel | `POST` | `/api/dev/reservations` | JWT | `customerId:1, seatNumbers:[5,6]` | `200 OK` | `{status:"CONFIRMED"}`; saves `cancellableReservationId` | `dev` profile | `Confirm Second Reservation for Customer Cancel Test (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-014 | Customer cancel — wrong `customerId` | `POST` | `/api/dev/reservations/{{cancellableReservationId}}/cancel` | JWT | `{customerId:999}` | `200 OK` | `{action:"CANCEL", outcome:"REJECTED", status:"CONFIRMED"}` | `dev` profile | `Customer Cancel Reservation - Wrong Customer ID (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-015 | Customer cancel — missing `customerId` | `POST` | `/api/dev/reservations/{{cancellableReservationId}}/cancel` | JWT | `{reason:"..."}` | `400 Bad Request` | `"Customer ID is required for customer cancellation"` | `dev` profile | `Customer Cancel Reservation - Missing Customer ID (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-016 | Customer cancel — valid `[MUTATION]` | `POST` | `/api/dev/reservations/{{cancellableReservationId}}/cancel` | JWT | `{customerId:1, reason:"..."}` | `200 OK` | `{action:"CANCEL", outcome:"ACCEPTED", status:"CANCELLED", releasedSeats:[5,6]}` | `dev` profile | `Customer Cancel Reservation - Valid [MUTATION] (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-017 | Customer cancel — idempotent repeat | `POST` | `/api/dev/reservations/{{cancellableReservationId}}/cancel` | JWT | `{customerId:1}` | `200 OK` | `{outcome:"ACCEPTED", status:"CANCELLED"}` | `dev` profile | `Customer Cancel Reservation - Idempotent Repeat (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-018 | Verify cancelled seats released | `GET` | `/api/showtimes/{{reservationShowtimeId}}/seats` | JWT | — | `200 OK` | `reservedSeats` excludes `5,6`, retains `1,2` | RESERVATION-016 | `Verify Cancelled Seats Released in Availability` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| RESERVATION-019 | Patch price on booked showtime | `PATCH` | `/api/showtimes/{{reservationShowtimeId}}/price` | JWT | `{"price":2000.00}` | `200 OK` | Price updates to `2000.00`; old reservation amounts unchanged | Upcoming showtime | `Update Booked Showtime Price via PATCH (Allowed)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| RESERVATION-020 | Reject price change via `PUT` when booked | `PUT` | `/api/showtimes/{{reservationShowtimeId}}` | JWT | Full body with `price:2100.00` | `409 Conflict` | `"Cannot change movie, date, time, price or row layout after tickets have been confirmed"` | Committed reservations exist | `Reject Price Change via PUT on Booked Showtime (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| RESERVATION-021 | Customer cancel — non-existent UUID | `POST` | `/api/dev/reservations/00000000-0000-0000-0000-000000000001/cancel` | JWT | `{customerId:1, reason:"..."}` | `200 OK` | Cleanly rejected (`"Reservation not found yet"`) without saving fake row | `dev` profile | `Customer Cancel Reservation - Non-Existent UUID (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-022 | Customer cancel — invalid UUID format | `POST` | `/api/dev/reservations/not-a-valid-uuid/cancel` | JWT | `{customerId:1, reason:"..."}` | `400 Bad Request` | `"Reservation ID must be a valid UUID string"` | `dev` profile | `Customer Cancel Reservation - Invalid UUID Format (400) (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| RESERVATION-023 | Increase total seats via `PUT` when booked | `PUT` | `/api/showtimes/{{reservationShowtimeId}}` | JWT | Same locked fields, `totalSeats:110` | `200 OK` | Total seats increases to `110` while keeping locked fields intact | Committed reservations exist | `Update Booked Showtime - Increase Total Seats (Allowed)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 08. Showtime Status Toggle Tests (5 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| STATUS-001 | Deactivate showtime | `PATCH` | `/api/showtimes/{{reservationShowtimeId}}/status` | JWT | `{"active":false}` | `200 OK` | `active=false`, `bookable=false` | `reservationShowtimeId` exists | `Deactivate Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| STATUS-002 | Reject booking on inactive showtime | `POST` | `/api/dev/reservations` | JWT | `seatNumbers:[10]` | `200 OK` | `{status:"REJECTED", reason:"Showtime is not accepting reservations"}` | `dev` profile & inactive | `Reject Booking on Inactive Showtime` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| STATUS-003 | Reactivate future showtime | `PATCH` | `/api/showtimes/{{reservationShowtimeId}}/status` | JWT | `{"active":true}` | `200 OK` | `active=true`, `bookable=true`, `lifecycleStatus="UPCOMING"` | Future & movie unarchived | `Reactivate Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| STATUS-004 | Toggle status — missing `active` | `PATCH` | `/api/showtimes/{{reservationShowtimeId}}/status` | JWT | `{}` | `400 Bad Request` | Validation error `active` | Valid JWT | `Status Toggle - Missing Active Field` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| STATUS-005 | Toggle status — invalid showtime ID | `PATCH` | `/api/showtimes/99999/status` | JWT | `{"active":false}` | `404 Not Found` | `"Showtime not found with id: 99999"` | Valid JWT | `Status Toggle - Invalid Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 09. Catalog Development-Only Tests (8 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| CATALOG-001 | Publish manual 15-field snapshot | `POST` | `/api/dev/catalog/publish` | JWT | 15-field approved catalog JSON (with `durationMinutes`) | `200 OK` | `{result:"PUBLISHED", showtimeId, topic:"cinema.catalog"}` | `dev` profile, Kafka up | `Publish Catalog Snapshot` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| CATALOG-002 | Publish snapshot — missing `showtimeId` | `POST` | `/api/dev/catalog/publish` | JWT | `{cinemaName, movieTitle}` | `400 Bad Request` | `"Catalog snapshot must contain a numeric showtimeId"` | `dev` profile | `Publish Catalog - Missing Showtime ID` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| CATALOG-003 | Publish snapshot — non-numeric `showtimeId` | `POST` | `/api/dev/catalog/publish` | JWT | `{showtimeId:"abc"}` | `400 Bad Request` | `"Catalog snapshot must contain a numeric showtimeId"` | `dev` profile | `Publish Catalog - Invalid Showtime ID` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| CATALOG-004 | Publish live DB snapshot | `POST` | `/api/dev/catalog/publish-live/{{showtimeId}}` | JWT | Path `showtimeId` | `200 OK` | Builds 15-field snapshot from PostgreSQL and publishes to `cinema.catalog` | `dev` profile, `CINEMA_PROFILE_ID`, Kafka up | `Publish Live Catalog Snapshot from DB (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| CATALOG-005 | Publish live — non-existent showtime | `POST` | `/api/dev/catalog/publish-live/99999` | JWT | Path `99999` | `404 Not Found` | `"Showtime not found: 99999"` | `dev` profile | `Publish Live Catalog - Non-existent Showtime (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| CATALOG-006 | Publish live — no auth | `POST` | `/api/dev/catalog/publish-live/{{showtimeId}}` | No | — | `401 Unauthorized` | `"Authentication required"` | `dev` profile | `Publish Live Catalog - No Auth (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| CATALOG-007 | Publish snapshot — negative `showtimeId` | `POST` | `/api/dev/catalog/publish` | JWT | `{showtimeId:-1, cinemaName}` | `400 Bad Request` | `"Showtime ID must be positive"` | `dev` profile | `Publish Catalog - Negative Showtime ID (400)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| CATALOG-008 | Publish snapshot — no auth | `POST` | `/api/dev/catalog/publish` | No | `{showtimeId:{{showtimeId}}, cinemaName}` | `401 Unauthorized` | `"Authentication required"` | `dev` profile | `Publish Catalog - No Auth (401)` | `DEV ONLY` · `NOT LIVE VERIFIED` |

---

## 10. Negative & Security Tests (7 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| SECURITY-001 | Protected route without token | `GET` | `/api/movies` | No | — | `401 Unauthorized` | `"Authentication required"` | None | `Access Protected Endpoint Without Token` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SECURITY-002 | Protected route with invalid JWT | `GET` | `/api/movies` | Invalid JWT | `Bearer invalid_token...` | `401 Unauthorized` | `"Invalid or expired JWT"` | None | `Access Protected Endpoint With Invalid Token` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SECURITY-003 | Malformed JSON body | `POST` | `/api/movies` | JWT | `{{{` | `400 Bad Request` | `HttpMessageNotReadableException` | Valid JWT | `Send Invalid JSON` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SECURITY-004 | Empty/missing request body | `POST` | `/api/movies` | JWT | empty body | `400 Bad Request` | `HttpMessageNotReadableException` | Valid JWT | `Send Missing Request Body` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SECURITY-005 | Unsupported HTTP method | `DELETE` | `/api/cinema/profile` | JWT | — | `405` (or `401`) | Method Not Allowed | Valid JWT | `Send Wrong HTTP Method` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SECURITY-006 | Non-existent endpoint | `GET` | `/api/nonexistent` | JWT | — | `404` (or `401`) | No static resource / endpoint | Valid JWT | `Access Non-existent Endpoint` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| SECURITY-007 | Delete movie referenced by showtimes | `DELETE` | `/api/movies/{{movieId}}` | JWT | Path `movieId` | `409 Conflict` | `DataIntegrityViolationException` FK constraint | Showtimes exist for `movieId` | `Delete Movie - Has Showtimes (FK Conflict 409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 11. Manager AI Chatbot Tests (20 Requests)

> **Gateway Architecture:** Calls `POST /api/chatbot/message` on Spring Boot (`8082`) with JWT. Spring Boot validates input & enforces **10 requests / 60s** per `cinemaId`, then forwards read-only context + private `X-Cine-Chat-Key` to localhost n8n (`5678`).  
> **Note:** Positive tests (`CHATBOT-001`..`CHATBOT-011`) require live n8n + LLM and assert only stable schema (`reply`, `intent`, `actionId`), never exact AI wording. Running >10 valid requests within 60s triggers `429`.

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| CHATBOT-001 | Simple manager message | `POST` | `/api/chatbot/message` | JWT | `{message:"Hello...", history:[]}` | `200 OK` | `ChatReply {reply, intent, actionId}` | n8n running (port 5678) | `01. Chatbot - Simple Manager Message` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-002 | Ask cinema profile info | `POST` | `/api/chatbot/message` | JWT | Cinema profile prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `02. Chatbot - Ask Cinema Profile Info` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-003 | Ask upcoming movies | `POST` | `/api/chatbot/message` | JWT | Catalog movies prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `03. Chatbot - Ask Upcoming Movies` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-004 | Ask tomorrow's showtimes | `POST` | `/api/chatbot/message` | JWT | Tomorrow showtimes prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `04. Chatbot - Ask Tomorrow Showtimes` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-005 | Ask ticket prices | `POST` | `/api/chatbot/message` | JWT | Ticket prices prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `05. Chatbot - Ask Ticket Prices` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-006 | Ask available seats | `POST` | `/api/chatbot/message` | JWT | Seat availability prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `06. Chatbot - Ask Available Seats` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-007 | Ask reservation statistics | `POST` | `/api/chatbot/message` | JWT | Statistics summary prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `07. Chatbot - Ask Reservation Statistics` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-008 | Ask confirmed/paid/cancelled counts | `POST` | `/api/chatbot/message` | JWT | Status breakdown prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `08. Chatbot - Ask Confirmed Paid Cancelled Counts` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-009 | Ask cancellation business rules | `POST` | `/api/chatbot/message` | JWT | Cancellation rules prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `09. Chatbot - Ask Cancellation Business Rules` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-010 | Ask question in Sinhala | `POST` | `/api/chatbot/message` | JWT | Sinhala prompt | `200 OK` | Valid `ChatReply` schema | n8n running | `10. Chatbot - Ask Question in Sinhala` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-011 | Valid multi-turn conversation history | `POST` | `/api/chatbot/message` | JWT | `history` with `user` & `assistant` turns | `200 OK` | Valid `ChatReply` schema | n8n running, within rate limit | `11. Chatbot - Valid Multi-Turn Conversation History` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| CHATBOT-012 | Missing `message` | `POST` | `/api/chatbot/message` | JWT | `{"history":[]}` | `400 Bad Request` | `"Message must contain 1 to 300 characters"` | Valid JWT (no n8n needed) | `12. Chatbot - Missing Message (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-013 | Empty/blank `message` | `POST` | `/api/chatbot/message` | JWT | `{"message":"   "}` | `400 Bad Request` | `"Message must contain 1 to 300 characters"` | Valid JWT | `13. Chatbot - Empty / Blank Message (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-014 | Message > 300 characters | `POST` | `/api/chatbot/message` | JWT | 301-char `message` | `400 Bad Request` | `"Message must contain 1 to 300 characters"` | Valid JWT | `14. Chatbot - Message Longer Than 300 Characters (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-015 | Invalid history role (`system`) | `POST` | `/api/chatbot/message` | JWT | `history[0].role="system"` | `400 Bad Request` | `"Invalid chat history role"` | Valid JWT | `15. Chatbot - Invalid History Role (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-016 | History > 8 turns | `POST` | `/api/chatbot/message` | JWT | 9-turn `history` array | `400 Bad Request` | `"Chat history cannot exceed 8 messages"` | Valid JWT | `16. Chatbot - History Exceeds Max 8 Messages (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-017 | Invalid history content (>1000 chars) | `POST` | `/api/chatbot/message` | JWT | 1001-char `history[0].content` | `400 Bad Request` | `"Invalid chat history content"` | Valid JWT | `17. Chatbot - Invalid History Content (Blank / >1000 Chars) (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-018 | Chatbot without JWT | `POST` | `/api/chatbot/message` | No | Valid body | `401 Unauthorized` | `"Authentication required"` | None | `18. Chatbot - No JWT (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-019 | Chatbot with invalid JWT | `POST` | `/api/chatbot/message` | Invalid JWT | Valid body | `401 Unauthorized` | `"Invalid or expired JWT"` | None | `19. Chatbot - Invalid JWT (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| CHATBOT-020 | Rate limit exceeded (>10/60s) | `POST` | `/api/chatbot/message` | JWT | 11th valid request in 60s | `429 Too Many Requests` | `"AI request limit reached. Please try again shortly."` | Run >10 valid reqs in 60s manually | `20. Chatbot - Rate Limit Exceeded 429 [MANUAL ONLY - DO NOT RUN IN DEFAULT RUN]` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |

---

## 12. Manager Reservation Management Tests (26 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| MGR-RES-001 | List all reservations | `GET` | `/api/reservations` | JWT | — | `200 OK` | Array of `ManagerReservationResponse` newest-first | Valid JWT | `01. List All Reservations` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-002 | Filter by `status=CONFIRMED` | `GET` | `/api/reservations?status=CONFIRMED` | JWT | Query `status=CONFIRMED` | `200 OK` | Only `CONFIRMED` items returned | Valid JWT | `02. Filter Reservations by Status (CONFIRMED)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-003 | Filter by `showtimeId` | `GET` | `/api/reservations?showtimeId={{reservationShowtimeId}}` | JWT | Query `showtimeId` | `200 OK` | Only items for target showtime | `reservationShowtimeId` set | `03. Filter Reservations by Showtime` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-004 | Filter by `showtimeId` & `status` | `GET` | `/api/reservations?showtimeId=...&status=CONFIRMED` | JWT | Both query params | `200 OK` | Matching items only | `reservationShowtimeId` set | `04. Filter Reservations by Showtime and Status` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-005 | Filter by unsupported `status=PENDING` | `GET` | `/api/reservations?status=PENDING` | JWT | `status=PENDING` | `400 Bad Request` | `PENDING` is Fan-only; Cinema enum rejects via type mismatch | Valid JWT | `05. Filter Reservations - Unsupported Status PENDING (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-006 | Filter by non-positive `showtimeId` | `GET` | `/api/reservations?showtimeId=-1` | JWT | `showtimeId=-1` | `400 Bad Request` | `"Showtime ID must be positive"` | Valid JWT | `06. Filter Reservations - Non-Positive Showtime ID (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-007 | Get reservation by UUID (verifies price preserved) | `GET` | `/api/reservations/{{confirmedReservationId}}` | JWT | Valid UUID | `200 OK` | `totalAmount` remains `3000.00` even after showtime price changed to `2000.00` | `confirmedReservationId` from Folder 07 | `07. Get Reservation by UUID (Verifies Original Price Preserved)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-008 | Get reservation — invalid UUID format | `GET` | `/api/reservations/not-a-valid-uuid` | JWT | Invalid UUID | `400 Bad Request` | `"Reservation ID must be a valid UUID string"` | Valid JWT | `08. Get Reservation - Invalid UUID Format (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-009 | Get reservation — non-existent UUID | `GET` | `/api/reservations/00000000-0000-0000-0000-000000000000` | JWT | Missing UUID | `404 Not Found` | `"Reservation not found with id: ..."` | Valid JWT | `09. Get Reservation - Non-Existent UUID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-010 | Setup disposable booking for manager cancel | `POST` | `/api/dev/reservations` | JWT | Seats `[7, 8]` | `200 OK` | `{status:"CONFIRMED"}`; saves `managerCancelReservationId` | `dev` profile | `10. Setup Disposable Reservation for Manager Cancel (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| MGR-RES-011 | Cancel unpaid reservation by manager `[MUTATION]` | `POST` | `/api/reservations/{{managerCancelReservationId}}/cancel` | JWT | `{reason:"..."}` | `200 OK` | `status="CANCELLED"`, `cancelledAt!=null`, `seatNumbers=[7,8]` from history | `managerCancelReservationId` CONFIRMED | `11. Cancel Unpaid Reservation by Manager [MUTATION]` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-012 | Cancel reservation — idempotent repeat | `POST` | `/api/reservations/{{managerCancelReservationId}}/cancel` | JWT | `{reason:"..."}` | `200 OK` | Returns `status="CANCELLED"` idempotently | Already `CANCELLED` | `12. Cancel Reservation - Idempotent Repeat` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-013 | Read cancelled reservation state | `GET` | `/api/reservations/{{managerCancelReservationId}}` | JWT | Valid UUID | `200 OK` | `status="CANCELLED"`, `cancelledAt!=null`, `seatNumbers=[7,8]` | Already `CANCELLED` | `13. Read Cancelled Reservation State` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-014 | Reject mark paid on `CANCELLED` reservation | `PUT` | `/api/reservations/{{managerCancelReservationId}}/paid` | JWT | — | `409 Conflict` | `"Cancelled reservations cannot be marked as paid"` | Status `CANCELLED` | `14. Reject Mark Paid on CANCELLED Reservation (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-015 | Mark `CONFIRMED` reservation as `PAID` `[MUTATION]` | `PUT` | `/api/reservations/{{confirmedReservationId}}/paid` | JWT | — | `200 OK` | `status="PAID"` | `confirmedReservationId` CONFIRMED | `15. Mark CONFIRMED Reservation as PAID [MUTATION]` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-016 | Mark `PAID` reservation — idempotent repeat | `PUT` | `/api/reservations/{{confirmedReservationId}}/paid` | JWT | — | `200 OK` | `status="PAID"` idempotently | Status `PAID` | `16. Mark PAID Reservation as PAID - Idempotent Repeat` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-017 | Reject cancel of `PAID` reservation | `POST` | `/api/reservations/{{confirmedReservationId}}/cancel` | JWT | `{reason:"..."}` | `409 Conflict` | `"Paid reservations cannot be cancelled without a refund workflow"` | Status `PAID` | `17. Reject Cancel of PAID Reservation (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-018 | Reject mark paid on `REJECTED` reservation | `PUT` | `/api/reservations/{{duplicateSeatReservationId}}/paid` | JWT | — | `409 Conflict` | `"Rejected reservations cannot be marked as paid"` | Status `REJECTED` | `18. Reject Mark Paid on REJECTED Reservation (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-019 | Reject cancel of `REJECTED` reservation | `POST` | `/api/reservations/{{duplicateSeatReservationId}}/cancel` | JWT | `{reason:"..."}` | `409 Conflict` | `"Rejected reservations cannot be cancelled"` | Status `REJECTED` | `19. Reject Cancel of REJECTED Reservation (409)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-020 | List archived reservation history | `GET` | `/api/reservations/archive` | JWT | — | `200 OK` | Array of `ReservationArchive` snapshots | Valid JWT | `20. List Archived Reservation History` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-021 | Reservations list — no JWT | `GET` | `/api/reservations` | No | — | `401 Unauthorized` | `"Authentication required"` | None | `21. Reservations - No JWT (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-022 | Reject customer cancel on `PAID` reservation | `POST` | `/api/dev/reservations/{{confirmedReservationId}}/cancel` | JWT | `{customerId:1, reason:"..."}` | `200 OK` | Rejected (`"Paid reservations cannot be cancelled"`) while preserving `PAID` | `dev` profile & PAID | `22. Reject Customer Cancel on PAID Reservation (DEV ONLY)` | `DEV ONLY` · `NOT LIVE VERIFIED` |
| MGR-RES-023 | Mark paid — invalid UUID format | `PUT` | `/api/reservations/not-a-valid-uuid/paid` | JWT | Invalid UUID | `400 Bad Request` | `"Reservation ID must be a valid UUID string"` | Valid JWT | `23. Mark Paid - Invalid UUID Format (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-024 | Mark paid — non-existent UUID | `PUT` | `/api/reservations/00000000-0000-0000-0000-000000000000/paid` | JWT | Missing UUID | `404 Not Found` | `"Reservation not found with id: ..."` | Valid JWT | `24. Mark Paid - Non-Existent UUID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-025 | Cancel reservation — invalid UUID format | `POST` | `/api/reservations/not-a-valid-uuid/cancel` | JWT | `{reason:"..."}` | `400 Bad Request` | `"Reservation ID must be a valid UUID string"` | Valid JWT | `25. Cancel Reservation - Invalid UUID Format (400)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| MGR-RES-026 | Cancel reservation — non-existent UUID | `POST` | `/api/reservations/00000000-0000-0000-0000-000000000000/cancel` | JWT | `{reason:"..."}` | `404 Not Found` | `"Reservation not found with id: ..."` | Valid JWT | `26. Cancel Reservation - Non-Existent UUID (404)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 13. Daily Report Automation Tests (3 Requests)

| ID | Test Case Name | Method | Endpoint | Auth | Request Input | Expected Status | Expected Behavior | Preconditions | Postman Request Name | Status |
|---|---|---|---|---|---|---|---|---|---|---|
| REPORT-001 | Get daily report (valid secret key) | `GET` | `/api/automation/daily-report` | `X-Cine-Report-Key` | Header `{{dailyReportKey}}` | `200 OK` | Returns `{cinemaName, reportDate, asOf, timezone:"Asia/Colombo", todayShowtimes, reservationStatistics}` | `CINE_REPORT_API_KEY` (>=32 chars) & `dailyReportKey` set | `01. Get Daily Report (Valid Secret Key)` | `IMPLEMENTED` · `REQUIRES MANUAL SETUP` · `NOT LIVE VERIFIED` |
| REPORT-002 | Get daily report — missing key | `GET` | `/api/automation/daily-report` | No | — | `401 Unauthorized` | `"Invalid report key"` | None | `02. Get Daily Report - Missing Secret Key (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |
| REPORT-003 | Get daily report — invalid key | `GET` | `/api/automation/daily-report` | Invalid key | Header `wrong-report-key-...` | `401 Unauthorized` | `"Invalid report key"` | None | `03. Get Daily Report - Invalid Secret Key (401)` | `IMPLEMENTED` · `NOT LIVE VERIFIED` |

---

## 📊 Summary Statistics

- **Total Implemented HTTP Endpoints Covered:** **34** across **10** controllers (+ 1 whitelisted `/api/hello` probe)
- **Total Postman Collection Requests:** **198**
- **Total Automated `pm.test()` Assertions:** **449**
- **Requests by Category:**
  - `IMPLEMENTED` (normal profile REST): **170** (includes **21** marked `REQUIRES MANUAL SETUP` such as poster files, 2nd account email conflict, completed showtime delete, `dailyReportKey` configuration, and manual chatbot n8n/rate-limit)
  - `DEV ONLY` (`@Profile("dev")` REST): **27**
  - `NOT IMPLEMENTED`: **1** (`GET /api/hello` — whitelisted in `SecurityConfig` with no controller)
- **Live Server Execution Status:** **0 live tests executed** (`NOT LIVE VERIFIED` per safety constraints)

---

## ℹ️ Non-REST Protocols (Native Postman & CLI Support)

| Protocol | Endpoint / Channel | Status | Where Documented & Imported |
|---|---|---|---|
| **Apache Kafka** | `cinema.catalog` (15-field `CatalogSnapshot`), `reservation.requests` (`CREATE` & `CANCEL`), `reservation.results`, `cine.connection-test` | `IMPLEMENTED` | Import [`Cine_Cinema_Kafka.asyncapi.yaml`](./Cine_Cinema_Kafka.asyncapi.yaml) into Postman **Specs -> Generate Collection** · [KAFKA_AND_GRPC_TESTING.md](./KAFKA_AND_GRPC_TESTING.md) |
| **gRPC** | `cinecinema.catalog.v1.CatalogService/ListShowtimes` on port `9090` (15-field `ShowtimeSnapshot`) | `IMPLEMENTED` | Import [`catalog.proto`](./catalog.proto) into Postman **New -> gRPC** (mirror of `backend/src/main/proto/catalog.proto`) · [KAFKA_AND_GRPC_TESTING.md](./KAFKA_AND_GRPC_TESTING.md) |
