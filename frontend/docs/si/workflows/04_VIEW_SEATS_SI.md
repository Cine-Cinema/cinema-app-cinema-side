# Workflow 04 — Manager Read-Only Seat Map View

## 1. User Action (පරිශීලක ක්‍රියාව)
1. Manager `/seats` පිටුවට පිවිස (හෝ Showtimes/Dashboard වෙතින් click කර) screening එකක් තෝරයි.
2. Screen line එකට පහළින් row labels (`R1`, `R2`, ...) සහිත ආසන සිතියම, Available / Reserved සංඛ්‍යා, සහ "Refresh seats" බොත්තම දකී.
3. ආසනයක් click කළද කිසිදු booking action එකක් සිදු නොවේ (Read-only).

---

## 2. System Sequence Diagram

```mermaid
sequenceDiagram
    actor Manager
    participant Seats as Seats.jsx
    participant App as App.jsx
    participant SC as ShowtimeController
    participant SS as ShowtimeService
    participant Repo as ShowtimeRepository
    participant DB as PostgreSQL (showtime, reservation, reservation_seat)

    Manager->>Seats: Select showtime or click "Refresh seats"
    Seats->>App: onRefreshSeats(showtimeId) (or initial reload)
    App->>SC: GET /api/showtimes/{id}/seats (Bearer JWT)
    SC->>SS: getSeatAvailability(id)
    SS->>Repo: findById(id) + findReservedSeatNumbers(id)
    Repo->>DB: JOIN reservation_seat & reservation WHERE status IN ('CONFIRMED','PAID')
    DB-->>SS: Sorted reserved seat numbers (e.g. [1, 2, 5])
    SS-->>App: 200 ShowtimeSeatAvailabilityResponse
    App->>App: mergeSeatAvailability(showtime, seats)
    App-->>Seats: Props updated
    Seats->>Seats: Generate rows from totalSeats & seatsPerRow (read-only)
```

---

## 3. සැබෑ කේත විස්තර සහ ආරක්ෂණ නීති

1. **Authoritative Source Only (`ShowtimeRepository.findReservedSeatNumbers`):**
   - `REJECTED` reservations වල ආසන මෙහි ගණන් නොගනී; `CONFIRMED` සහ `PAID` පමණක් reserved ලෙස ගනී.
2. **Never Guess Unknown Seats (`api.js` -> `mergeSeatAvailability` & `Seats.jsx`):**
   - `reservedSeats` array එක නොමැති නම් හෝ invalid නම් UI එක `reservedSeats = null` තබා warning පෙන්වයි — කිසිවිටෙකත් නොදන්නා ආසන කොළ/දම් පාටින් "Available" ලෙස නොපෙන්වයි.
3. **Edge Cases in `Seats.jsx`:**
   - **Zero / Invalid Capacity:** `totalSeats <= 0` හෝ `seatsPerRow <= 0` නම් පැහැදිලි warning box එකක් පෙන්වයි.
   - **Partial Last Row:** උදාහරණයක් ලෙස `totalSeats = 55`, `seatsPerRow = 10` නම් Row 6 හි ආසන `51–55` පමණක් render වේ.
   - **Very Large Halls (`> 300` seats):** Page freeze වීම වැළැක්වීමට complete rows අනුව pagination (`Prev / Next`) සපයයි; total/available/reserved stats සැමවිටම සම්පූර්ණ capacity පෙන්වයි.
   - **Accessibility:** Available (solid violet `#efecff`) සහ Reserved (diagonal hatch `#dee1ed`) ලෙස වර්ණ මෙන්ම pattern වෙනසක් ඇති අතර, wide rows සඳහා `.seat-grid-scroll` ඇතුළත පමණක් horizontal scroll ක්‍රියා කරයි.
   - **Strictly Read-Only:** Seat `<div>` වල `onClick` handler නැත. පාරිභෝගික ආසන තේරීම සිදු වන්නේ Fan frontend එකේ පමණි.
