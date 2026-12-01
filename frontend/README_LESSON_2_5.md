> **මෙම කොටස පරණ implementation එක විස්තර කරයි. වර්තමාන implementation සඳහා මෙහි සඳහන් updated workflow documentation බලන්න:**
> [docs/README.md](../docs/README.md) · [docs/workflows/README.md](../docs/workflows/README.md) · [frontend/README.md](./README.md)
> *(සටහන: මෙම පැරණි සටහනෙන් පසුව Manager Reservations REST APIs, Cancellation, Archive, Price Update, Movie Archive/Purge, Register page, සහ AI Chatbot සියල්ල ක්‍රියාත්මක කර ඇත.)*

---

# Cine Cinema — Lesson 2.5: Live Manager Actions + Responsive White UI

## What this contains

This is the **complete, combined** React/Vite Cinema Manager frontend, including the previous responsive design, login/live-data work, and the next REST integrations. It is NOT a replacement for the Cinema backend and does not change Kafka/gRPC.

Pages: dashboard, movies, showtimes, read-only seating, reservations, cinema profile, login. Mobile layout covers 320px phones through tablets and desktops; 7-column tables become mobile cards and seat maps scroll **inside** their panel.

Every newly connected mutation here matches the uploaded `Cine_Cinema_Complete_API_Tests.postman_collection.json` and `API_TEST_CASES.md` (see verified routes below). Code contains comments describing data ownership, endpoint usage, multipart image uploads, responsive design, preview/live separation, and security caveats.

## Installation (Ubuntu)

**Back up first**, from `~/Desktop/"Cine Cinema"/cinema-app-cinema-side`:

```bash
cp -a frontend frontend-before-lesson-2-5
```

If you downloaded `Cine_Cinema_Frontend_2_5_Responsive_API.zip` to `~/Downloads`, extract it **at the cinema-side repository root** (not inside `frontend`):

```bash
unzip -o ~/Downloads/Cine_Cinema_Frontend_2_5_Responsive_API.zip -d .
```

This archive contains `frontend/` as its top-level directory, so extracting it at the repository root updates the correct files. Existing `node_modules` and `.env` aren't included in the archive. If you already had custom changes to these frontend source files, compare them with the backup before using the replacement.

```bash
cd frontend
npm install
npm run dev
```

Visit `http://localhost:5173` (or the address printed by Vite). Backend must be running separately on port `8082` and configured with its usual database/Kafka/environment variables.

## Verified API mapping

| Action | Method + path | Payload |
|---|---|---|
| Cinema login | `POST /api/auth/login` | `{email,password}` |
| Get/update profile | `GET/PUT /api/cinema/profile` | PUT `{name,address,email}` |
| List/create movies | `GET/POST /api/movies` | POST `{title,description,durationMinutes}` |
| Edit/delete movie | `PUT/DELETE /api/movies/{movieId}` | PUT same metadata fields |
| Upload movie poster | `POST /api/movies/{movieId}/poster` | multipart field **`file`** |
| Replace poster | `PUT /api/movies/{movieId}/poster` | multipart field **`file`** |
| Delete poster | `DELETE /api/movies/{movieId}/poster` | no body |
| List/create showtimes | `GET/POST /api/showtimes` | POST `{movieId,showDate,showTime,price,totalSeats,seatsPerRow}` |
| Update showtime | `PUT /api/showtimes/{showtimeId}` | same six fields |
| Enable/disable showtime | `PATCH /api/showtimes/{showtimeId}/status` | `{active:true/false}` |
| Read seat availability | `GET /api/showtimes/{showtimeId}/seats` | no body |

The showtime seat endpoint is queried for **each** showtime after loading the showtime list. That gives authoritative reserved seats when the API response exposes `reservedSeats`, or when a status-based `seats` list can be unambiguously interpreted. If the actual JSON is different, the UI displays an explicit warning, **not fake availability**. Inspect browser DevTools → Network → `/api/showtimes/1/seats` and update `mergeSeatAvailability()` in `src/lib/api.js` to reflect the exact response structure.

### Backend limitation: reservations + payment

The uploaded Postman collection and `API_TEST_CASES.md` list no implemented `GET /api/reservations` and no verified manager mark-as-paid route. Accordingly, **live reservations and payment actions remain disabled** in this frontend. The sample-data preview is still interactive and labelled as preview. Implement/verify manager REST endpoints first; do **not** open a direct browser connection to Cinema PostgreSQL, Kafka or gRPC. Once those endpoints are implemented, update `API_PATHS.reservations` and `API_PATHS.markPaid`, reload logic, and live `payReservation` in `src/App.jsx` against the actual DTO.

Note: The old test document predates the latest Kafka and gRPC work. The absence of a route in that document does not prove it has never been implemented since. Check current backend controllers before adding duplicate endpoints.

## Testing checklist (run on your own machine)

1. `npm run dev`, preview dashboard: see obvious **Preview mode** banner.
2. Login via `/login`, enter real Cinema manager credentials; **Live backend connected** appears.
3. Movies: create one using title/description/duration; edit it; refresh browser and verify it persisted.
4. Poster: select JPEG/PNG/WebP under 2 MB; upload; refresh; replace; delete; confirm the movie card changes. Large or invalid files should be rejected before upload.
5. Create a future showtime with `movieId,showDate,showTime,price,totalSeats,seatsPerRow`; attempt duplicate overlapping screening and check a useful backend error appears. Avoid unnecessarily testing destructive changes against valuable data.
6. Edit a showtime and activate/deactivate it. Backend rejects changes that conflict with reservations or past time.
7. Open seat map: all displayed seats must come from `/api/showtimes/{id}/seats`, not inferred. This is a read-only manager view: no booking interactions.
8. Profile: view and edit cinema name/address. Use extra care editing the **shared email** used for management access.
9. Reservations: live mode must display an API integration notice instead of fake bookings; live mark-paid button is disabled.
10. Press **Ctrl + Shift + M** in Firefox: test 320, 375, 390, 430, 768, 1024 and 1440px. Look for overflowing tables/buttons; seat grid scrolling within its panel is expected.
11. Test invalid JWT / stopped backend: errors should be shown, and JWT 401 should require sign-in.

## Troubleshooting

- **Vite shows a blank page**: inspect Firefox DevTools Console and run `npm install` from `frontend`.
- **API 404**: check `http://localhost:8082/api/hello`, inspect `/api` proxy in `frontend/vite.config.js`, ensure Spring Boot actually started.
- **Login fails**: use your real manager credentials; an expired JWT requires login again.
- **Poster 400**: validate actual image type and 2 MB limit; form field MUST be `file`, and the browser generates multipart Content-Type automatically.
- **Showtime 409**: backend is rejecting a conflict (e.g. overlapping showtime); read the API response.
- **Seat map warning**: inspect actual `/api/showtimes/{id}/seats` JSON; don't replace missing reserved seats with an empty array.
- **Reservation API pending notice**: this is intentional until the endpoints are present and verified.

## What has and has not been tested here

- Source files were checked for **JavaScript/JSX parse errors** with TypeScript's JSX parser.
- A full `npm install` timed out in this environment; Vite runtime/browser/end-to-end tests could not be completed here.
- The UI has responsive CSS breakpoints and is intended for mobile, but final physical-browser validation remains yours to complete.
