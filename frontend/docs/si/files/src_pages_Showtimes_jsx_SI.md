# `frontend/src/pages/Showtimes.jsx` — Screening Schedule Management

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/pages/Showtimes.jsx`
- **විසඳන ගැටලුව:** Single-hall screenings ලැයිස්තුව date/movie/search අනුව filter කිරීම, showtime create/edit, end time පෙන්වීම, සහ active/inactive status toggle කිරීම සිදු කරයි.

## 2. Imports / Exports & Linked Files
- Imports: `useNavigate`, `useSearchParams`, `Badge`, `ConfirmModal`, `EmptyState`, `Modal`, `money`, `niceDate`, `shortTime`, `showtimePayload`.
- Linked: `App.jsx` (`onSave` -> `POST/PUT /api/showtimes`, `onToggle` -> `PATCH /api/showtimes/{id}/status`).

## 3. Props & Local State
- **Props:** `{ showtimes, movies, query, onSave, onToggle, notice }`
- **State:** `dateFilter`, `movieFilter`, `modal`, `editing`, `form`, `formError`, `busy`, `toggleTarget`, `toggleError`.

## 4. User Interaction Flow
1. `dateFilter` හෝ `movieFilter` වෙනස් කළ විට `sorted` `useMemo` list එක නැවත filter වී chronologically sort වේ.
2. Create/Edit submit කළ විට `showtimePayload(form)` client validation check කරයි; backend `409` overlap හෝ locked-fields error ආවොත් `formError` modal ඇතුළත පෙන්වා form inputs ආරක්ෂා කරයි.
3. Table/Card row හි Power icon click -> `<ConfirmModal>` -> `onToggle(toggleTarget)`.
4. Armchair icon click -> `navigate('/seats?showtime=' + s.showtimeId)`.

## 5. Non-Obvious Decisions
- **End Time Display (`+1d`):** `ShowtimeResponse.endDate` සහ `endTime` භාවිතයෙන් රාත්‍රී screening එකක් මධ්‍යම රාත්‍රිය පසු කරයි නම් `+1d` ලෙස පෙන්වයි.
- **Reserved Ticket Warning (`editingHasCommittedSeats`):** `reservedSeats.length > 0` නම් edit modal එකේ movie/date/time/price/seatsPerRow lock වී ඇති බවත් `min={highestReservedSeat}` බවත් පැහැදිලිව දක්වයි.

## 6. Sample Input -> Request -> Response
`{ movieId: 1, showDate: "2027-01-15", showTime: "10:00", price: 1500, totalSeats: 60, seatsPerRow: 10 }` -> `POST /api/showtimes` -> `201 Created` (`endTime: "13:01:00"`).

## 7. Run & Debug
- එකම දිනයේ එකම movie overlap වන showtime එකක් create කර `409` conflict inline alert පෙන්වනවාද බලන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) Date filter reset button පෙනෙන්නේ කවදාද (`filtersActive`)? (2) `min={Math.max(1, highestReservedSeat)}` ගණනය බලන්න.
- **Q1:** `seatsPerRow > totalSeats` backend හි දී නවත්වන්නේ කෙසේද? **A:** `ShowtimeService.validateSeatingConfiguration` `400 Bad Request` throw කරයි.
- **Q2:** Confirmed tickets ඇති විට `totalSeats` වැඩි කළ හැකිද? **A:** ඔව්, නමුත් `highestReservedSeat` ට වඩා අඩු කළ නොහැක (`ShowtimeService` step 7).
- **Q3:** Past showtime එකක් activate (`PATCH /status`) කළහොත් කුමක් වේද? **A:** Backend `400 Bad Request` return කරයි.
