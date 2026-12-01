> **මෙම කොටස පරණ implementation එක විස්තර කරයි. වර්තමාන implementation සඳහා මෙහි සඳහන් updated workflow documentation බලන්න:**
> [docs/README.md](../docs/README.md) · [docs/workflows/README.md](../docs/workflows/README.md) · [frontend/README.md](./README.md)
> *(සටහන: වර්තමාන UI එකේ `Preview mode` ඉවත් කර ඇති අතර Showtimes, Posters, Profile, Reservations, සහ Chatbot සියල්ල live Spring Boot REST endpoints සමඟ සම්බන්ධ කර ඇත.)*

---

# Cine Cinema — Frontend Lesson 2.4: Safe Live API Integration

This is an **overlay** for the responsive white/violet React frontend from Lesson 2.3. It does NOT replace your full frontend.

## Install

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
cp -a frontend frontend-before-live-api-backup
unzip -o ~/Downloads/Cine_Cinema_Frontend_Live_API_Update.zip -d frontend
cd frontend
npm install
npm run dev
```

The ZIP contains these files: `src/App.jsx`, `src/lib/api.js`, `src/pages/Dashboard.jsx`, `src/pages/Seats.jsx`, `src/main.jsx`, `src/live-data.css` and this guide. **Extract the ZIP into `frontend/`.**

## New behavior

- Preview mode still uses visibly labeled sample data.
- When a real JWT is present, sample data is cleared *before* live API calls.
- Login calls `POST /api/auth/login` and uses the same Spring Boot app on port `8082` through Vite `/api` proxy.
- Live GETs for movies, showtimes, reservations happen independently; failures are shown in a persistent red panel with a Retry button; unknown response shapes are errors, not empty lists.
- HTTP 401 triggers sign-in again.
- Seat occupancy never treats missing reservedSeats/availableSeats as actual free or reserved seats.
- Dashboard 'Upcoming screenings' excludes shows that already started.
- Seating remains read-only and uses backend-provided `totalSeats`, `seatsPerRow` (no arbitrary truncation at 300).
- Mobile: responsive alert and loading states at 320px and above. Existing responsive CSS/navigation remains unchanged.

## What is connected and what still needs source-code verification

| UI action | API used | Status |
|---|---|---|
| Sign in | POST `/api/auth/login` | Previously tested backend route |
| Movies list | GET `/api/movies` | Previous starter convention; verify Postman |
| Movie create/update/delete | POST/PUT/DELETE `/api/movies` | Previous starter convention; verify before using on important data |
| Showtimes list | GET `/api/showtimes` | Verify actual DTO: reservedSeats may not be included |
| Reservations list | GET `/api/reservations` | Verify actual route/response shape |
| Mark paid | PUT `/api/reservations/{id}/paid` | From project docs; verify exact controller mapping |
| Live showtime create/edit/activate | Not enabled | Await actual ShowtimeController & DTO/Postman collection |
| Movie poster upload/replace/delete | Not enabled | Await MoviePosterController or Postman collection |
| Shared Cinema profile GET/PUT | Not enabled | Await exact profile controller and multiple-manager mapping |

**Nothing changes your Kafka topics, gRPC proto, PostgreSQL schema, or backend.**

## Test the live connection

1. Terminal A: start Cinema Spring Boot on 8082 (normal command for your environment).
2. Terminal B: inside `frontend/`, run `npm run dev`.
3. Open `http://localhost:5173`, check the preview banner. Then select Connect backend and sign in with your manager account.
4. Open browser DevTools → Network → Fetch/XHR. Verify `/api/auth/login` returned a JWT and `/api/movies`, `/api/showtimes`, and `/api/reservations` return expected responses.
5. Check showtime details. If the GET response doesn't include `reservedSeats`, the seat map must show its 'unknown seat availability' warning.
6. Stop the backend and click Refresh. A persistent network error should appear, NOT fake movies or reservations.
7. Test mobile widths: 320, 375, 390, 430, 768, 1024, 1440. Each page should remain navigable.

## Next integration inputs

Provide `cinema-app-cinema-side/postman/Cine_Cinema_Complete_API_Tests.postman_collection.json` or actual controller + DTO source for the Cinema backend. Use them to wire **showtime mutations, movie poster upload/replace/delete, profile GET/PUT**, and verify reservation endpoints. Never guess request shapes on manager actions.

## Learning notes

- `App.jsx` owns session, lists, refresh, and UI messages; pages display props.
- `api.js` performs fetch, JWT, JSON parsing, and error normalization.
- Vite proxy sends `/api/...` from the browser to Spring Boot. React does not call Kafka 9092 or gRPC 9090.
- UI authentication is not a security boundary; Spring Boot must enforce manager permissions.
- `sessionStorage` is kept from the starter for local learning, not a production authentication recommendation.
