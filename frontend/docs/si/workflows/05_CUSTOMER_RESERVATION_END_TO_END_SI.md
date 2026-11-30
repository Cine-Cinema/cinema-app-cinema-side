# Workflow 05 — Customer Reservation End-to-End (Fan App -> Kafka -> Cinema DB -> Fan App)

> ⚠️ **වැදගත් සීමාව:** Fan frontend/backend කේතය **වෙනත් developer කෙනෙකුගේ repository එකක** පවතී (මෙම repo එකේ නැත). මෙහි දැක්වෙන Cinema-side Kafka consumer, DB locking සහ result producer 100% සැබෑ කේතය මත පදනම් වන අතර, Fan-side ක්‍රියාකාරිත්වය shared Kafka කොන්ත්‍රාත් අනුව **Intended / Partner-Owned** ලෙස සටහන් කර ඇත.

---

## 1. User Action (Customer on Fan App)
1. Movie Fan කෙනෙක් **Fan frontend** එකෙන් movie සහ showtime එක තෝරා, available seats click කර Book කරයි (Cinema Manager UI එකේ **නොවේ**).
2. Fan backend එක `PENDING` reservation එකක් සාදා UUID `reservationId` නිකුත් කර, Kafka `reservation.requests` topic එකට message එකක් යවයි.
3. Cinema backend එය validate කර `CONFIRMED` හෝ `REJECTED` තීරණය `reservation.results` වෙත ආපසු යවයි.

---

## 2. End-to-End Sequence Diagram

```mermaid
sequenceDiagram
    actor FanUser as Movie Fan
    participant FanUI as Fan Frontend (Partner Repo)
    participant FanBE as Fan Backend (Partner Repo)
    participant ReqTopic as Kafka: reservation.requests
    participant Consumer as Cinema: ReservationKafkaConsumer
    participant Service as Cinema: ReservationService
    participant DB as Cinema PostgreSQL
    participant ResTopic as Kafka: reservation.results
    participant CatTopic as Kafka: cinema.catalog

    FanUser->>FanUI: Select seats & Confirm Booking
    FanUI->>FanBE: POST booking request
    FanBE->>FanBE: Generate UUID & save local PENDING (Intended)
    FanBE->>ReqTopic: Key=reservationId, JSON ReservationRequest

    ReqTopic->>Consumer: receiveReservation(jsonMessage)
    Consumer->>Service: @Transactional processReservation(request)
    Service->>DB: Check findById(reservationId) (Idempotency)
    Service->>DB: findByIdForUpdate(showtimeId) [PESSIMISTIC_WRITE Lock]
    Service->>DB: Re-check reservationId + active + Asia/Colombo future + reserved seats
    alt Seat taken / Showtime inactive / Past / Invalid seat
        Service->>DB: Save reservation (status=REJECTED, reason=..., amount=0)
        Service-->>Consumer: ReservationResultResponse(REJECTED, reason)
    else All seats free & valid
        Service->>DB: Calculate price * seats -> Save reservation(CONFIRMED) + reservation_seat rows
        DB-->>Service: Transaction COMMIT
        Service->>CatTopic: AFTER_COMMIT publishes refreshed catalog snapshot
        Service-->>Consumer: ReservationResultResponse(CONFIRMED, null)
    end
    Consumer->>ResTopic: publishResult(Key=reservationId, CONFIRMED or REJECTED)
    ResTopic->>FanBE: Fan consumer updates local booking status (Intended)
    FanBE-->>FanUI: Customer sees CONFIRMED or REJECTED
```

---

## 3. Cinema Backend Verification & Concurrency Rules (`ReservationService.java`)

1. **Message Contract (`ReservationRequest.java`):**
   - `reservationId` (UUID string — Kafka message key ලෙසද භාවිතා වේ), `showtimeId`, `customerId`, `customerName`, `seatNumbers`.
   - **ආරක්ෂක නීතිය:** Fan backend වෙතින් `totalAmount` හෝ `price` පිළිගන්නේ නැත! Cinema `Showtime.getPrice() * seatNumbers.size()` ලෙස Cinema server එකම ගණනය කරයි.
2. **Race Condition & Double-Booking Protection (ද්විත්ව ආරක්ෂාව):**
   - **Transaction Lock:** `showtimeRepository.findByIdForUpdate(showtimeId)` මඟින් PostgreSQL row lock (`PESSIMISTIC_WRITE`) ගන්නා බැවින් එකම වේලාවේ Fan request දෙකක් ආවොත් එකක් අවසන් වන තුරු අනෙක බලා සිටී.
   - **Database Unique Constraint:** `reservation_seat` table හි `CONSTRAINT uq_showtime_seat UNIQUE (showtime_id, seat_number)` අතිරේක ආරක්ෂාවක් සපයයි.
3. **Duplicate UUID / Kafka Retry Idempotency (`resultFromExisting`):**
   - එකම `reservationId` නැවත ආවොත්:
     - Same `showtimeId`, `customerId`, `customerName`, සහ same `seatNumbers` නම්, අලුතින් book නොකර පෙර saved outcome එක ආපසු දෙයි.
     - දැනටමත් `PAID` නම්, `ReservationResultProducer` `reservation.results` වෙත `CONFIRMED` ලෙසම යවයි (approved Kafka contract හි `PAID` නොමැති නිසා).
     - වෙනත් showtime/customer/seats සඳහා එකම UUID භාවිත කළහොත් `REJECTED` return කරයි.
4. **Eventual Consistency & Consumer Flag:**
   - Fan app එකේ seat map එක `cinema.catalog` හරහා asynchronously update වන නිසා, සුළු ප්‍රමාදයකදී දෙදෙනෙකු එකම ආසනය click කළ හැක. එවැනි අවස්ථාවල Cinema PostgreSQL අවසන් තීරකයා වී දෙවැන්නා `REJECTED` කරයි.
   - `application.properties` හි `app.kafka.reservation.consumer-enabled=false` default බැවින් Kafka bookings process කිරීමට `--app.kafka.reservation.consumer-enabled=true` සමඟ backend start කළ යුතුය.
