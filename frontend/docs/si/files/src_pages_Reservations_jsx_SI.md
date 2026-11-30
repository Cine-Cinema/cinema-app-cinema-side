# `frontend/src/pages/Reservations.jsx` — Manager Reservations & Payment Confirmation

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/pages/Reservations.jsx`
- **විසඳන ගැටලුව:** `GET /api/reservations` දත්ත status/showtime/search අනුව filter/sort කිරීම, CSV export (spreadsheet formula injection protection සහිතව), detail inspection, සහ `CONFIRMED -> PAID` confirmation workflow සපයයි.

## 2. Imports / Exports & Linked Files
- Imports: `EmptyState`, `ReservationRow`, `Modal`, `Badge` (`../components/UI`), `money`, `niceDate`, `niceDateTime`, `shortTime`, `todayInColombo` (`../lib/api`).
- Linked: `App.jsx` (`onPay`), `ReservationController.java`.

## 3. Props, State & Security Helpers
- **Props:** `{ reservations, showtimes, query, onPay, hasLoadError, onRetry, payingReservationId }`
- **State:** `filter` (`ALL|CONFIRMED|PAID|REJECTED`), `selectedShowtime`, `sort` (`recent|amount|name`), `view`, `confirm`, `actionError`, `saving`.
- `safeCsvCell(value)`: Starts with `= + @ -` නම් `'` prefix එකතු කර quote කරයි.

## 4. User Interaction Flow
1. Status tab හෝ showtime dropdown වෙනස් කළ විට `filtered` `useMemo` list update වේ.
2. **"Details"** -> `setView(r)` -> UUID, customer, seats, amount, Colombo timestamp, rejection reason පෙන්වයි.
3. **"Mark paid"** -> `setConfirm(r)` -> **"Yes, payment received"** -> `confirmPayment()` calls `await onPay(confirm)` -> `PUT /api/reservations/{id}/paid` -> `App.jsx` reloads committed DB records.
4. **"Export CSV"** -> `exportCsv(filtered)` මඟින් filtered rows පමණක් download කරයි (`cine-cinema-reservations-YYYY-MM-DD.csv`).

## 5. Non-Obvious Decisions
- **CSV Injection Protection (`safeCsvCell`):** Customer name එකක් `=HYPERLINK(...)` වැනි malicious text එකක් නම් Excel හි execute වීම වළක්වයි.
- **No Optimistic Live `PAID`:** Backend 409/404/500 දුන්නොත් UI status `PAID` නොවේ; modal එකේම `actionError` පෙන්වයි.
- **Mobile Cards:** `ReservationRow` හි `data-label` නිසා `<= 700px` හිදී 7-column table එක card layout එකක් බවට හැරේ.

## 6. Sample Input -> Request -> Response -> Render
Confirm click -> `PUT /api/reservations/550e8400-.../paid` -> `200 { status: "PAID", ... }` -> `reload()` -> Badge changes to green `Paid` and KPI counter increments.

## 7. Run & Debug
- Backend සමඟ CSV export, filters, details, සහ Mark paid flow test කරන්න. Backend error විට `hasLoadError` මඟින් **Retry** panel පෙන්වන අතර DevTools Network හි `PUT /api/reservations/{id}/paid` status `200` ද බලන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `safeCsvCell('=1+1')` return කරන string එක කුමක්ද (`"'=1+1"`)? (2) `\uFEFF` BOM character එක CSV Blob එකට දැමුවේ ඇයි?
- **Q1:** `REJECTED` reservation එකකට `'Mark paid'` button නොපෙනෙන්නේ ඇයි? **A:** Frontend (`status === 'CONFIRMED'`) හා Backend (`ManagerReservationService` `409 Conflict`) දෙකම `CONFIRMED -> PAID` පමණක් ඉඩ දෙන නිසාය.
- **Q2:** Already `PAID` reservation එකකට `PUT .../paid` දෙවරක් ගියහොත් කුමක් වේද? **A:** Idempotent `200 OK` ලැබේ, seats හෝ amount වෙනස් නොවේ.
- **Q3:** `\uFEFF` UTF-8 BOM CSV එකට දැමුවේ ඇයි? **A:** Microsoft Excel Sinhala/Unicode customer names නිවැරදිව UTF-8 ලෙස open කිරීමටය.
