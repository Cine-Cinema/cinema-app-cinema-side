# `frontend/src/lib/render.test.js` — React SSR, Auth & UI Verification Tests

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/lib/render.test.js`
- **විසඳන ගැටලුව:** සියලුම React පිටු 8 (`Login`, `Register`, `Dashboard`, `Movies`, `Showtimes`, `Seats`, `Reservations`, `Profile`), `Layout` shell, `executeRegistration` / `executeLogin` submission flows, `Workspace` authentication route redirects, සහ development/preview UI ඉවත් කර ඇති බව ස්වයංක්‍රීයව තහවුරු කරයි.

## 2. Imports & Linked Files
- `esbuild` (JSX compile කිරීමට), `react-dom/server` (`renderToStaticMarkup`), `react-router` (`StaticRouter`), `./api.js`, සහ සියලු `src/pages/*.jsx` + `src/components/*` + `src/App.jsx`.
- Inline test fixtures (`sampleMovies`, `sampleShowtimes`, `sampleReservations`, `sampleProfile`) භාවිතා කරයි (`src/data/demo.js` ඉවත් කර ඇත).

## 3. Suites Covered (3 Suites)
1. **All 8 Pages & Zero Dev UI (`StaticRouter`):**
   - `Login` (has `/register` links + post-registration `Account created` banner), `Register` (5 fields + toggles + `/login` link + disabled busy button), `Layout + Dashboard` (has `Refresh workspace data`), `Movies`, `Showtimes`, `Seats` (read-only, unknown seats, 0 capacity, 600-seat pagination), `Reservations` (list + `hasLoadError` Retry panel), `Profile`, `N8nAssistantSeam`.
   - `FORBIDDEN_DEV_TEXT` regex මඟින් `Preview mode`, `Sample data only`, `Connect backend`, `Demo mode` ආදිය rendered HTML හි **නොමැති බව** assert කරයි.
2. **`executeRegistration` & `executeLogin` Workflows:**
   - Password mismatch මඟින් `registerFn` නොකැඳවාම fail වේ; `201` success මඟින් `working` (`[true, false]`) toggle කර `/login` (`state.registeredEmail`) වෙත navigate කරයි; `409` duplicate email error පෙන්වයි.
3. **`Workspace` Route Protection & Redirects (`src/App.jsx`):**
   - Unauthenticated `/` -> workspace shell render නොවේ (`/login` redirect); authenticated `/login` and `/register` -> Login/Register forms render නොවේ (`/` redirect); `resolveRouteRedirect()` unit rules check කරයි.

## 4. Non-Obvious Decisions
- Temp compiled files `node_modules/.cache/cine-ssr-test/` හි තැබුවේ Node ESM resolver එකට `react` සහ `lucide-react` සොයාගැනීමටයි.
- `Workspace` test හි `globalThis.sessionStorage` mock කර `finally` තුළ restore කරයි.

## 5. Run & Debug
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/frontend
npm test
```

## 6. Exercises & Viva Q&A
- **Exercises:** (1) `render.test.js` හි `FORBIDDEN_DEV_TEXT` regex එක කියවන්න.
- **Q1:** `BrowserRouter` වෙනුවට `StaticRouter` භාවිතා කළේ ඇයි? **A:** Node.js server test environment එකේ browser `window.location` නොමැති නිසාය.
- **Q2:** `demo.js` වෙනුවට inline `sample*` test fixtures `render.test.js` තුළම තැබුවේ ඇයි? **A:** Production source bundle එකෙන් sample data ගොනු සම්පූර්ණයෙන් ඉවත් කර test file එක තුළ පමණක් isolate කිරීමටයි.
- **Q3:** SSR smoke test එකෙන් live browser CSS horizontal scroll හඳුනාගත හැකිද? **A:** නැත, ඒ සඳහා browser viewport testing අවශ්‍ය වේ.
