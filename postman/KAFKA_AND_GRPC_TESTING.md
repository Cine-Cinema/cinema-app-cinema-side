# 🎬 Cine Cinema — Kafka & gRPC Testing Guide

> **Synchronized with current Cinema-Side source code.**  
> **Scope:** Apache Kafka topics (`cinema.catalog`, `reservation.requests`, `reservation.results`, `cine.connection-test`), Dev REST Kafka triggers, and the implemented gRPC `CatalogService` (`port 9090`).  
> **Verification Status:** `NOT LIVE VERIFIED` during this documentation update (derived directly from backend Java & `.proto` source code).

---

## Table of Contents

1. [Architecture Overview](#1-architecture-overview)
2. [Prerequisites & Configuration](#2-prerequisites--configuration)
3. [Kafka CLI Testing from Docker (`cine-kafka`)](#3-kafka-cli-testing-from-docker-cine-kafka)
4. [Testing `cinema.catalog` (Dev REST Endpoints & Automatic Sync)](#4-testing-cinemacatalog-dev-rest-endpoints--automatic-sync)
5. [Testing `reservation.requests` & `reservation.results` (CREATE & CANCEL)](#5-testing-reservationrequests--reservationresults-create--cancel)
6. [Testing Implemented gRPC `CatalogService` (Port 9090)](#6-testing-implemented-grpc-catalogservice-port-9090)
7. [Feature Flags & Startup Modes](#7-feature-flags--startup-modes)
8. [සිංහල සාරාංශය (Sinhala Summary)](#8-සිංහල-සාරාංශය-sinhala-summary)

---

## 1. Architecture Overview

The Cinema-Side backend (`server.port=8082`) uses three communication channels — do **not** confuse Kafka/gRPC methods with REST endpoints:

| Channel | Protocol / Transport | Port / Broker | Purpose |
|---|---|---|---|
| **Manager REST API** | HTTP/JSON (JWT Bearer) | `8082` | Cinema profile, movies, posters, showtimes, reservations, AI chatbot, dev tools |
| **Event Streaming** | Apache Kafka (`cine-kafka`) | `9092` (`KAFKA_BOOTSTRAP_SERVERS`) | Real-time `cinema.catalog` snapshots, incoming `reservation.requests` (CREATE/CANCEL), outgoing `reservation.results` |
| **Catalog Reconciliation** | gRPC (`CatalogService`) | `9090` (`spring.grpc.server.port`) | Read-only server-streaming `ListShowtimes` RPC returning `ShowtimeSnapshot` protobuf messages |

---

## 2. Prerequisites & Configuration

| Component | Configuration Source | Notes |
|---|---|---|
| **PostgreSQL** | `docker-compose.yml` (`cine-cinema-postgres`, port `5432`) | Required by backend, `CatalogSnapshotService`, `CatalogGrpcService`, and `ReservationService` |
| **Apache Kafka** | `compose.kafka.yml` (`cine-kafka`, port `9092`) | Requires `KAFKA_LAN_HOST` and `KAFKA_BOOTSTRAP_SERVERS` in root `.env` (`KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"`) |
| **Cinema Profile ID** | `application.properties`: `app.catalog.cinema-profile-id=${CINEMA_PROFILE_ID}` | Required by `CatalogSnapshotService.buildSnapshot()` for live Kafka snapshots and gRPC `ListShowtimes` |
| **JWT Token** | `POST {{baseUrl}}/api/auth/login` | Required for all `/api/dev/*` REST trigger endpoints |

### Cross-Computer LAN IP Note

Do **not** assume previous LAN IP addresses (`10.20.11.179` / `10.20.11.143`) are always valid on a different Wi-Fi/LAN network:
- For **local single-machine testing**, use `localhost:9092` (Kafka) and `localhost:9090` (gRPC), and set `baseUrl = http://localhost:8082` in Postman.
- For **cross-computer testing with the Fan Side**, check the Cinema computer's current LAN IP (`hostname -I`) and manually update `KAFKA_LAN_HOST`, `KAFKA_BOOTSTRAP_SERVERS`, and Postman `grpcTarget` (`<CINEMA_LAN_IP>:9090`).

---

## 3. Kafka CLI Testing from Docker (`cine-kafka`)

### 3.1 Verify Container and Access Shell

```bash
docker ps | grep cine-kafka
docker exec -it cine-kafka bash
```

### 3.2 List & Create Required Topics

`compose.kafka.yml` disables automatic topic creation (`KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"`). Create any missing topics inside `cine-kafka`:

```bash
kafka-topics --bootstrap-server localhost:9092 --list

kafka-topics --bootstrap-server localhost:9092 --create --topic cinema.catalog --partitions 1 --replication-factor 1
kafka-topics --bootstrap-server localhost:9092 --create --topic reservation.requests --partitions 1 --replication-factor 1
kafka-topics --bootstrap-server localhost:9092 --create --topic reservation.results --partitions 1 --replication-factor 1
kafka-topics --bootstrap-server localhost:9092 --create --topic cine.connection-test --partitions 1 --replication-factor 1
```

### 3.3 Consume `cinema.catalog`

```bash
kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic cinema.catalog \
  --from-beginning \
  --property print.key=true \
  --property print.null.values=true \
  --property key.separator=" => "
```

*(Note: `--property print.null.values=true` is useful if `app.kafka.catalog.deletion-tombstone-enabled=true` and you want to observe deletion tombstone records `showtimeId => null`.)*

### 3.4 Consume `reservation.results`

```bash
kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic reservation.results \
  --from-beginning \
  --property print.key=true \
  --property key.separator=" => "
```

### 3.5 Test Connection via `cine.connection-test` (`DEV ONLY`)

Requires `--spring.profiles.active=dev` (`KafkaConnectionTestListener` uses `@Profile("dev")`, consumer group `cinema-dev-connection-test-v1`):

```bash
kafka-console-producer --bootstrap-server localhost:9092 --topic cine.connection-test
```

Type a message and check Spring Boot logs for:
`KAFKA TEST MESSAGE RECEIVED: <your message>`

---

## 4. Testing `cinema.catalog` (Dev REST Endpoints & Automatic Sync)

### 4.1 Automatic Catalog Synchronization (`IMPLEMENTED`)

`CatalogAfterCommitListener` (`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`) automatically publishes updated 14-field snapshots via `CatalogKafkaProducer` after successful PostgreSQL commits for:
- Showtime creation, full update, status toggle, and ticket price `PATCH`
- Movie metadata update and movie archive (`active=false` on showtimes)
- Movie poster upload, replacement, and deletion
- Reservation confirmation (`ReservationService`) and cancellation (`ReservationCancellationService`)
- Permanent showtime deletion / movie purge (`CatalogShowtimeDeletedEvent` -> deletion tombstone only if `app.kafka.catalog.deletion-tombstone-enabled=true`)

`CatalogKafkaProducer` uses `acks=all`, `enable.idempotence=true`, `send-timeout-seconds=5`, and retries transient broker errors once (max 2 attempts).

### 4.2 Manual Snapshot Publish via Postman (`DEV ONLY`)

- **Endpoint:** `POST {{baseUrl}}/api/dev/catalog/publish` (`@Profile("dev")`, JWT required)
- **Postman Request:** `09 - Development-Only APIs (DEV PROFILE)` -> `Publish Catalog Snapshot`
- **Approved 14-Field Snapshot Payload:**

```json
{
    "cinemaName": "Test Cinema",
    "movieId": 1,
    "title": "Test Movie",
    "description": "Approved 14-field catalog snapshot",
    "posterUrl": null,
    "showtimeId": 1,
    "showDate": "2026-12-15",
    "showTime": "10:00",
    "price": 1500.00,
    "totalSeats": 100,
    "seatsPerRow": 10,
    "reservedSeats": [],
    "availableSeats": 100,
    "active": true
}
```

### 4.3 Live DB Snapshot Publish via Postman (`DEV ONLY` — `IMPLEMENTED`)

- **Endpoint:** `POST {{baseUrl}}/api/dev/catalog/publish-live/{{showtimeId}}` (`@Profile("dev")`, JWT required)
- **Postman Request:** `09 - Development-Only APIs (DEV PROFILE)` -> `Publish Live Catalog Snapshot from DB (DEV ONLY)`
- **Behavior:** Reads committed Cinema/Movie/Poster/Showtime/ReservedSeats from PostgreSQL via `CatalogSnapshotService.buildSnapshot(showtimeId)` and publishes the 14-field JSON snapshot to `cinema.catalog`.
- **Expected `200 OK` Response:**

```json
{
    "result": "PUBLISHED",
    "showtimeId": 1,
    "topic": "cinema.catalog"
}
```

- **Effective `active` Calculation:** `CatalogSnapshotService` computes `"active"` as:
  `showtime.isActive() && !movie.isArchived() && now.isBefore(showStart)`.

---

## 5. Testing `reservation.requests` & `reservation.results` (CREATE & CANCEL)

`ReservationKafkaConsumer` (`groupId=cinema-reservation-service`) has `autoStartup=${app.kafka.reservation.consumer-enabled:false}` — it is **disabled by default**.

### 5.1 Producing a `CREATE` Reservation Message

Start backend with `--app.kafka.reservation.consumer-enabled=true`.  
In `kafka-console-producer --bootstrap-server localhost:9092 --topic reservation.requests --property parse.key=true --property key.separator="|"`:

```text
550e8400-e29b-41d4-a716-446655440000|{"action":"CREATE","reservationId":"550e8400-e29b-41d4-a716-446655440000","showtimeId":1,"customerId":1,"customerName":"Test Customer","seatNumbers":[1,2],"expectedPrice":1500.00}
```

- `action` is optional (messages without `"action"` default to `"CREATE"` for backward compatibility).
- `expectedPrice` is optional (`BigDecimal`); when supplied, mismatches with authoritative `showtime.price` produce `REJECTED`.

**Result published to `reservation.results`:**
```json
{
  "reservationId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "CONFIRMED",
  "reason": null
}
```
*(If a `PAID` reservation's CREATE message is redelivered, `ReservationResultProducer` outputs `"status": "CONFIRMED"` to preserve the Fan booking contract.)*

### 5.2 Producing a `CANCEL` Reservation Message

Requires **both** flags enabled:
`--app.kafka.reservation.consumer-enabled=true --app.kafka.reservation.kafka-cancellation-enabled=true`

*(If `kafka-cancellation-enabled` is `false`, `ReservationKafkaConsumer` logs a warning and safely ignores `CANCEL` messages.)*

```text
550e8400-e29b-41d4-a716-446655440000|{"action":"CANCEL","reservationId":"550e8400-e29b-41d4-a716-446655440000","customerId":1,"cancellationReason":"Customer requested refund before show"}
```

**Cancellation result published to `reservation.results` (`ReservationCancellationResult`):**
```json
{
  "reservationId": "550e8400-e29b-41d4-a716-446655440000",
  "action": "CANCEL",
  "outcome": "ACCEPTED",
  "status": "CANCELLED",
  "reason": "Customer requested refund before show",
  "releasedSeats": [1, 2],
  "cancelledAt": "2026-12-01T11:30:00"
}
```

- Notice: `outcome` (`"ACCEPTED"` or `"REJECTED"`) indicates whether cancellation succeeded, while `status` reflects the authoritative Cinema DB status (`CANCELLED`, `CONFIRMED`, `PAID`, or `REJECTED`).
- For local REST testing without Kafka, use `POST {{baseUrl}}/api/dev/reservations/{reservationId}/cancel` (`DEV ONLY`, see Postman Folder 07).

---

## 6. Testing Implemented gRPC `CatalogService` (Port 9090)

gRPC catalog synchronization is **IMPLEMENTED** (`CatalogGrpcService` + `backend/src/main/proto/catalog.proto` + `spring-boot-starter-grpc-server`).

### 6.1 Proto Contract Details

- **File:** `backend/src/main/proto/catalog.proto`
- **Package:** `cinecinema.catalog.v1`
- **Service:** `CatalogService`
- **RPC:** `rpc ListShowtimes(ListShowtimesRequest) returns (stream ShowtimeSnapshot);`
- **Server Port:** `9090` (`spring.grpc.server.port=9090`, `spring.grpc.server.address=0.0.0.0`)
- **Behavior:** Read-only server-streaming RPC. Queries all showtimes sorted by `id`, calls `CatalogSnapshotService.buildSnapshot(showtimeId)` for each, and streams `ShowtimeSnapshot` messages (14 fields including `price` as plain decimal string e.g. `"1500.00"` and effective `active`). Does not mutate PostgreSQL or publish to Kafka.

### 6.2 Testing with `grpcurl`

Run from the repository root (`~/Desktop/Cine Cinema/cinema-app-cinema-side`), passing the `.proto` file explicitly:

```bash
# Call ListShowtimes RPC (plaintext) on local machine:
grpcurl -plaintext \
  -import-path backend/src/main/proto \
  -proto catalog.proto \
  -d '{}' \
  localhost:9090 \
  cinecinema.catalog.v1.CatalogService/ListShowtimes
```

If gRPC server reflection is active in your Spring Boot starter build, you can also inspect services:
```bash
grpcurl -plaintext localhost:9090 list
grpcurl -plaintext localhost:9090 describe cinecinema.catalog.v1.CatalogService
```

### 6.3 Testing with Postman Desktop (gRPC Request)

1. In Postman Desktop, click **New** -> **gRPC** (do **not** put a gRPC request inside the REST HTTP collection).
2. Enter server URL: `{{grpcTarget}}` (`localhost:9090`, or `<CINEMA_LAN_IP>:9090` from another computer).
3. Click **Service definition** -> **Import a .proto file** -> select:
   `backend/src/main/proto/catalog.proto`.
4. Choose method: **`CatalogService / ListShowtimes`**.
5. Message payload: `{}`.
6. Click **Invoke** — Postman streams each `ShowtimeSnapshot` message returned by the Cinema backend.

---

## 7. Feature Flags & Startup Modes

| Mode | Gradle Command | Dev REST Endpoints | `ReservationKafkaConsumer` | `CANCEL` over Kafka | Tombstones |
|---|---|---|---|---|---|
| **Normal** | `./gradlew bootRun` | ❌ (404) | ❌ Disabled | ❌ Disabled | ❌ Disabled |
| **Dev Only** | `./gradlew bootRun --args='--spring.profiles.active=dev'` | ✅ Active | ❌ Disabled | ❌ Disabled | ❌ Disabled |
| **Dev + Reservation Consumer** | `./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true'` | ✅ Active | ✅ Active (CREATE) | ❌ Disabled | ❌ Disabled |
| **Full Dev + Kafka Cancel** | `./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true --app.kafka.reservation.kafka-cancellation-enabled=true'` | ✅ Active | ✅ Active | ✅ Active | Optional (`--app.kafka.catalog.deletion-tombstone-enabled=true`) |

> Note: Run all `./gradlew` commands inside the `backend/` directory.

---

## 8. සිංහල සාරාංශය (Sinhala Summary)

### Kafka Catalog Synchronization (`cinema.catalog`)
දැන් **Automatic Catalog Synchronization** සහ `POST /api/dev/catalog/publish-live/{showtimeId}` යන දෙකම backend එකේ සම්පූර්ණයෙන්ම implement කර ඇත. Showtime එකක් create/update/status toggle/ticket price PATCH කළ විට, Movie එකක් update/archive කළ විට, Poster එකක් upload/replace/delete කළ විට, හෝ Reservation එකක් confirm/cancel කළ විට `CatalogAfterCommitListener` මඟින් DB transaction commit වූ පසු ස්වයංක්‍රීයව 14-field snapshot එක `cinema.catalog` topic එකට publish කරයි. Showtime delete/purge කළ විට tombstone null payload යැවීම `app.kafka.catalog.deletion-tombstone-enabled` flag එකෙන් ආරක්ෂිතව පාලනය කෙරේ.

### Kafka Reservation Flow (`reservation.requests` සහ `reservation.results`)
`ReservationKafkaConsumer` දැන් `CREATE` පමණක් නොව `CANCEL` පණිවිඩ ද හසුරුවයි. Fan side එකෙන් එවන `CREATE` request වල optional `expectedPrice` ඇත්නම් showtime එකේ වත්මන් මිල සමඟ සසඳා stale price booking වළක්වයි. `CANCEL` පණිවිඩ සක්‍රීය වන්නේ `app.kafka.reservation.kafka-cancellation-enabled=true` කළ විට පමණක් වන අතර, ප්‍රතිඵල `ReservationResultProducer` හරහා `reservation.results` වෙත යවයි (`outcome: ACCEPTED/REJECTED` සහ authoritative `status`).

### gRPC `CatalogService` (Port 9090)
පෙර සැලසුම් කර තිබූ **gRPC Catalog Synchronization** දැන් `backend/src/main/proto/catalog.proto` සහ `CatalogGrpcService` මඟින් සම්පූර්ණයෙන්ම implement කර ඇත (`port 9090`). Fan backend එක ආරම්භ වන විට හෝ reconciliation සඳහා `CatalogService.ListShowtimes` server-streaming RPC එක invoke කර සියලුම showtimes ලබාගත හැක. මෙය read-only සේවාවක් වන අතර PostgreSQL හෝ Kafka වෙනස් නොකරයි. Testing සඳහා `grpcurl` හෝ Postman gRPC client (`catalog.proto` import කර `localhost:9090` වෙත) භාවිතා කළ හැක.
