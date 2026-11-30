# Workflow 12 — Cinema Manager Registration & Single-Hall Multi-Manager Flow

## 1. සමස්ත ක්‍රියාවලිය (Overview)
මෙම workflow එකෙන් Cinema Manager කෙනෙක් `/register` පිටුව හරහා නව ගිණුමක් සාදාගන්නා ආකාරය, React Frontend සිට Spring Boot Backend, Spring Security, PostgreSQL `cinema` table, සහ `/login` වෙත ආපසු යාම දක්වා සම්පූර්ණ ගමන trace කරයි.

---

## 2. UI Navigation Flow (Diagram 1)

```mermaid
flowchart LR
    Guest["Unauthenticated Visitor"] -->|Opens / or /movies| RedirectLogin["Redirect to /login"]
    Guest -->|Opens /register| RegisterPage["/register (Register.jsx)"]
    RedirectLogin -->|Clicks Create manager account| RegisterPage
    RegisterPage -->|Clicks Sign in instead| LoginPage["/login (Login.jsx)"]
    RegisterPage -->|201 Created: email saved in router state| LoginPage
    LoginPage -->|POST /api/auth/login -> 200 JWT| Dashboard["/ Workspace (App.jsx)"]
    Dashboard -->|Authenticated user visits /login or /register| Dashboard
```

---

## 3. Full End-to-End Sequence Diagram (Diagram 2)

```mermaid
sequenceDiagram
    actor Manager
    participant Reg as Register.jsx
    participant API as api.js
    participant Sec as SecurityConfig (/api/auth/**)
    participant Ctrl as AuthController
    participant Svc as AuthService
    participant DB as PostgreSQL (cinema table)
    participant Login as Login.jsx

    Manager->>Reg: Fills name, address, email, password, confirmPassword
    Manager->>Reg: Clicks Create manager account
    Reg->>API: registerPayload(form) -> validates & drops confirmPassword
    API->>Sec: POST /api/auth/register {name, address, email, password}
    Note over Sec: Public route (permitAll) - no JWT required
    Sec->>Ctrl: Forward to AuthController.register(@Valid RegisterRequest)
    Ctrl->>Svc: register(request)
    Svc->>Svc: email.trim().toLowerCase(Locale.ROOT)
    Svc->>DB: SELECT existsByEmail(email)
    alt Email already exists
        DB-->>Svc: true
        Svc-->>Ctrl: throws ResponseStatusException(409)
        Ctrl-->>API: 409 {"message":"This email is already registered"}
        API-->>Reg: throws ApiError(409) -> inline alert
    else New unique email
        DB-->>Svc: false
        Svc->>Svc: BCryptPasswordEncoder.encode(password)
        Svc->>DB: INSERT INTO cinema (name, address, email, password_hash)
        DB-->>Svc: Saved Cinema entity (id)
        Svc-->>Ctrl: CinemaResponse {id, name, address, email}
        Ctrl-->>API: 201 Created (No JWT)
        API-->>Reg: created CinemaResponse
        Reg->>Login: navigate("/login", state: {registeredEmail})
        Login->>Manager: Shows Account created banner + prefilled email
    end
```

---

## 4. Client & Server Validation / Error Decision Flow (Diagram 3)

```mermaid
flowchart TD
    Submit["Manager submits /register"] --> BusyCheck{"working === true?"}
    BusyCheck -->|Yes| Ignore["Ignore duplicate click"]
    BusyCheck -->|No| ClientVal["api.js registerPayload(form)"]
    ClientVal -->|Invalid name/email/len or mismatch| InlineErr["Show inline error (no HTTP call)"]
    ClientVal -->|Valid JSON without confirmPassword| PostReq["POST /api/auth/register"]
    PostReq -->|Network error / server offline| NetErr["Show Unable to reach the server alert"]
    PostReq -->|400 Bean Validation| Server400["Display fieldErrors from GlobalExceptionHandler"]
    PostReq -->|409 Email exists| Server409["Show This email is already registered"]
    PostReq -->|201 Created| GoLogin["Navigate to /login with registeredEmail state"]
```

---

## 5. Single-Cinema & Shared Multi-Manager Architecture (Diagram 4)

```mermaid
flowchart TB
    subgraph Managers ["cinema table (Multiple Equal Manager Accounts)"]
        M1["Manager Row #1 (id=1, email=mgr1@cine.lk)"]
        M2["Manager Row #2 (id=2, email=mgr2@cine.lk)"]
    end

    subgraph SharedHall ["Shared Single Auditorium (Screen 01) — No cinema_id FK"]
        Movies["movie table + movie_image"]
        Showtimes["showtime table (non-overlapping Screen 01 slots)"]
        Reservations["reservation + reservation_seat tables"]
    end

    M1 -->|"JWT claims sub=1 -> edits catalog & payments"| SharedHall
    M2 -->|"JWT claims sub=2 -> edits same catalog & payments"| SharedHall
    M1 -.->|"GET/PUT /api/cinema/profile reads row id=1"| ProfileNote["Profile updates only logged-in cinema row"]
    CatalogSync["CatalogSnapshotService (app.catalog.cinema-profile-id)"] -.->|"gRPC/Kafka venue name comes from configured profile id"| SharedHall
```

---

## 6. ස්ථර 7 හරහා පියවරෙන් පියවර Trace (Verified Implementation)

1. **Manager Action (`Register.jsx`):**
   - Manager `/login` පිටුවේ ඇති **"Create manager account"** හෝ **"Register here"** link එක click කර `/register` වෙත පැමිණෙයි.
   - `name`, `address` (optional), `email`, `password`, `confirmPassword` ඇතුළත් කර submit කරයි.
2. **Client Validation & API Call (`src/lib/api.js`):**
   - `registerPayload(form)` මඟින් backend `RegisterRequest` limits (`name` 1–100, `address` <=200 or `null`, `email` valid regex <=100, `password` 8–100) සහ `password === confirmPassword` පරීක්ෂා කරයි.
   - `confirmPassword` ඉවත් කර `{ name, address, email, password }` පමණක් `POST /api/auth/register` වෙත යවයි.
3. **Security Layer (`SecurityConfig.java`):**
   - `/api/auth/**` `.permitAll()` ලෙස configure කර ඇති බැවින් `JwtAuthenticationFilter` මඟින් JWT token එකක් නොමැතිව මෙම request එකට අවසර ලැබේ.
4. **Controller & Service (`AuthController.java` -> `AuthService.java`):**
   - `@Valid @RequestBody RegisterRequest` මඟින් Spring Bean Validation ක්‍රියාත්මක වේ.
   - `AuthService.register()` email එක `trim().toLowerCase(Locale.ROOT)` කරයි; `cinemaRepository.existsByEmail(email)` true නම් HTTP `409 CONFLICT` (`"This email is already registered"`) throws කරයි.
   - `AuthService.java` තුළ තනි account සීමාව (`count() > 0`) comment out කර ඇති බැවින්, සිනමාහලට manager accounts කිහිපයක්ම සාදාගත හැක.
   - මුරපදය plain text ලෙස save නොකර `BCryptPasswordEncoder` (`passwordHash`) මඟින් hash කරයි.
5. **PostgreSQL (`schema.sql` -> `cinema` table):**
   - Columns: `id` (`BIGSERIAL PK`), `name`, `address`, `email` (`UNIQUE`), `password_hash`, `created_at`.
   - සැබෑ නම/ලිපිනය සහ login credentials එකම `cinema` table එකේ ගබඩා වේ.
6. **HTTP `201` Response (`CinemaResponse.java`):**
   - `{ "id": 2, "name": "...", "address": "...", "email": "..." }` JSON එක return කරයි. (`passwordHash` කිසිවිටෙක return නොවේ; JWT token එකක් මෙහි නොමැත.)
7. **Post-Registration Login (`Login.jsx` -> `POST /api/auth/login` -> `App.jsx`):**
   - Manager `/login` වෙත redirect වී නව email/password සමඟ sign in වූ විට `JwtService.generateToken(cinema.getId())` මඟින් 1-hour (`3600000 ms`) JWT token එක නිකුත් වේ.
   - `App.jsx` `sessionStorage.setItem('cine_token', token)` හි තබා protected API calls (`/api/movies`, `/api/showtimes`, `/api/reservations`, `/api/cinema/profile`) ආරම්භ කරයි.

---

## 7. Backend Compatibility & Architecture Note (වැදගත් සටහන)
- මෙම backend එක **Single-Cinema, Single-Hall (Screen 01)** මත ගොඩනගා ඇත:
  - `AuthService` නව manager row එකක් `cinema` table එකට එකතු කරන විට **අලුත් hall එකක් හෝ වෙනම movie/showtime workspace එකක් නොසෑදේ**.
  - **නිවැරදි Backend Behavior සටහන:** `GET /api/cinema/profile` සහ `PUT /api/cinema/profile` ක්‍රියා කරන්නේ logged-in `@AuthenticationPrincipal Long cinemaId` මතය. නමුත් Fan app වෙත යවන gRPC/Kafka catalog snapshots (`CatalogSnapshotService.java`) කියවන්නේ server config හි `app.catalog.cinema-profile-id` ID එකට අදාළ cinema row එකයි. එනම් සෑම manager කෙනෙක්ටම තම login email/name edit කළ හැකි වුවද, public catalog venue header එක `app.catalog.cinema-profile-id` මඟින් පාලනය වේ.

---

## 8. Password Security & Route Protection Summary
- **Client Password Security:** `confirmPassword` server වෙත නොයවයි; plaintext password `sessionStorage` හෝ `localStorage` හි save නොකරයි. Sign in වූ පසු `sessionStorage.cine_token` පමණක් තබයි.
- **Public vs Protected Routes (`App.jsx`):**
  - Public: `/login`, `/register` (logged-in manager කෙනෙක් මෙම routes වලට ගියහොත් `/` වෙත redirect වේ).
  - Protected: `/`, `/movies`, `/showtimes`, `/seats`, `/reservations`, `/profile` (`!isAuthenticated` නම් `/login` වෙත redirect වී origin URL එක `state.from` හි තබා login පසු නැවත එතැනට ගෙන යයි).

---

## 9. පරීක්ෂා කිරීම (Testing Instructions)
```bash
# 1. Frontend unit & component tests (validation, 409, network fail, route guards)
cd frontend && npm test

# 2. Manual curl test against running Spring Boot backend (port 8082)
curl -i -X POST http://localhost:8082/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"name":"Cine Cinema","address":"Colombo 03","email":"manager2@cinecinema.lk","password":"Password123"}'

# 3. Duplicate email 409 test (run same request again -> expects HTTP 409)
```
