> **මෙම කොටස පරණ implementation එක විස්තර කරයි. වර්තමාන implementation සඳහා මෙහි සඳහන් updated workflow documentation බලන්න:**
> [docs/README.md](../docs/README.md) · [docs/workflows/README.md](../docs/workflows/README.md) · [frontend/README.md](./README.md)
> *(සටහන: පැරණි `Preview mode`, `src/data/demo.js`, සහ unwired API disclaimers ඉවත් කර දැන් `/register`, `/movies` archive/purge, `/showtimes` lifecycle/price, `/reservations` CRUD/cancel/archive, සහ LIVE AI Chatbot සම්පූර්ණයෙන් ක්‍රියාත්මක කර ඇත.)*

---

# Cine Cinema — White Manager Frontend Starter

A responsive **React/Vite light-theme manager workspace** for the Cinema Side. It is designed to be dropped into your existing Vite frontend and incrementally connected to your already-working Spring Boot backend (port 8082).

## What this package contains

- Dashboard with cinema-themed welcome panel, live-derived metrics, upcoming showtimes, and reservations.
- Movie grid with polished **CSS poster placeholders** (shows actual posters when `posterUrl` is returned); movie create/edit/delete functionality.
- Showtimes table, showtime creation **in preview mode only**, and direct links to seating.
- Read-only seat map generated automatically from `totalSeats` and `seatsPerRow`, with reserved seats visually marked.
- Reservations list, status filters, and mark-as-PAID action.
- Cinema profile summary and connection information.
- Manager login UI connected to the existing `/api/auth/login` Spring Boot route.
- Responsive sidebar/mobile layout, light/white theme, violet accents, and Lucide icons.

## Install in your existing Vite frontend

**Do not overwrite your work without a backup.** The archive contains `src/` files, `vite.config.js`, and `index.html`. It does NOT contain `node_modules` or your backend code.

1. In Ubuntu, from `cinema-app-cinema-side`:

   ```bash
   cp -a frontend frontend-before-ui-backup
   ```

2. Extract the ZIP **into `cinema-app-cinema-side/frontend`**. The archive is structured so `src/App.jsx`, `src/index.css`, etc. replace the starter files.

   Example, after moving ZIP into the Cinema-side project directory:

   ```bash
   cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
   unzip -o Cine_Cinema_White_UI_Starter.zip -d frontend
   cd frontend
   ```

3. Add dependencies to the Vite project:

   ```bash
   npm install react-router@^7 lucide-react
   ```

   React and Vite should already be installed from Lesson 2.1. If not, run `npm install` in the original Vite frontend first. Do not run `npm create vite` again.

4. Start the frontend:

   ```bash
   npm run dev
   ```

   Open **http://localhost:5173**. The app initially opens **Preview mode**, showing **sample data**; sample edits do not touch PostgreSQL.

5. To test backend login, start your existing Spring Boot Cinema backend on port 8082 and click **Connect backend**. Use your actual Cinema Manager email/password.

   The Vite proxy forwards `/api/*` to `http://localhost:8082`. You normally do NOT need a Spring Boot CORS change for localhost:5173 in dev mode.

## Which parts are live?

| UI feature | Preview mode | Live mode |
|---|---|---|
| Dashboard | Sample data | Metrics derived from fetched endpoints |
| Movies list | Sample data | GET `/api/movies` (verify exact route) |
| Movie create/edit/delete | In-memory sample changes | POST/PUT/DELETE `/api/movies` (assumed REST mappings; verify Postman before using) |
| Showtimes list | Sample data | GET `/api/showtimes` (verify response fields) |
| Showtime creation | In-memory sample change | **Disabled** until exact `ShowtimeRequest` contract is provided |
| Seat map | Read-only, sample reservations | Read-only; requires `reservedSeats`/seat availability in showtime response |
| Reservations list | Sample data | GET `/api/reservations` (verify route) |
| Mark as paid | In-memory status change | PUT `/api/reservations/{id}/paid` (from prior docs; verify) |
| Cinema profile | Informational sample | **Not connected**; profile REST route not confirmed |
| Poster uploads | Shows placeholder / actual image URL | Upload UI **not yet implemented** |
| n8n chatbot | Preview card only | Not yet implemented |

**No demo data is silently substituted when live API requests fail.** Failed endpoints show an error toast and an empty list. This prevents confusing fake dashboard data with PostgreSQL records.

### Real API contract is still needed

You have an existing Postman collection at:

```
cinema-app-cinema-side/postman/Cine_Cinema_Complete_API_Tests.postman_collection.json
```

Upload that file to ChatGPT next so we can adapt `src/lib/api.js`, the showtime form, reservation fields, and profile/poster endpoints to the **exact actual Java controllers**. The file names and routes above (apart from `/api/auth/login`) are based on previous discussions, not a fresh source-code inspection.

## Source tree

```
frontend/
├── index.html
├── vite.config.js
└── src/
    ├── main.jsx
    ├── App.jsx
    ├── index.css
    ├── components/
    │   ├── Layout.jsx
    │   └── UI.jsx
    ├── data/
    │   └── demo.js
    ├── lib/
    │   └── api.js
    └── pages/
        ├── Dashboard.jsx
        ├── Login.jsx
        ├── Movies.jsx
        ├── Showtimes.jsx
        ├── Seats.jsx
        ├── Reservations.jsx
        └── Profile.jsx
```

## How the important files work

- `src/main.jsx`: Mounts React into the HTML `#root` element.
- `src/App.jsx`: React Router paths, login state, preview data, and API actions.
- `src/components/Layout.jsx`: Common sidebar, header, and preview/live mode banner.
- `src/components/UI.jsx`: Reusable badges, movie poster tiles, metrics, modal, and reservation table cells.
- `src/pages/*.jsx`: Screen-specific UI.
- `src/lib/api.js`: **Single source of truth for REST API paths**, JWT request header, JSON parsing, and normalization. Modify this rather than scattering URLs throughout pages.
- `vite.config.js`: Development proxy from `/api` to the Spring Boot server on port `8082`.
- `src/index.css`: Entire white/light-theme design system; no Tailwind setup required.

## Security and scope notes

- JWT is stored in `sessionStorage` for **local learning/testing only**. For a production application, review token handling with secure HttpOnly cookies, CSRF protections, XSS hardening, and appropriate backend authorization.
- A JWT is never a substitute for backend authorization. The Cinema backend must enforce manager permissions on every protected endpoint.
- The Cinema seat map is intentionally **read-only**. Fan customers select seats on the separate Fan frontend. The Cinema backend remains authoritative for booking decisions.
- One cinema / one screen / multiple manager accounts. Avoid inventing `cinemaId` fields in the Kafka or gRPC contracts.
- This project still uses the approved three Kafka topics and `ListShowtimes` gRPC method. This UI **does not** communicate with Kafka or gRPC directly.
- If the browser shows an HTTP/1.x error on port 9090, that is expected: the browser UI talks to REST port 8082, **not** the gRPC server.

## Verification checklist

1. `npm run dev` starts; localhost:5173 displays the white dashboard.
2. Sidebar navigation switches between all six manager sections.
3. On **Seat overview**, selecting a showtime changes the seat layout. Seats are read-only.
4. On **Movies**, a preview create/edit/delete updates the sample grid.
5. On **Reservations**, filter statuses and mark an example confirmed booking PAID (preview only).
6. Login with actual manager credentials; the app switches from Preview to Live.
7. Verify network and backend request paths by using DevTools > Network.
8. After uploading the actual Postman collection, complete the remaining API mappings.

## Troubleshooting

- `Failed to resolve import "react-router"` → run `npm install react-router@^7 lucide-react` inside `frontend`.
- `Cannot reach Cinema backend` → make sure `./gradlew bootRun` is running at `8082` and restart Vite after changing `vite.config.js`.
- Login succeeded but no JWT found → inspect the login JSON in Postman; update the token extraction in `src/lib/api.js`.
- Movies or showtimes say 404 → correct the path in `API_PATHS` using your actual Postman collection.
- Seat map appears fully available in Live mode → confirm whether your showtime GET response includes `reservedSeats`. Otherwise, add a dedicated read API or reuse your already-authoritative backend reservation query. Do **not** assume missing reservations mean seats are available in production.
- Movie edit/deletion conflicts → foreign keys and backend business rules apply. The frontend must display backend errors.
- Blank page → inspect DevTools Console for missing imports or package install errors.

## Credit

Starter designed for Cine Cinema's Cinema-side manager UI, November 2026. No external poster images or fonts are bundled. The optional Google Font used by CSS falls back to system fonts without network access.
