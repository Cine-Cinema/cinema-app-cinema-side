# Workflow 06 — Manager Reservation List, Detail View & Mark Paid

## 1. User Action (පරිශීලක ක්‍රියාව)
1. Manager `/reservations` පිටුවට පිවිස සියලුම customer reservations (All / Confirmed / Paid / Rejected tabs, Showtime filter, Sort, Search) බලයි.
2. **"Details"** click කර reservation UUID, customer, seats, total amount, created time (Colombo), සහ rejection reason පරීක්ෂා කරයි.
3. Customer සිනමා ශාලාවේ මුදල් ගෙවූ පසු, Manager **"Mark paid"** -> **"Yes, payment received"** confirm කරයි.

---

## 2. System Sequence Diagram

```mermaid
sequenceDiagram
    actor Manager
    participant Page as Reservations.jsx
    participant App as App.jsx
    participant API as api.js
    participant RC as ReservationController
    participant MRS as ManagerReservationService
    participant DB as PostgreSQL (reservation, reservation_seat)

    Manager->>Page: Open /reservations or click Refresh
    App->>API: GET /api/reservations (Bearer JWT)
    API->>RC: listReservations()
    RC->>MRS: Query newest-first + batch load seats & movie titles
    MRS->>DB: SELECT reservation + reservation_seat + showtime + movie
    DB-->>RC: 200 List<ManagerReservationResponse>
    RC-->>Page: Display table (desktop) or cards (mobile)

    Manager->>Page: Click "Mark paid" -> Confirm modal "Yes, payment received"
    Page->>App: onPay(reservation)
    App->>RC: PUT /api/reservations/{reservationId}/paid (Bearer JWT, empty body)
    RC->>MRS: @Transactional markAsPaid(reservationId)
    MRS->>DB: findByIdForUpdate(reservationId)
    alt Invalid UUID format
        MRS-->>Page: 400 "Reservation ID must be a valid UUID string"
    else Reservation not found
        MRS-->>Page: 404 "Reservation not found"
    else Status is REJECTED
        MRS-->>Page: 409 "Rejected reservations cannot be marked as paid"
    else Status is already PAID (Idempotent retry)
        MRS-->>RC: 200 ManagerReservationResponse (status=PAID, no duplicate write)
    else Status is CONFIRMED
        MRS->>DB: status = PAID -> saveAndFlush() -> COMMIT
        RC-->>App: 200 ManagerReservationResponse (status=PAID)
        App->>App: reload() refreshes committed reservations & dashboard revenue
    end
```

---

## 3. සැබෑ කේත විස්තර සහ ආරක්ෂක නීති

1. **Verified Manager-Only Backend Endpoints (`ReservationController.java`):**
   - `GET /api/reservations?showtimeId=&status=`
   - `GET /api/reservations/{reservationId}`
   - `PUT /api/reservations/{reservationId}/paid`
   - `SecurityConfig` හි `.anyRequest().authenticated()` නිසා valid manager JWT නොමැති නම් `401 Unauthorized` return වේ.
2. **Seats & Kafka Integrity:**
   - `PAID` බවට පත් කළ විට `reservation_seat` පේළි මකන්නේ **නැත** (ආසන තවදුරටත් වෙන් කර ඇත).
   - **Kafka Sync Note:** `PAID` status එක Kafka `reservation.results` වෙත publish කරන්නේ **නැත** (`NOT AGREED` in shared contract — `ReservationResultProducer` තවමත් `CONFIRMED` සහ `REJECTED` පමණක් යවයි). Fan app එකට payment status යැවීම අවශ්‍ය නම් පසුව වෙනම එකඟ වූ කොන්ත්‍රාත්තුවක් අවශ්‍ය වේ.
3. **CSV Export Formula Injection Mitigation (`Reservations.jsx` -> `safeCsvCell`):**
   - Customer name එකක් `=`, `+`, `@`, හෝ `-` වලින් ආරම්භ වුවහොත් Excel/LibreOffice formula එකක් ලෙස run වීම වැළැක්වීමට `'` prefix එකක් යොදා escape කරයි; filename එක `todayInColombo()` භාවිතා කරයි.
4. **Live Mode Honest State:**
   - `App.jsx` හි `payReservation()` කිසිවිටෙකත් browser memory එකේ පමණක් `PAID` ලෙස සටහන් නොකරයි; API සාර්ථක වූ පසු `await reload()` මඟින් PostgreSQL සත්‍ය දත්ත නැවත කියවයි.
