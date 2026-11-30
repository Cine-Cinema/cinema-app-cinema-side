# `frontend/src/pages/Dashboard.jsx` — Cinema Overview Dashboard

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/pages/Dashboard.jsx`
- **විසඳන ගැටලුව:** Movies, scheduled showtimes, seat occupancy, paid booking totals, upcoming screenings, සහ latest reservations එක් තිරයක පෙන්වයි — නොමැති දත්ත කිසිවිටෙක `0` ලෙස බොරුවට නොපෙන්වා `"—"` ලෙස දක්වයි.

## 2. Imports / Exports & Linked Files
- Imports: `useNavigate`, `Badge`, `Metric`, `isUpcomingShowtime`, `money`, `niceDate`, `niceDateParts`, `shortTime`, `todayInColombo`.
- Rendered at `/` in `App.jsx`.

## 3. Props & Derived Calculations
- **Props:** `{ movies, showtimes, reservations, reservationsAvailable, query }`
- `knownShowtimes`: `reservedSeats` හෝ `availableSeats` සැබැවින්ම ඇති showtimes පමණි.
- `occupancy`: `(100 * reserved) / totalSeats` (`totalSeats === 0` නම් `null` -> `"—"`).
- `upcoming`: `isUpcomingShowtime(s.showDate, s.showTime)` (`Asia/Colombo` වේලාවට අනුව ඉදිරි පැය වල screenings 4).
- `paidRevenue`: `status === 'PAID'` reservations වල එකතුව.

## 4. User Interaction Flow
- Upcoming screening row click -> `navigate('/seats?showtime=' + s.showtimeId)`.
- Quick actions -> `/movies?new=1`, `/showtimes?new=1`, `/reservations`.
- Topbar search `query` මඟින් `upcoming` සහ `latestReservations` දෙකම live filter වේ.

## 5. Non-Obvious Decisions
- **Colombo Greeting & Date:** `Intl.DateTimeFormat(..., { timeZone: 'Asia/Colombo' })` නිසා වෙනත් timezone එකක පරිගණකයක වුවද ලංකාවේ දිනය හා upcoming screenings නිවැරදිව ගණනය වේ.
- **No Fake Zeroes:** `incompleteSeatData && !knownShowtimes.length` විට reserved seats `"—"` ලෙස පෙන්වයි.

## 6. Sample State -> Render
Showtime #6 (`reservedSeats: [1, 2]`, `totalSeats: 60`) -> Reserved `2`, Available `58`, Occupancy donut `3%`.

## 7. Run & Debug
- `npm test` (`render.test.js`) Dashboard HTML render verify කරයි. Browser හි `320px` width හි metrics 2-column grid එක පරීක්ෂා කරන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `upcoming` array එක `slice(0, 4)` කරන්නේ ඇයි? (2) `paidBookings` filter කරන status string එක කුමක්ද?
- **Q1:** `knownShowtimes` වෙන් කර ගන්නේ ඇයි? **A:** `/seats` API call එකක් fail වූ showtime එකක් "0 reserved / 100% free" ලෙස වැරදියට ගණන් නොගැනීමට.
- **Q2:** `CONFIRMED` reservation එකක මුදල `paidRevenue` එකට එකතු වේද? **A:** නැත, `PAID` පමණි; `CONFIRMED` ගණන note එකේ `"awaiting payment"` ලෙස පෙන්වයි.
- **Q3:** Screening row එකක් click කළ විට `/seats` හි එම showtime එකම select වන්නේ කෙසේද? **A:** `?showtime=${s.showtimeId}` query parameter එක හරහාය.
