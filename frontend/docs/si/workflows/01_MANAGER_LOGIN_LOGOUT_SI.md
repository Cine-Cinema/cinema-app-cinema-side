# Workflow 01 — Manager Login, Protected Requests, 401 Expiry & Logout

## 1. User Action (පරිශීලක ක්‍රියාව)
1. Sign in වී නොමැති manager කෙනෙක් app එක open කළ විට ස්වයංක්‍රීයව `/login` පිටුවට යොමු වේ (නව ගිණුමක් අවශ්‍ය නම් `"Create manager account"` / `"Register here"` click කර `/register` වෙත යා හැක).
2. Email සහ Password ඇතුළත් කර **"Sign in to workspace"** ඔබයි (`/register` සිට ආවේ නම් email එක auto-fill වී **"Account created"** banner එක දිස්වේ).
3. සාර්ථක වූ පසු සෘජුවම Spring Boot API වෙතින් Dashboard සහ සියලු workspace දත්ත load වේ.
4. පැයකින් JWT කල් ඉකුත් වුවහොත් (401) හෝ topbar account menu හි **"Sign out"** click කළහොත් session එක අවසන් වී නැවත `/login` වෙත යවයි.

---

## 2. System Sequence Diagram

```mermaid
sequenceDiagram
    actor Manager
    participant App as App.jsx
    participant Login as Login.jsx
    participant API as api.js
    participant Sec as JwtAuthenticationFilter
    participant Auth as AuthController / AuthService
    participant DB as PostgreSQL (cinema)

    Manager->>App: Visits / or /movies while unauthenticated
    App->>Login: Redirect to /login (saves origin in state.from)
    Manager->>Login: Submits email & password
    Login->>API: login(email, password)
    API->>Auth: POST /api/auth/login {email, password}
    Auth->>DB: findByEmail(lowercase)
    DB-->>Auth: Cinema (BCrypt hash)
    Auth->>Auth: passwordEncoder.matches() + JwtService.generateToken(cinemaId)
    alt Invalid email or password
        Auth-->>API: 401 {"status":401,"message":"Invalid email or password"}
        API-->>Login: throws ApiError(401) -> inline alert + toast
    else Valid credentials
        Auth-->>API: 200 {"accessToken":"eyJ...","tokenType":"Bearer"}
        API-->>Login: { token }
        Login->>App: onLogin(token) -> connect(token)
        App->>App: sessionStorage.setItem("cine_token", token)
        Login->>App: navigate(state.from || "/", replace)
        App->>Sec: GET /api/movies, /showtimes, /reservations, /profile (Bearer JWT)
        Sec->>Sec: jwtService.extractCinemaId(token) -> ROLE_CINEMA_MANAGER
        Sec-->>App: 200 OK JSON lists
    end

    Note over App,Sec: Later, if JWT expires (after 3,600,000 ms = 1 hour)
    App->>Sec: Any protected request with expired Bearer token
    Sec-->>App: 401 {"message":"Invalid or expired JWT"}
    App->>App: guard() / reload() catches 401 -> disconnect() + navigate("/login")
```

---

## 3. සැබෑ කේත ගලායාම (Verified File-by-File Trace)

1. **Route Guard (`frontend/src/App.jsx`):**
   - `token` හිස් නම් (`!isAuthenticated`), `/` හෝ `/movies` වැනි ඕනෑම workspace URL එකක් `<Navigate to="/login" replace state={{ from: pathname + search }} />` මඟින් `/login` වෙත හරවයි.
   - දැනටමත් sign in වී සිටින manager කෙනෙක් `/login` හෝ `/register` වෙත ගියහොත් `/` වෙත redirect වේ.
2. **`frontend/src/pages/Login.jsx` -> `executeLogin()`:**
   - `login(email, password)` අමතයි; `working = true` කර double-click වළක්වයි.
   - `location.state?.from` safe relative route එකක් නම් login සාර්ථක වූ විගස නැවත එම පිටුවටම (`replace: true`) ගෙන යයි.
3. **`frontend/src/lib/api.js` -> `login(email, password)`:**
   - Email හිස්/වැරදි නම් හෝ password හිස් නම් client-side validation error throw කරයි.
   - `API_PATHS.login` (`'/api/auth/login'`) වෙත `{ email: cleanEmail, password }` POST කර `data?.accessToken` කියවයි (`LoginResponse.java`).
4. **`backend/.../AuthController.java` -> `AuthService.java`:**
   - `AuthService.login()` email trim + lowercase (`Locale.ROOT`) කර, `CinemaRepository.findByEmail()` මඟින් ගිණුම සොයා, `BCrypt` match කර, `JwtService.generateToken(cinema.getId())` මඟින් token සාදයි.
5. **`frontend/src/App.jsx` -> `connect(newToken)` & `reload()`:**
   - `sessionStorage` හි `cine_token` තබා state reset කර (`setMovies([])`, `setHasLoaded(false)`, etc.) `reload(token)` මඟින් real API calls යවයි. Backend down නම් sample data නොපෙන්වා `api-error-panel` + **Retry** පෙන්වයි.
6. **401 vs 403:**
   - **401 Unauthorized:** Token නැත, malformed හෝ expired -> `App.jsx` `disconnect()` මඟින් `cine_token` මකා `/login` වෙත යවයි.
   - **403 Forbidden:** Authenticated වුවත් අවසර නැති ක්‍රියාවකදී `SecurityConfig.accessDeniedHandler` මඟින් returns (UI logout නොවී error පෙන්වයි).
7. **Logout (`Layout.jsx` -> `App.jsx` `disconnect()`):**
   - `"Sign out"` click කළ විට `sessionStorage` token, movies, showtimes, reservations සහ profile සියල්ල හිස් කර `/login` පිටුවට යොමු කරයි.
