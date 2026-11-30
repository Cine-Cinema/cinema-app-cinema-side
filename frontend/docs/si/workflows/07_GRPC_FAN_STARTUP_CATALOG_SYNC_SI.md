# Workflow 07 — Fan Backend Startup gRPC Catalog Sync (`CatalogService.ListShowtimes`)

> **තත්ත්වය:** Cinema-Side gRPC Server (`CatalogGrpcService.java`, port `9090`) සහ `catalog.proto` **සම්පූර්ණයෙන් IMPLEMENTED** වේ. Fan-side gRPC client එක වෙනත් repository එකේ ඇති **Partner-Owned / Intended** කොටසකි (එහි implementation තවම සම්පූර්ණ වී නොතිබිය හැක). React browser එක gRPC සමඟ සම්බන්ධ නොවේ.

---

## 1. ඇයි gRPC භාවිතා කරන්නේ? (Kafka සමඟ වෙනස)
- Fan backend එක අලුතින් start වන විට (හෝ Fan database එක හිස්ව ඇති විට), කලින් publish කළ Kafka `cinema.catalog` messages මග හැරී තිබිය හැක.
- එබැවින් Fan backend startup වලදී Cinema backend හි gRPC server (`:9090`) අමතා දැනට ඇති **සම්පූර්ණ showtimes ලැයිස්තුව** stream එකක් ලෙස ලබාගෙන Fan DB upsert කරගනී.

---

## 2. System Sequence Diagram

```mermaid
sequenceDiagram
    participant FanBE as Fan Backend (gRPC Client - Intended)
    participant Grpc as Cinema: CatalogGrpcService (:9090)
    participant Repo as Cinema: ShowtimeRepository
    participant Snap as Cinema: CatalogSnapshotService
    participant DB as Cinema PostgreSQL
    participant FanDB as Fan Local DB (Intended)

    Note over FanBE,Grpc: Fan backend starts up and syncs current catalog
    FanBE->>Grpc: ListShowtimes(ListShowtimesRequest {})
    Grpc->>Repo: findAll() -> sort showtimeIds ascending
    Repo->>DB: SELECT * FROM showtime
    loop For each showtimeId
        Grpc->>Snap: buildSnapshot(showtimeId) [Read-only REQUIRES_NEW]
        Snap->>DB: Read showtime, movie, cinema, movie_image, reservedSeats
        Grpc->>Grpc: convertToGrpcMessage() (BigDecimal -> toPlainString)
        Grpc-->>FanBE: Stream ShowtimeSnapshot (14 fields)
        FanBE->>FanDB: Upsert showtime & movie snapshot (Intended)
    end
    alt Error building any snapshot
        Grpc-->>FanBE: Status.INTERNAL ("Unable to stream cinema catalog")
        FanBE->>FanBE: Retry with backoff / keep existing cache (Intended)
    else All sent
        Grpc-->>FanBE: onCompleted()
    end
```

---

## 3. Kafka JSON vs Protobuf Wire Format වෙනස (`catalog.proto` vs `CatalogSnapshotService`)

| කාරණය | Kafka `cinema.catalog` (JSON) | gRPC `ShowtimeSnapshot` (Protobuf) |
|---|---|---|
| **Price Field Type** | JSON numeric (`BigDecimal`, උදා: `1500.00`) | Protobuf `string price = 9;` (`new BigDecimal(...).toPlainString()`, උදා: `"1500.00"`) — floating-point rounding වළක්වා ගැනීමට! |
| **Optional Fields** | JSON `null` (`description`, `posterUrl`) | Protobuf `optional string` (present when non-null) |
| **Reserved Seats** | JSON array `[1, 2]` | Protobuf `repeated int32 reserved_seats = 12;` |
| **Service Port** | Kafka `:9092` | `spring.grpc.server.port=9090`, `address=0.0.0.0` |

> **වැදගත්:** `backend/src/main/proto/catalog.proto` හි field numbers `1..14` wire format එකේ කොටසක් බැවින් කිසිවිටෙකත් වෙනස් නොකරන්න.
