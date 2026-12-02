# 🎬 Cine Cinema — Kafka & gRPC Testing Guide

> **Synchronized with current Cinema-Side source code.**  
> **Scope:** Apache Kafka topics (`cinema.catalog`, `reservation.requests`, `reservation.results`, `cine.connection-test`), Dev REST Kafka triggers, Postman AsyncAPI Kafka Spec (`postman/Cine_Cinema_Kafka.asyncapi.yaml`), and the implemented gRPC `CatalogService` (`port 9090`, `postman/catalog.proto`).  
> **Verification Status:** `NOT LIVE VERIFIED` during this documentation update (derived directly from backend Java & `.proto` source code).

---

## Table of Contents

1. [Architecture Overview](#1-architecture-overview)
2. [Prerequisites & Configuration](#2-prerequisites--configuration)
3. [Kafka Testing Directly in Postman (AsyncAPI Spec)](#3-kafka-testing-directly-in-postman-asyncapi-spec)
4. [Kafka CLI Testing from Docker (`cine-kafka`)](#4-kafka-cli-testing-from-docker-cine-kafka)
5. [Testing `cinema.catalog` (Dev REST Endpoints & Automatic Sync)](#5-testing-cinemacatalog-dev-rest-endpoints--automatic-sync)
6. [Testing `reservation.requests` & `reservation.results` (CREATE & CANCEL)](#6-testing-reservationrequests--reservationresults-create--cancel)
7. [Testing Implemented gRPC `CatalogService` (Port 9090)](#7-testing-implemented-grpc-catalogservice-port-9090)
8. [Feature Flags & Startup Modes](#8-feature-flags--startup-modes)
9. [සිංහල සාරාංශය (Sinhala Summary)](#9-සිංහල-සාරාංශය-sinhala-summary)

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

## 3. Kafka Testing Directly in Postman (AsyncAPI Spec)

Postman supports native Apache Kafka Producer & Consumer requests generated directly from the AsyncAPI 2.6.0 spec provided in `postman/Cine_Cinema_Kafka.asyncapi.yaml` (no Kafka REST Proxy required).

### 3.1 Import & Generate the Native Postman Kafka Collection

1. Ensure Docker Kafka (`cine-kafka` on port `9092`) is running and topics exist (see Section 4.2).
2. In Postman Desktop, click **Import (`Ctrl+O`)** -> select `postman/Cine_Cinema_Kafka.asyncapi.yaml`.
3. Open **Specs** in the left sidebar -> select **Cine Cinema - Kafka Event Streaming API**.
4. Click **Generate Collection** (top-right) -> name it `Cine Cinema - Kafka Tests`.
5. Postman automatically generates **4 Kafka requests** connected to `localhost:9092`:
   - `cinema.catalog` (**Consumer**): Reads 15-field `CatalogSnapshot` messages.
   - `reservation.requests` (**Producer**): Publishes `CREATE` or `CANCEL` JSON requests (set Message Key = the `reservationId` UUID).
   - `reservation.results` (**Consumer**): Reads `CONFIRMED`/`REJECTED` booking decisions and `CANCEL` outcome messages.
   - `cine.connection-test` (**Producer**, `dev` profile): Sends a plain-text test string to `KafkaConnectionTestListener`.

### 3.2 Recommended Bounded-Consume & Script Settings in Postman

Because Kafka topics are continuous streams, configure **Stop Conditions** on Postman Kafka Consumer requests (`cinema.catalog` and `reservation.results`):
- Set **Max messages** (e.g., `1`–`10`) or **Timeout / Idle duration** (e.g., `10s`) so Consumer tests complete automatically instead of waiting forever.
- Example **On message** / **After consume** assertion script for `cinema.catalog`:
  ```javascript
  pm.test('Catalog snapshot has 15 required fields', function () {
      const payload = pm.message.json();
      pm.expect(payload).to.have.property('cinemaName');
      pm.expect(payload).to.have.property('movieId');
      pm.expect(payload).to.have.property('title');
      pm.expect(payload).to.have.property('durationMinutes');
      pm.expect(payload).to.have.property('showtimeId');
      pm.expect(payload).to.have.property('showDate');
      pm.expect(payload).to.have.property('showTime');
      pm.expect(payload).to.have.property('price');
      pm.expect(payload).to.have.property('totalSeats');
      pm.expect(payload).to.have.property('seatsPerRow');
      pm.expect(payload).to.have.property('reservedSeats');
      pm.expect(payload).to.have.property('availableSeats');
      pm.expect(payload).to.have.property('active');
  });
  ```
- Example **On message** assertion script for `reservation.results`:
  ```javascript
  pm.test('Reservation result has valid reservationId and status', function () {
      const payload = pm.message.json();
      pm.expect(payload).to.have.property('reservationId');
      pm.expect(payload.status).to.be.oneOf(['CONFIRMED', 'REJECTED', 'PAID', 'CANCELLED']);
  });
  ```

---

## 4. Kafka CLI Testing from Docker (`cine-kafka`)

### 4.1 Verify Container and Access Shell

```bash
docker ps | grep cine-kafka
docker exec -it cine-kafka bash
```

### 4.2 List & Create Required Topics

`compose.kafka.yml` disables automatic topic creation (`KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"`). Create any missing topics inside `cine-kafka`:

```bash
kafka-topics --bootstrap-server localhost:9092 --list

kafka-topics --bootstrap-server localhost:9092 --create --topic cinema.catalog --partitions 1 --replication-factor 1
kafka-topics --bootstrap-server localhost:9092 --create --topic reservation.requests --partitions 1 --replication-factor 1
kafka-topics --bootstrap-server localhost:9092 --create --topic reservation.results --partitions 1 --replication-factor 1
kafka-topics --bootstrap-server localhost:9092 --create --topic cine.connection-test --partitions 1 --replication-factor 1
```

### 4.3 Consume `cinema.catalog`

```bash
kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic cinema.catalog \
  --from-beginning \
  --property print.key=true \
  --property print.null.values=true \
  --property key.separator=" => "
```

*(Note: `--property print.null.values=true` is useful if `app.kafka.catalog.deletion-tombstone-enabled=true` and you want to observe deletion tombstone records `showtimeId => null`.)*

### 4.4 Consume `reservation.results`

```bash
kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic reservation.results \
  --from-beginning \
  --property print.key=true \
  --property key.separator=" => "
```

### 4.5 Test Connection via `cine.connection-test` (`DEV ONLY`)

Requires `--spring.profiles.active=dev` (`KafkaConnectionTestListener` uses `@Profile("dev")`, consumer group `cinema-dev-connection-test-v1`):

```bash
kafka-console-producer --bootstrap-server localhost:9092 --topic cine.connection-test
```

Type a message and check Spring Boot logs for:
`KAFKA TEST MESSAGE RECEIVED: <your message>`

---

## 5. Testing `cinema.catalog` (Dev REST Endpoints & Automatic Sync)

### 5.1 Automatic Catalog Synchronization (`IMPLEMENTED`)

`CatalogAfterCommitListener` (`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`) automatically publishes updated 15-field snapshots via `CatalogKafkaProducer` after successful PostgreSQL commits for:
- Showtime creation, full update, status toggle, and ticket price `PATCH`
- Movie metadata update and movie archive (`active=false` on showtimes)
- Movie poster upload, replacement, and deletion
- Reservation confirmation (`ReservationService`) and cancellation (`ReservationCancellationService`)
- Permanent showtime deletion / movie purge (`CatalogShowtimeDeletedEvent` -> deletion tombstone only if `app.kafka.catalog.deletion-tombstone-enabled=true`)

`CatalogKafkaProducer` uses `acks=all`, `enable.idempotence=true`, `send-timeout-seconds=5`, and retries transient broker errors once (max 2 attempts).

### 5.2 Manual Snapshot Publish via Postman (`DEV ONLY`)

- **Endpoint:** `POST {{baseUrl}}/api/dev/catalog/publish` (`@Profile("dev")`, JWT required)
- **Postman Request:** `09 - Development-Only APIs (DEV PROFILE)` -> `Publish Catalog Snapshot`
- **Approved 15-Field Snapshot Payload:**

```json
{
    "cinemaName": "Test Cinema",
    "movieId": 1,
    "title": "Test Movie",
    "durationMinutes": 120,
    "description": "Approved 15-field catalog snapshot",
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

### 5.3 Live DB Snapshot Publish via Postman (`DEV ONLY` — `IMPLEMENTED`)

- **Endpoint:** `POST {{baseUrl}}/api/dev/catalog/publish-live/{{showtimeId}}` (`@Profile("dev")`, JWT required)
- **Postman Request:** `09 - Development-Only APIs (DEV PROFILE)` -> `Publish Live Catalog Snapshot from DB (DEV ONLY)`
- **Behavior:** Reads committed Cinema/Movie/Poster/Showtime/ReservedSeats from PostgreSQL via `CatalogSnapshotService.buildSnapshot(showtimeId)` and publishes the 15-field JSON snapshot to `cinema.catalog`.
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

## 6. Testing `reservation.requests` & `reservation.results` (CREATE & CANCEL)

`ReservationKafkaConsumer` (`groupId=cinema-reservation-service`) has `autoStartup=${app.kafka.reservation.consumer-enabled:false}` — it is **disabled by default**.

### 6.1 Producing a `CREATE` Reservation Message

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

### 6.2 Producing a `CANCEL` Reservation Message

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

## 7. Testing Implemented gRPC `CatalogService` (Port 9090)

gRPC catalog synchronization is **IMPLEMENTED** (`CatalogGrpcService` + `backend/src/main/proto/catalog.proto` + `spring-boot-starter-grpc-server`). A synced copy of the schema is also included in `postman/catalog.proto` so the `postman/` folder is self-contained when imported into Postman.

### 7.1 Proto Contract Details

- **Files:** `backend/src/main/proto/catalog.proto` (source of truth) and `postman/catalog.proto` (synced copy for Postman import)
- **Package:** `cinecinema.catalog.v1`
- **Service:** `CatalogService`
- **RPC:** `rpc ListShowtimes(ListShowtimesRequest) returns (stream ShowtimeSnapshot);`
- **Server Port:** `9090` (`spring.grpc.server.port=9090`, `spring.grpc.server.address=0.0.0.0`)
- **Behavior:** Read-only server-streaming RPC. Queries all showtimes sorted by `id`, calls `CatalogSnapshotService.buildSnapshot(showtimeId)` for each, and streams `ShowtimeSnapshot` messages (15 fields including `price` as plain decimal string e.g. `"1500.00"`, `duration_minutes`, and effective `active`). Does not mutate PostgreSQL or publish to Kafka.

### 7.2 Testing with `grpcurl`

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

### 7.3 Testing with Postman Desktop (gRPC Request + Test Script)

1. In Postman Desktop, click **New** -> **gRPC** (or click **Import (`Ctrl+O`)** -> select `postman/catalog.proto` to register it in your workspace APIs).
2. Enter server URL: `{{grpcTarget}}` (`localhost:9090`, or `<CINEMA_LAN_IP>:9090` from another computer). Keep TLS turned **off** (plaintext local server).
3. Click **Service definition** -> **Import a .proto file** -> choose `postman/catalog.proto` (or `backend/src/main/proto/catalog.proto`). *(If gRPC reflection is active on the server, you can also pick **Use Server Reflection**).*
4. Select method: **`CatalogService / ListShowtimes`**.
5. Message payload: `{}`.
6. Optional **Scripts -> After response** test assertions (paste into the gRPC request's Scripts tab):
   ```javascript
   pm.test('gRPC status code is 0 OK', function () {
       pm.response.to.have.statusCode(0);
   });

   pm.test('Streamed ShowtimeSnapshot messages have valid schema', function () {
       const messages = pm.response.messages.all();
       pm.expect(messages).to.be.an('array');
       if (messages.length > 0) {
           const snap = messages[0].data;
           pm.expect(snap).to.have.property('cinema_name');
           pm.expect(snap).to.have.property('movie_id');
           pm.expect(snap).to.have.property('title');
           pm.expect(snap).to.have.property('showtime_id');
           pm.expect(snap).to.have.property('show_date');
           pm.expect(snap).to.have.property('show_time');
           pm.expect(snap).to.have.property('price');
           pm.expect(snap.price).to.match(/^\d+\.\d{2}$/);
           pm.expect(snap).to.have.property('total_seats');
           pm.expect(snap).to.have.property('seats_per_row');
           pm.expect(snap).to.have.property('available_seats');
           pm.expect(snap).to.have.property('active');
           pm.expect(snap).to.have.property('duration_minutes');
       }
   });
   ```
7. Click **Invoke** — Postman streams each `ShowtimeSnapshot` message returned by the Cinema backend and runs the assertions once the stream finishes.
8. Click **Save** to save the gRPC request into a Postman gRPC/multi-protocol collection in your workspace.

---

## 8. Feature Flags & Startup Modes

| Mode | Gradle Command | Dev REST Endpoints | `ReservationKafkaConsumer` | `CANCEL` over Kafka | Tombstones |
|---|---|---|---|---|---|
| **Normal** | `./gradlew bootRun` | ❌ (404) | ❌ Disabled | ❌ Disabled | ❌ Disabled |
| **Dev Only** | `./gradlew bootRun --args='--spring.profiles.active=dev'` | ✅ Active | ❌ Disabled | ❌ Disabled | ❌ Disabled |
| **Dev + Reservation Consumer** | `./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true'` | ✅ Active | ✅ Active (CREATE) | ❌ Disabled | ❌ Disabled |
| **Full Dev + Kafka Cancel** | `./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true --app.kafka.reservation.kafka-cancellation-enabled=true'` | ✅ Active | ✅ Active | ✅ Active | Optional (`--app.kafka.catalog.deletion-tombstone-enabled=true`) |

> Note: Run all `./gradlew` commands inside the `backend/` directory.

---

## 9. සිංහල සාරාංශය (Sinhala Summary)

### Kafka Catalog Synchronization (`cinema.catalog`)
දැන් **Automatic Catalog Synchronization** සහ `POST /api/dev/catalog/publish-live/{showtimeId}` යන දෙකම backend එකේ සම්පූර්ණයෙන්ම implement කර ඇත. Showtime එකක් create/update/status toggle/ticket price PATCH කළ විට, Movie එකක් update/archive කළ විට, Poster එකක් upload/replace/delete කළ විට, හෝ Reservation එකක් confirm/cancel කළ විට `CatalogAfterCommitListener` මඟින් DB transaction commit වූ පසු ස්වයංක්‍රීයව 15-field snapshot එක (`durationMinutes` ඇතුළුව) `cinema.catalog` topic එකට publish කරයි. Postman තුළ සෘජුවම Kafka Producers/Consumers සෑදීමට `postman/Cine_Cinema_Kafka.asyncapi.yaml` file එක Import කර Spec Hub -> **Generate Collection** භාවිතා කරන්න.

### Kafka Reservation Flow (`reservation.requests` සහ `reservation.results`)
`ReservationKafkaConsumer` දැන් `CREATE` පමණක් නොව `CANCEL` පණිවිඩ ද හසුරුවයි. Fan side එකෙන් එවන `CREATE` request වල optional `expectedPrice` ඇත්නම් showtime එකේ වත්මන් මිල සමඟ සසඳා stale price booking වළක්වයි. `CANCEL` පණිවිඩ සක්‍රීය වන්නේ `app.kafka.reservation.kafka-cancellation-enabled=true` කළ විට පමණක් වන අතර, ප්‍රතිඵල `ReservationResultProducer` හරහා `reservation.results` වෙත යවයි (`outcome: ACCEPTED/REJECTED` සහ authoritative `status`).

### gRPC `CatalogService` (Port 9090)
පෙර සැලසුම් කර තිබූ **gRPC Catalog Synchronization** දැන් `backend/src/main/proto/catalog.proto` සහ `CatalogGrpcService` මඟින් සම්පූර්ණයෙන්ම implement කර ඇත (`port 9090`). Fan backend එක ආරම්භ වන විට හෝ reconciliation සඳහා `CatalogService.ListShowtimes` server-streaming RPC එක invoke කර සියලුම showtimes ලබාගත හැක. මෙය read-only සේවාවක් වන අතර PostgreSQL හෝ Kafka වෙනස් නොකරයි. Testing සඳහා `grpcurl` හෝ Postman gRPC client (`catalog.proto` import කර `localhost:9090` වෙත) භාවිතා කළ හැක.
