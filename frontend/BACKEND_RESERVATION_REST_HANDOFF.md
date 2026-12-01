> **මෙම කොටස පරණ implementation එක විස්තර කරයි. වර්තමාන implementation සඳහා මෙහි සඳහන් updated workflow documentation බලන්න:**
> මෙම යෝජිත REST කොන්ත්‍රාත්තුව දැන් [ReservationController.java](../backend/src/main/java/com/cinemaapp/cinema/controller/ReservationController.java) සහ [ManagerReservationService.java](../backend/src/main/java/com/cinemaapp/cinema/service/ManagerReservationService.java) මඟින් **සම්පූර්ණයෙන් ක්‍රියාත්මක කර ඇත**.
> බලන්න: [docs/reference/API_ENDPOINT_REFERENCE_SI.md](../docs/reference/API_ENDPOINT_REFERENCE_SI.md) · [docs/workflows/13_RESERVATION_PAYMENT_SI.md](../docs/workflows/13_RESERVATION_PAYMENT_SI.md) · [docs/workflows/14_RESERVATION_CANCELLATION_SI.md](../docs/workflows/14_RESERVATION_CANCELLATION_SI.md)

---

# Backend handoff — Manager Reservation REST endpoints (proposed, NOT yet verified)

## Evidence & limitation

In the actual uploaded `Cine_Cinema_Complete_API_Tests.postman_collection.json`:

- `POST /api/dev/reservations` **exists for the development profile** to exercise `ReservationService.processReservation()`.
- A manager `GET /api/reservations` and a manager mark-as-paid route were **not present** in that collection.
- The provided `ReservationService.java` excerpt processes Kafka-compatible reservation requests, performs database locking, allocates `reservation_seat` rows, and returns a `ReservationResultResponse`; it does **not** expose a manager listing or mark-as-paid service method.
- The latest on-disk backend controller, entity, repository, security config and DTO classes are not available in this handoff. Check them first; the backend may already have added the endpoints since these documents.

## Proposed REST contract (approve before implementing)

1. `GET /api/reservations` — manager JWT required; response is a JSON array (or a paginated `{content:[...]}`) of read-only rows:

```json
[
  {
    "reservationId": "550e8400-e29b-41d4-a716-446655440000",
    "showtimeId": 6,
    "customerId": 25,
    "customerName": "John Silva",
    "seatNumbers": [1, 2],
    "totalAmount": 3000.00,
    "status": "CONFIRMED",
    "reason": null,
    "createdAt": "2026-11-27T10:00:00"
  }
]
```

  This is a **proposed example DTO**, not proof of an existing endpoint. Never expose raw JPA entities (risk of lazy recursion and leaking unrelated fields). Serve seats from `reservation_seat` using the reservation ID, not from the Fan DB. Sort newest first server-side. If many bookings are expected, prefer pagination; the current UI supports JSON array and Spring `content` pagination, but does not yet provide page navigation.

2. `PUT /api/reservations/{reservationId}/paid` — manager JWT required; body **none**, return 200 with updated reservation DTO or 204. Validate UUID, process atomically inside a Spring `@Transactional` service, look up the real Cinema reservation, permit transition only `CONFIRMED → PAID`; ensure already-PAID behavior is explicitly decided (ideally idempotent). Reject `REJECTED → PAID`. Use backend transactions, not a client status modification.

3. Access control: protected manager endpoints ONLY; unauthorized 401, forbidden 403; successful/failed payment action logged without logging secrets. Fan users must never use these manager endpoints.

4. Integrity: changing to PAID must **not release seats**. `ReservationService` already treats confirmed/paid as allocated. Preserve your existing Kafka contracts (reservation result topic currently promises `CONFIRMED/REJECTED`; do NOT silently add `PAID` to its event contract). Any payment status notification to the Fan app requires a separate agreed design.

5. Tests: login manager → list; 401 without JWT; mark confirmed as paid → read back PAID; rejected must fail; duplicate/retried mark-paid must not double charge; simultaneous managers cannot double-update; seats remain reserved and catalog numbers unchanged; invalid UUID; missing ID. Verify security configuration covers the controller.

## To implement accurately, provide these source files to the next ChatGPT lesson

`src/main/java/com/cinemaapp/cinema/entity/Reservation.java`, `ReservationSeat.java`, `enums/ReservationStatus.java`, `repository/ReservationRepository.java`, `ReservationSeatRepository.java`, the relevant `service/ReservationService.java`, and your current reservation-related controllers and `security/SecurityConfig.java` (without secrets). The implementation can then be tailored to your actual project and compiled and tested. Do not implement a second Kafka handler or change any shared Kafka/gRPC contract to make this React page work.
