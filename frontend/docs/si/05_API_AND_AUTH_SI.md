# 05 — API Map, JWT Authentication සහ ආරක්ෂාව (API & Auth Guide)

මෙම ලේඛනය **සැබෑ Java Controllers හා SecurityConfig** පදනම් කරගත් සම්පූර්ණ API යොමුවයි.

---

## 1. සම්පූර්ණ Verified API Map

| ක්‍රියාව | Verb & Path | Auth | Request Payload / Query | Success Response | Error Cases |
|---|---|---|---|---|---|
| **Login** | `POST /api/auth/login` | Public | `{ email, password }` | `200 OK` `{ accessToken, tokenType }` | `400` validation, `401` invalid credentials |
| **Register** *(Frontend + Backend)* | `POST /api/auth/register` | Public | `{ name, address?, email, password }` (`confirmPassword` නොයවයි) | `201 Created` `CinemaResponse` (JWT නැත -> `/login` යොමු වේ) | `400` validation, `409` email taken |
| **Get Profile** | `GET /api/cinema/profile` | JWT | — | `200 OK` `{ id, name, address, email }` | `401`, `404` |
| **Update Profile** | `PUT /api/cinema/profile` | JWT | `{ name, address?, email }` | `200 OK` `CinemaResponse` | `400`, `401`, `409` duplicate email |
| **List Movies** | `GET /api/movies` | JWT | — | `200 OK` `List<MovieResponse>` | `401` |
| **Create Movie** | `POST /api/movies` | JWT | `{ title, description?, durationMinutes }` | `201 Created` `MovieResponse` | `400`, `401` |
| **Update Movie** | `PUT /api/movies/{id}` | JWT | `{ title, description?, durationMinutes }` | `200 OK` `MovieResponse` | `400`, `401`, `404` |
| **Delete Movie** | `DELETE /api/movies/{id}` | JWT | — | `204 No Content` | `401`, `404`, `409` FK constraint |
| **Upload Poster** | `POST /api/movies/{movieId}/poster` | JWT | `multipart/form-data` part `file` | `201 Created` `MoviePosterResponse` | `400` invalid/large, `404`, `409` exists |
| **Replace Poster** | `PUT /api/movies/{movieId}/poster` | JWT | `multipart/form-data` part `file` | `200 OK` `MoviePosterResponse` | `400`, `404` |
| **Delete Poster** | `DELETE /api/movies/{movieId}/poster` | JWT | — | `204 No Content` | `401`, `404` |
| **Get Poster** | `GET /api/movies/{movieId}/poster` | **Public** | — | `200 OK` raw JPEG/PNG/WebP bytes | `404` |
| **List Showtimes** | `GET /api/showtimes` | JWT | `?date=YYYY-MM-DD&movieId=` | `200 OK` `List<ShowtimeResponse>` | `400` invalid params, `401` |
| **Create Showtime** | `POST /api/showtimes` | JWT | `{ movieId, showDate, showTime, price, totalSeats, seatsPerRow }` | `201 Created` `ShowtimeResponse` | `400` past/seating, `404`, `409` overlap |
| **Update Showtime** | `PUT /api/showtimes/{id}` | JWT | Same 6 fields | `200 OK` `ShowtimeResponse` | `400`, `404`, `409` overlap / booked lock |
| **Toggle Status** | `PATCH /api/showtimes/{id}/status` | JWT | `{ active: boolean }` | `200 OK` `ShowtimeResponse` | `400` past reactivation, `404` |
| **Seat Availability** | `GET /api/showtimes/{id}/seats` | JWT | — | `200 OK` `{ showtimeId, totalSeats, seatsPerRow, reservedSeats, availableSeats, active }` | `401`, `404` |
| **List Reservations** | `GET /api/reservations` | JWT | `?showtimeId=&status=` | `200 OK` `List<ManagerReservationResponse>` | `400`, `401` |
| **Reservation Detail** | `GET /api/reservations/{reservationId}` | JWT | UUID path | `200 OK` `ManagerReservationResponse` | `400` bad UUID, `401`, `404` |
| **Mark Paid** | `PUT /api/reservations/{reservationId}/paid` | JWT | Empty body | `200 OK` `ManagerReservationResponse` (idempotent if `PAID`) | `400` bad UUID, `401`, `404`, `409` if `REJECTED` |

*(Dev-only endpoints `@Profile("dev")`: `POST /api/dev/reservations`, `POST /api/dev/catalog/publish`, `POST /api/dev/catalog/publish-live/{showtimeId}` — React UI මඟින් කිසිවිටෙකත් කැඳවන්නේ නැත.)*

---

## 2. Frontend Request Lifecycle (JWT + Error Normalization)

```mermaid
sequenceDiagram
    participant UI as React Page
    participant App as App.jsx (guard)
    participant API as api.js (request)
    participant Vite as Vite Proxy (:5173)
    participant Sec as JwtAuthenticationFilter (:8082)
    participant Ctrl as Spring Controller

    UI->>App: Calls onSave / onPay / reload
    App->>API: request(path, { token, method, body })
    API->>Vite: fetch('/api/...', Authorization: Bearer <JWT>)
    Vite->>Sec: Forward HTTP request to :8082
    alt Invalid or expired JWT
        Sec-->>API: 401 JSON (ApiErrorResponse)
        API-->>App: throws ApiError(msg, 401)
        App->>App: disconnect() -> clears sessionStorage & redirects /login
    else Valid JWT
        Sec->>Ctrl: Sets SecurityContext (cinemaId, ROLE_CINEMA_MANAGER)
        Ctrl-->>API: 200/201/204 JSON (or 400 Map / 404 / 409)
        API-->>UI: Parsed JSON or throws ApiError with extracted message
    end
```

---

## 3. Vite Proxy vs CORS

- **Development හිදී:** React app එක `http://localhost:5173` හි ද, Spring Boot `http://localhost:8082` හි ද ධාවනය වේ. Browser එකේදී ports වෙනස් නම් CORS block වේ.
- නමුත් `frontend/vite.config.js` හි `/api` proxy එක නිසා browser එක request යවන්නේ `http://localhost:5173/api/...` වෙතය (Same-Origin!). Vite server එක එය `http://localhost:8082/api/...` වෙත forward කරයි. එබැවින් Spring Boot තුළ අනවශ්‍ය wildcard CORS (`*`) දැමීම අවශ්‍ය නොවේ.

---

## 4. ආරක්ෂක නීති, Route Protection සහ Error Recovery

1. **`sessionStorage` Token (`cine_token`):** Tab එක close කළ පසු ඉවත් වේ. JWT හෝ password කිසිවිටෙකත් `console.log()` හෝ API error boxes තුළ display නොකරයි.
2. **Public vs Protected Routing (`App.jsx`):**
   - Sign in වී නොමැති (`!isAuthenticated`) පරිශීලකයින්ට `/login` සහ `/register` පමණක් විවෘතය; `/` හෝ `/movies` වැනි ඕනෑම protected URL එකකදී `/login` වෙත redirect වේ.
   - Sign in වී සිටින manager කෙනෙක් `/login` හෝ `/register` වෙත ගියහොත් `/` (Dashboard) වෙත redirect වේ.
   - Backend `SecurityConfig` සෑම protected endpoint එකක්ම check කරන අතර multi-manager ගිණුම් `cinema` table එකේ සෑදුණද සියල්ලෝම Screen 01 හි පොදු catalog/bookings කළමනාකරණය කරති.
3. **Direct Live Integration & Retry (Fake Fallback නැත):**
   - Preview/Demo mode සම්පූර්ණයෙන්ම ඉවත් කර ඇත. API request එකක් fail වුවහොත් හෝ backend offline නම් ව්‍යාජ sample දත්ත නොපෙන්වා පැහැදිලි `api-error-panel` සහ **Retry** button එක පෙන්වයි.
4. **Validation Error Parsing:** Spring `GlobalExceptionHandler.handleValidationErrors` return කරන `{ fieldName: message }` map එක `api.js` හි `extractErrorDetails()` මඟින් කියවා පරිශීලකයාට පෙන්වයි.
