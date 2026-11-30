# `frontend/src/pages/Seats.jsx` — Read-Only Manager Seat Grid

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/pages/Seats.jsx`
- **විසඳන ගැටලුව:** `GET /api/showtimes/{id}/seats` මඟින් ලැබෙන `totalSeats`, `seatsPerRow`, සහ `reservedSeats` භාවිතයෙන් read-only ශාලා ආසන සිතියම පෙන්වයි — ඉතා විශාල ශාලා, 0 capacity, partial rows, සහ narrow phones safe ලෙස handle කරයි.

## 2. Imports / Exports & Linked Files
- Imports: `useSearchParams`, `Badge`, `EmptyState`, `money`, `niceDate`, `shortTime`.
- Linked: `App.jsx` (`onRefreshSeats`), `ShowtimeController.getSeatAvailability`.

## 3. Props, State & Computed Values
- **Props:** `{ showtimes, movies, mode, query, onRefreshSeats }`
- **State:** `refreshingOne`, `rowPage`
- `validCapacity`: `Integer > 0` for both `totalSeats` and `seatsPerRow`.
- `booked`: `new Set(s.reservedSeats.map(Number))` (`O(1)` lookup!).
- `visibleRows`: Row-by-row chunks (`MAX_UNPAGED_SEATS = 300`); `totalSeats > 300` විට `Prev/Next` row pagination සක්‍රිය වේ.

## 4. Rendering & Interaction Flow
1. URL `?showtime=6` අනුව matching showtime select කරයි (නැතිනම් පළමු එක).
2. `!validCapacity` -> `"Invalid or zero hall capacity"` warning.
3. `!Array.isArray(s.reservedSeats)` -> `"Exact seat availability isn't included yet"` warning.
4. Valid නම් rows (`R1`, `R2`, ...) ලෙස `.seat-grid-scroll` තුළ render කරයි. Partial last row වමට align වී ඉතිරි slots හිස්ව තබයි.
5. **No `onClick` on seats:** ආසනයක් click කළ විට කිසිවක් සිදු නොවේ.

## 5. Non-Obvious Decisions
- **Row Pagination (`> 300`):** 5,000 seats වැනි extreme capacity ආවොත් browser DOM freeze වීම වළක්වන නමුත් සැබෑ `totalSeats` කිසිවිටෙකත් කපා හරින්නේ (truncate) නැත!
- **`Set` lookup:** `booked.has(number)` නිසා `Array.includes` වලට වඩා වේගවත්ය.

## 6. Sample Input -> Render
`totalSeats: 60, seatsPerRow: 10, reservedSeats: [1, 2]` -> Rows `R1..R6`, seats `1` & `2` hatched reserved, `Available: 58`, `Reserved: 2`.

## 7. Run & Debug
- `render.test.js` හි `600`-seat pagination, `0`-capacity, සහ `reservedSeats: null` tests ධාවනය කර බලන්න (`npm test`).

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `seatsPerRow = 10`, `totalSeats = 23` නම් `visibleRows` හි අවසාන row එකේ ආසන ගණන කීයද? (2) `booked` සඳහා `Set` ගත්තේ ඇයි?
- **Q1:** Cinema manager UI එකෙන් seat click කර book කිරීම ඉවත් කර ඇත්තේ ඇයි? **A:** Customer bookings Fan app + Kafka හරහා පමණක් සිදු විය යුතු නිසාය.
- **Q2:** Wide `seatsPerRow` (උදා: 25) mobile phone එකක පිටුව overflow නොකරන්නේ කෙසේද? **A:** `.seat-grid-scroll` container එක ඇතුළත `overflow-x: auto` යොදා ඇති බැවිනි.
- **Q3:** `reservedSeats` `null` වූ විට all-green නොපෙන්වන්නේ ඇයි? **A:** Availability API fail වූ විට දැනටමත් booked seats හිස් යැයි වැරදියට පෙන්වීම භයානක නිසාය.
