# Workflow 10 — සම්පූර්ණ ව්‍යාපෘති කතාව (Day-in-the-Life Full Project Story)

මෙම ලේඛනයෙන් සාමාන්‍ය දවසක උදේ සිට රාත්‍රී දක්වා **Cinema Manager**, **Movie Fan (Customer)**, සහ **Cinema Front-Desk Staff** යන සියලු දෙනා Cine Cinema පද්ධතිය භාවිතා කරන ආකාරය එකම කතාවක් ලෙස ඉගෙන ගනිමු.

---

## 1. පද්ධති සම්බන්ධතා සිතියම (End-to-End Architecture)

```mermaid
flowchart TB
    subgraph CinemaSide["Cinema Side (Verified Implementation)"]
        UI["Cinema React UI (:5173)"]
        REST["Cinema Spring Boot REST (:8082)"]
        GRPC["Cinema gRPC Server (:9090)"]
        DB[("Cinema PostgreSQL (:5432)")]
        UI <-->|"Sync REST + JWT (/api)"| REST
        REST <-->|"Transactional SQL/JPA"| DB
        GRPC -->|"Read-only Stream"| DB
    end

    subgraph AsyncBus["Async Event Bus"]
        K["Apache Kafka (:9092)\ncinema.catalog | reservation.requests | reservation.results"]
    end

    subgraph PartnerFan["Fan Side (Partner Repo — Intended)"]
        FanBE["Fan Backend (:8080)"]
        FanDB[("Fan Cache DB")]
        FanUI["Fan Customer Web App"]
        FanUI <-->|"Sync REST"| FanBE
        FanBE <--> FanDB
    end

    subgraph FutureAI["Future Phase (PLANNED)"]
        N8N["n8n AI Chatbot\n(Read-only via Spring)"]
    end

    REST -->|"Async AFTER_COMMIT\ncinema.catalog & reservation.results"| K
    K -->|"Async Consume\nreservation.requests"| REST
    K <-->|"Async Sync"| FanBE
    FanBE -.->|"Startup Sync: gRPC ListShowtimes"| GRPC
    REST -.->|"PLANNED Read-only"| N8N
```

---

## 2. දවසක සම්පූර්ණ කතාව (Chronological Sequence Diagram)

```mermaid
sequenceDiagram
    actor Manager as Cinema Manager
    actor Fan as Movie Fan (Customer)
    participant CUI as Cinema UI (:5173)
    participant CBE as Cinema Spring Boot (:8082/:9090)
    participant CDB as Cinema PostgreSQL (Truth)
    participant Kafka as Kafka (:9092)
    participant FBE as Fan Backend (Intended)
    participant FUI as Fan UI (Intended)

    Note over Manager,CDB: 08:30 AM — Manager registers/logs in & sets up today's show
    Manager->>CUI: 1. Register (/register, optional for new staff) -> Login (/login) -> Add Movie -> Poster -> Showtime
    CUI->>CBE: POST /api/auth/register (201), /api/auth/login (JWT), /api/movies, /poster, /showtimes
    CBE->>CDB: Commit movie, movie_image, showtime
    CBE->>Kafka: AFTER_COMMIT publish to cinema.catalog (Sync->Async boundary)

    Note over FBE,CBE: 09:00 AM — Fan server boots / receives live catalog
    FBE->>CBE: gRPC ListShowtimes (:9090) (Startup Sync)
    CBE-->>FBE: Stream ShowtimeSnapshot
    Kafka->>FBE: Live updates from cinema.catalog

    Note over Fan,Kafka: 10:15 AM — Customer books seats 5 & 6 on Fan app
    Fan->>FUI: View movie & select seats 5, 6
    FUI->>FBE: Create reservation (PENDING)
    FBE->>Kafka: Publish to reservation.requests (Key=UUID)
    Kafka->>CBE: ReservationKafkaConsumer receives request
    CBE->>CDB: Lock showtime -> Check seats 5,6 free -> Save CONFIRMED + seats
    CBE->>Kafka: Publish CONFIRMED to reservation.results & refresh cinema.catalog
    Kafka->>FBE: Fan backend marks booking CONFIRMED -> Fan sees ticket!

    Note over Manager,CDB: 01:45 PM — Manager checks hall & collects cash at counter
    Manager->>CUI: Open /seats (read-only view shows seats 5,6 hatched)
    Manager->>CUI: Open /reservations -> Click "Mark paid" -> Confirm
    CUI->>CBE: PUT /api/reservations/{uuid}/paid (Sync JWT REST)
    CBE->>CDB: Lock row -> CONFIRMED -> PAID (seats stay reserved)
    CBE-->>CUI: 200 OK PAID (UI refreshes committed PostgreSQL data)
```

---

## 3. Sync vs Async සහ Source of Truth සාරාංශය

- **Synchronous (සෘජු ඉල්ලීම්):**
  - Manager UI <-> Cinema REST (`:8082`)
  - Fan Backend -> Cinema gRPC (`:9090`) on startup
- **Asynchronous (පසුබිම් පණිවිඩ):**
  - Cinema -> Fan `cinema.catalog`
  - Fan -> Cinema `reservation.requests`
  - Cinema -> Fan `reservation.results`
- **Source of Truth (අවසන් තීරකයා):** සෑම ආසනයක්ම හිස්ද නැද්ද යන්න සහ ගෙවීම් තත්ත්වය (`CONFIRMED` / `PAID` / `REJECTED`) පිළිබඳ එකම සත්‍යය **Cinema PostgreSQL (`cinema_db`)** තුළ පවතී.
