# Cine Cinema — Cinema Manager Frontend (`frontend/`)

**Cine Cinema Manager Web UI** යනු Cinema-side Spring Boot REST API (`:8082`) සමඟ කෙලින්ම සන්නිවේදනය වන responsive **React 19 + Vite 7 + React Router 7** Single Page Application (SPA) එකකි.

> **සම්පූර්ණ සිංහල ලේඛන:** [../docs/README.md](../docs/README.md) · [React Component & Route Index](../docs/reference/REACT_COMPONENT_AND_ROUTE_INDEX_SI.md) · [Frontend File-by-File Sinhala Guides](./docs/si/README_LEARN_SINHALA.md)

---

## 1. ප්‍රධාන විශේෂාංග සහ Routes (9 Pages)

| Route | Component | ප්‍රධාන ක්‍රියාකාරකම් | Auth |
|---|---|---|---|
| `/login` | [Login.jsx](./src/pages/Login.jsx) | Manager sign-in (`POST /api/auth/login`), deep-link return | Public (authenticated නම් `/`) |
| `/register` | [Register.jsx](./src/pages/Register.jsx) | නව manager account ලියාපදිංචිය (`POST /api/auth/register`) | Public (authenticated නම් `/`) |
| `/` | [Dashboard.jsx](./src/pages/Dashboard.jsx) | KPI metrics, seat occupancy, upcoming screenings, latest bookings | Protected JWT |
| `/movies` | [Movies.jsx](./src/pages/Movies.jsx) | Movies CRUD, poster upload/replace/delete, archive/restore tabs, purge modal | Protected JWT |
| `/showtimes` | [Showtimes.jsx](./src/pages/Showtimes.jsx) | Single-hall scheduling, lifecycle tabs, price edit (`PATCH`), locked-seat edit guards, status toggle, delete | Protected JWT |
| `/seats` | [Seats.jsx](./src/pages/Seats.jsx) | Authoritative **read-only** auditorium seat overview, booking readiness & refresh | Protected JWT |
| `/reservations` | [Reservations.jsx](./src/pages/Reservations.jsx) | Bookings table/mobile cards, CSV export, `PAID`, `CANCEL`, shortcut -> `/history` | Protected JWT |
| `/history` | [History.jsx](./src/pages/History.jsx) | Dedicated **read-only** Reservation History & Archived Records tabs, Colombo date/sort filters, Details modal, CSV export | Protected JWT |
| `/profile` | [Profile.jsx](./src/pages/Profile.jsx) | Cinema manager account view/edit (`GET/PUT /api/cinema/profile`) & active AI status | Protected JWT |
| *(Global)* | [N8nAssistantSeam.jsx](./src/components/N8nAssistantSeam.jsx) | Floating/sidebar **Manager AI Assistant** (`POST /api/chatbot/message`) | Protected JWT |

---

## 2. විධාන (Scripts & Proxy)

`vite.config.js` මඟින් Vite dev server (`localhost:5173`) වෙත එන සියලු `/api/*` ඉල්ලීම් `VITE_BACKEND_TARGET` හෝ default `http://localhost:8082` වෙත proxy කරයි.

```bash
cd frontend
npm install       # Dependencies ස්ථාපනය
npm run dev       # Development server (http://localhost:5173)
npm run build     # Production bundle (dist/)
npm test          # Node unit & SSR tests (node --test src/lib/*.test.js)
```

> **වත්මන් Test සටහන (`2026-12-01` නිරීක්ෂණය):** `npm run build` (`vite build`) සාර්ථකව build වේ. `npm test` (`node --test src/lib/*.test.js`) හි `api.test.js` හා `render.test.js` ඇතුළු **16 / 16 tests PASS** (0 fail, 0 skip). සම්පූර්ණ විගණන වාර්තාව [../docs/CINEMA_FRONTEND_COMPLETENESS_AUDIT.md](../docs/CINEMA_FRONTEND_COMPLETENESS_AUDIT.md) හි ඇත.

---

## 3. පැරණි Lesson ZIP Guides (Historical Archives)

`frontend/` root හි ඇති Lesson 2.2–2.6 ZIP overlay README ගොනු ([README_START_HERE.md](./README_START_HERE.md), [README_RESPONSIVE_UPDATE.md](./README_RESPONSIVE_UPDATE.md), [README_LIVE_API_STEP.md](./README_LIVE_API_STEP.md), [README_LESSON_2_5.md](./README_LESSON_2_5.md), [START_HERE_LESSON_2_6.md](./START_HERE_LESSON_2_6.md), [BACKEND_RESERVATION_REST_HANDOFF.md](./BACKEND_RESERVATION_REST_HANDOFF.md)) මුල් ඉගෙනුම් අදියරේ ඉතිහාසය සඳහා සුරක්ෂිතව තබා ඇති අතර, වර්තමාන ක්‍රියාත්මක කේතය සඳහා [../docs/workflows/README.md](../docs/workflows/README.md) බලන්න.
