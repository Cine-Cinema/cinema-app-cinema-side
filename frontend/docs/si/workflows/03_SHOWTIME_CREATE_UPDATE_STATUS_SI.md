# Workflow 03 — Showtime Create, Update, Status Toggle & Overlap Prevention

## 1. User Action (පරිශීලක ක්‍රියාව)
1. Manager `/showtimes` පිටුවේ date හෝ movie අනුව filter කරයි.
2. **"New showtime"** click කර Movie, Show Date, Start Time (`HH:mm`), Ticket Price (`Rs.`), Total Seats, Seats Per Row ඇතුළත් කර Save කරයි.
3. පසුව Showtime එකක් Edit කිරීමට හෝ Active / Inactive status toggle කිරීමට action buttons ඔබයි.

---

## 2. System Sequence Diagram

```mermaid
sequenceDiagram
    actor Manager
    participant Page as Showtimes.jsx
    participant App as App.jsx
    participant SC as ShowtimeController
    participant SS as ShowtimeService
    participant DB as PostgreSQL (showtime, reservation)
    participant After as CatalogAfterCommitListener
    participant Kafka as Kafka (cinema.catalog)

    Manager->>Page: Submit Showtime form
    Page->>App: onSave(form, existing) -> POST or PUT /api/showtimes
    App->>SC: ShowtimeRequest {movieId, showDate, showTime, price, totalSeats, seatsPerRow}
    SC->>SS: createShowtime() or updateShowtime()
    SS->>SS: Check Asia/Colombo future start & seatsPerRow <= totalSeats
    SS->>DB: Read existing showtimes & check [start, end) overlap
    alt Overlaps another screening in the single hall
        SS-->>Page: 409 Conflict "Showtime overlaps with existing showtime ID: ..."
    else Updating showtime with CONFIRMED/PAID tickets & restricted fields changed
        DB-->>SS: countCommittedReservations(id) > 0 / findHighestReservedSeat(id)
        SS-->>Page: 409 Conflict "Cannot change movie, date, time, price or row layout..."
    else Valid & non-overlapping
        SS->>DB: saveAndFlush(showtime) + publish CatalogRefreshRequestedEvent
        DB-->>SS: COMMIT
        After->>Kafka: Publish updated 14-field snapshot to cinema.catalog
        SC-->>App: 201/200 ShowtimeResponse (includes endDate, endTime)
        App->>App: reload() (also fetches /seats)
    end
```

---

## 3. සැබෑ Backend Business Rules (`ShowtimeService.java`)

1. **`Asia/Colombo` Future Validation:**
   - Start time (`showDate + showTime`) අනිවාර්යයෙන්ම `LocalDateTime.now(ZoneId.of("Asia/Colombo"))` වලට වඩා ඉදිරියෙන් තිබිය යුතුය (`400 Bad Request`).
2. **Single-Hall Half-Open Overlap Rule:**
   - `newEnd = newStart.plusMinutes(movie.getDurationMinutes())`.
   - `newStart.isBefore(existingEnd) && newEnd.isAfter(existingStart)` නම් `409 Conflict`!
   - Back-to-back screenings (`newStart == existingEnd`) වලට අවසර ඇත.
   - Database හි `uq_showtime_date_time UNIQUE (show_date, show_time)` constraint එකද ඇත.
3. **Reserved Ticket Protection (`updateShowtime`):**
   - `countCommittedReservations(id) > 0` (`CONFIRMED` හෝ `PAID`) නම් `movieId`, `showDate`, `showTime`, `price`, `seatsPerRow` වෙනස් කළ නොහැක (`409`).
   - `totalSeats` අඩු කිරීමේදී `findHighestReservedSeat(id)` ට වඩා අඩු කළ නොහැක (`409`).
   - `Showtimes.jsx` edit modal එක මෙම නීතිය කලින්ම පරිශීලකයාට warning banner එකකින් පෙන්වයි.
4. **Status Toggle (`PATCH /api/showtimes/{id}/status`):**
   - `{ "active": true/false }` යවයි (`UpdateShowtimeStatusRequest`).
   - දැනටමත් ආරම්භ වූ past showtime එකක් නැවත `active: true` කිරීමට උත්සාහ කළහොත් `400` return කරයි.
   - Deactivate හෝ Activate සාර්ථක වූ විට Kafka `cinema.catalog` snapshot එකද update වේ.
