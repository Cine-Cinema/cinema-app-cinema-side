# 03 — Frontend Folder සිතියම සහ ගොනු සම්බන්ධතා (Frontend Folder Map)

`cinema-app-cinema-side/frontend/` තුළ ඇති සෑම සැබෑ source ගොනුවකම පිහිටීම, වගකීම, සහ දත්ත ගලායාම මෙහි දැක්වේ.

---

## 1. සැබෑ Source Tree (Build/Generated Artifacts වෙන් කර)

```text
frontend/
├── index.html                  # HTML මූලික රාමුව (<div id="root">, favicon.svg)
├── package.json                # Dependencies (React 19, React Router 7, Lucide, Vite) & scripts
├── vite.config.js              # Dev server (:5173) + /api -> http://localhost:8082 proxy
├── eslint.config.js            # ESLint flat config (JS/JSX rules)
├── public/                     # Cine Cinema favicon (favicon.svg)
├── src/
│   ├── main.jsx                # React root mount + CSS imports
│   ├── App.jsx                 # මධ්‍යම Coordinator (Auth Route Guard, State, Reload, API Actions)
│   ├── index.css               # ප්‍රධාන White/Violet Design System + Responsive rules
│   ├── live-data.css           # Error/Loading states, Register/Auth styles, Reservations & Accessibility CSS
│   ├── lib/
│   │   ├── api.js              # Centralized REST client, Auth & DTO Validation, Asia/Colombo helpers
│   │   ├── assistant.js        # Future n8n AI seam config (connected: false)
│   │   ├── api.test.js         # API/register/validation/date unit tests (node --test)
│   │   └── render.test.js      # All-pages SSR & auth-redirect tests (esbuild + react-dom/server)
│   ├── components/
│   │   ├── Layout.jsx          # Sidebar, Mobile Drawer, Topbar, Refresh, Search, User Menu, Bottom Nav
│   │   ├── UI.jsx              # Reusable components (Badge, Poster, Modal, ConfirmModal, Metric, etc.)
│   │   └── N8nAssistantSeam.jsx # Future n8n "Not connected yet" card & modal
│   └── pages/
│       ├── Login.jsx           # Manager Sign-in (/login) + Link to /register
│       ├── Register.jsx        # Manager Registration (/register) -> redirects /login
│       ├── Dashboard.jsx       # Cinema Overview (/)
│       ├── Movies.jsx          # Movies CRUD + Poster upload/replace/delete (/movies)
│       ├── Showtimes.jsx       # Screening schedule + filters + status toggle (/showtimes)
│       ├── Seats.jsx           # Read-only auditorium seat grid (/seats)
│       ├── Reservations.jsx    # Booking table/cards + details + CSV + Mark Paid (/reservations)
│       └── Profile.jsx         # Manager Account Profile + Shared Hall Workspace Overview (/profile)
│
├── node_modules/               # [Generated/Installed] npm packages (Git ignore කළ යුතුය)
└── dist/                       # [Build Output] npm run build මඟින් නිපදවන production bundle
```

---

## 2. Import / Dependency ප්‍රවාහය (Request Flow Across Files)

පරිශීලකයෙකු UI එකේ බොත්තමක් click කළ විට ක්‍රියාවලිය ගලායන ආකාරය:

```mermaid
flowchart TD
    Main["src/main.jsx"] --> App["src/App.jsx (Auth Guard & State)"]
    App --> AuthPages["Public Auth Pages\n(Login.jsx, Register.jsx)"]
    App --> Layout["src/components/Layout.jsx"]
    Layout --> N8N["src/components/N8nAssistantSeam.jsx"]
    App --> Pages["Protected Pages\n(Dashboard, Movies, Showtimes,\nSeats, Reservations, Profile)"]
    Pages --> UI["src/components/UI.jsx\n(Modal, ConfirmModal, Poster, Badge)"]
    App --> API["src/lib/api.js"]
    AuthPages --> API
    Pages --> API
    API -->|"fetch('/api/...')"| Vite["vite.config.js Proxy\n-> localhost:8082"]
```

---

## 3. එක් එක් Folder එකේ වගකීම (Responsibility Matrix)

| Folder / File | වගකීම | මෙහි නොතිබිය යුතු දේ |
|---|---|---|
| `src/lib/api.js` | HTTP calls, JWT Auth headers, Register/Login/DTO validators, error parsing, Colombo helpers | JSX rendering හෝ UI toast state |
| `src/App.jsx` | Global auth token (`cine_token`), public vs protected routes, `reload()`, API mutations + 401 guard | Sample demo fallback data හෝ විශාල HTML tables |
| `src/components/Layout.jsx` | Navigation shell, search binding, refresh button, mobile drawer, user logout menu, bottom nav | Backend fetch calls හෝ movie/showtime business rules |
| `src/components/UI.jsx` | පොදු UI blocks (`Modal`, `ConfirmModal`, `Poster`, `Badge`, `Metric`, `ReservationRow`) | Page-specific routes හෝ session management |
| `src/pages/*.jsx` | එක් පිටුවක local UI state (modals, form inputs, filters) + `App.jsx` හෝ `api.js` calls | Hardcoded `:8082` URLs, raw `fetch()`, හෝ demo banners |

---

## 4. Cleanup & ඉවත් කළ පැරණි ගොනු
- Production UI එක පිරිසිදු කිරීමේදී unused Vite starter files (`src/App.css`, `src/assets/react.svg`, `src/assets/vite.svg`, `src/assets/hero.png`, `public/icons.svg`) සහ obsolete `src/data/demo.js` (Preview mode sample data) ඉවත් කර ඇත.
- Frontend UI කිසිවිටෙකත් fake/demo data මත run නොවී සෘජුවම Spring Boot API වෙත සම්බන්ධ වේ.

## 5. Build Artifacts සහ Manual Code වෙනස
- **ඔබ සංස්කරණය කරන කේතය:** `src/` ඇතුළත `.jsx`, `.js`, `.css` ගොනු සහ `index.html`, `vite.config.js`, `package.json`.
- **ස්වයංක්‍රීයව හැදෙන ගොනු (Do NOT edit manually):**
  - `frontend/node_modules/`: `npm install` මඟින් download වේ.
  - `frontend/dist/`: `npm run build` මඟින් browser සඳහා minify කර නිපදවන අවසාන files.
  - `frontend/package-lock.json`: Exact dependency versions lock කරන ගොනුව.
