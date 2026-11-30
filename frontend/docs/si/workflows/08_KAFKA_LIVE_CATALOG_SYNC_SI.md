# Workflow 08 — Kafka Live Catalog Sync (`cinema.catalog`)

## 1. User / System Trigger (ක්‍රියාව ආරම්භ වන අවස්ථා)
Cinema PostgreSQL තුළ පහත ඕනෑම වෙනසක් සිදු වූ විට `CatalogRefreshRequestedEvent(showtimeId)` publish වේ:
1. Movie update (`MovieService.updateMovie`) -> එම movie එකේ සියලුම showtimes.
2. Poster upload / replace / delete (`MoviePosterService`) -> එම movie එකේ සියලුම showtimes.
3. Showtime create / update / active status toggle (`ShowtimeService`).
4. Customer reservation `CONFIRMED` (`ReservationService.processReservation`).

---

## 2. System Sequence Diagram

```mermaid
sequenceDiagram
    participant Service as Movie / Poster / Showtime / Reservation Service
    participant DB as Cinema PostgreSQL
    participant Listener as CatalogAfterCommitListener
    participant Snap as CatalogSnapshotService
    participant Prod as CatalogKafkaProducer
    participant Kafka as Kafka Topic: cinema.catalog
    participant Fan as Fan Backend Consumer (Partner Repo - Intended)

    Service->>DB: Save changes in @Transactional
    Service->>Listener: publishEvent(CatalogRefreshRequestedEvent)
    Note over Service,Listener: Event waits until DB transaction actually COMMITS!
    DB-->>Service: Transaction COMMIT
    Listener->>Snap: @TransactionalEventListener(AFTER_COMMIT) -> buildSnapshot(showtimeId)
    Snap->>DB: REQUIRES_NEW read-only query (14 approved fields)
    Listener->>Prod: publishSnapshot(snapshot)
    Prod->>Kafka: Key=String.valueOf(showtimeId), Value=JSON (acks=all, idempotence=true)
    Kafka-->>Prod: Broker Ack (partition, offset)
    Kafka->>Fan: Fan consumer receives snapshot -> updates Fan local cache DB -> Fan UI
```

---

## 3. වැදගත් තාක්ෂණික තීරණ (Design & Ordering Safety)

1. **`TransactionPhase.AFTER_COMMIT` ඇයි?**
   - Transaction එක rollback වුවහොත් (උදා: showtime overlap 409 conflict), Kafka වෙත වැරදි message එකක් යෑම වළක්වයි!
   - Commit වූ පසු Kafka publish fail වුවහොත්, DB transaction roll back වූ බව නොපවසා error එක log කරයි (`CatalogAfterCommitListener.java` lines 88–95).
2. **Partition Key = `showtimeId`:**
   - එකම showtime එකක updates සැමවිටම එකම Kafka partition එකට යන බැවින් ordering preserve වේ.
3. **Out-of-order / Stale Snapshot Risk & Mitigation:**
   - Complete 14-field snapshot (`reservedSeats`, `availableSeats`, `price`, `active`, `title`, `posterUrl`) යවන නිසා Fan side එක partial delta patch කිරීම වෙනුවට සම්පූර්ණ snapshot replace/upsert කිරීම පහසුය.
   - gRPC startup sync හා Kafka live sync එකට ක්‍රියා කරන විට duplicate/older snapshot ආවොත් Cinema PostgreSQL / gRPC නැවත කියවීමෙන් state නිවැරදි කරගත හැක.
4. **Approved Topic vs Dev Test Topic:**
   - Production topic: `cinema.catalog` (`application.properties`: `app.kafka.catalog.topic=cinema.catalog`).
   - Dev connection test listener (`KafkaConnectionTestListener`): `cine.connection-test` (`@Profile("dev")`) — සමහර සටහන් වල `cine.catalog-test` ලෙස උදාහරණයට සඳහන් වුවද production catalog topic එක `cinema.catalog` ම පමණි.
