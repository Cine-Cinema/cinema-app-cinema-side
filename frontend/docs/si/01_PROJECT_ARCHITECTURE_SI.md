# 01 — සමස්ත ව්‍යාපෘති ගෘහ නිර්මාණය (Complete Cine Cinema System Architecture)

මෙම පාඩමෙන් ඔබට **Cine Cinema** පද්ධතිය සම්පූර්ණයෙන් ක්‍රියා කරන ආකාරය, **Cinema-Side** සහ **Fan-Side** යන යෙදුම් දෙක වෙන් වී ඇති ආකාරය, සහ සත්‍ය දත්ත හිමිකාරිත්වය (Source of Truth) කොතැනද යන්න පැහැදිලි වේ.

---

## 1. ප්‍රධාන නීති සහ ව්‍යාපාරික සැලැස්ම (Domain Rules)

1. **තනි සිනමා ශාලාවක්, තනි තිරයක් (One Cinema, One Hall / One Screen):**
   - මුළු පද්ධතියම එක් සිනමා ශාලාවක එක් screen එකක් (`Screen 01`) කළමනාකරණය කරයි.
   - එබැවින් showtimes වල කාල සීමාවන් (`showTime` සිට `showTime + durationMinutes` දක්වා) එකිනෙක ගැටීමට (overlap වීමට) **නොහැක** (`ShowtimeService.validateNoOverlap`).
   - Kafka හා gRPC කොන්ත්‍රාත් වල `cinemaId` field එකක් නැත (සෑම message එකක්ම මෙම තනි සිනමා ශාලාවට අදාළය).
2. **බහු කළමනාකරුවන් (Multiple Managers, Shared Cinema Data):**
   - `AuthService.register()` මඟින් කළමනාකරු ගිණුම් කිහිපයක් ලියාපදිංචි කළ හැක (එකම email දෙවරක් භාවිත කළ නොහැක).
   - සියලුම authenticated managers එකම `movie`, `showtime`, `reservation` දත්ත පරිපාලනය කරති.
3. **සත්‍ය හිමිකාරිත්වය (Source of Truth):**
   - **Cinema PostgreSQL Database (`cinema_db`):** Movies, posters, showtimes, seat availability, සහ official reservation status (`CONFIRMED`, `PAID`, `REJECTED`) වල **එකම සත්‍ය මූලාශ්‍රය** Cinema backend එකයි.
   - **Fan Application (Partner-owned, වෙනත් repository එකක):** පාරිභෝගිකයින් (Fans) movies බැලීම සහ ආසන තෝරා booking කිරීම සිදු කරන්නේ Fan frontend/backend එක හරහාය. **Fan කේතය මෙම repository එකේ නොමැත** — අප දන්නේ shared Kafka topics සහ gRPC `.proto` කොන්ත්‍රාත් මත පදනම්ව අදහස් කළ ක්‍රියාකාරිත්වය පමණි.

---

## 2. IMPLEMENTED vs PLANNED — සත්‍ය තත්ත්වය

| කොටස | වර්තමාන තත්ත්වය | සත්‍ය කේත සාක්ෂිය |
|---|---|---|
| **Cinema React Frontend (`./frontend/`)** | ✅ **IMPLEMENTED** | `src/App.jsx`, පිටු 8 (Login, Register + Workspace පිටු 6), responsive white/violet UI |
| **Cinema Spring Boot REST API (`:8082`)** | ✅ **IMPLEMENTED** | `AuthController`, `MovieController`, `MoviePosterController`, `ShowtimeController`, `CinemaProfileController`, `ReservationController` |
| **Cinema PostgreSQL (`:5432`)** | ✅ **IMPLEMENTED** | `docker-compose.yml` (`postgres:18`), `backend/src/main/resources/schema.sql` (tables 6) |
| **Cinema Kafka Producers & Consumer (`:9092`)** | ✅ **IMPLEMENTED** | `CatalogKafkaProducer` (`cinema.catalog`), `ReservationKafkaConsumer` (`reservation.requests` — default `consumer-enabled=false`), `ReservationResultProducer` (`reservation.results`) |
| **Cinema gRPC Server (`:9090`)** | ✅ **IMPLEMENTED** | `CatalogGrpcService.java` + `catalog.proto` (`CatalogService.ListShowtimes`) |
| **Fan Backend & Fan Frontend** | ℹ️ **EXTERNAL / PARTNER-OWNED** | මෙම repo එකේ නැත; Kafka consumer/producer හා gRPC client ලෙස ක්‍රියා කිරීමට නියමිතය |
| **n8n AI Chatbot Assistant** | 📋 **PLANNED (UI seam only)** | `N8nAssistantSeam.jsx` + `src/lib/assistant.js` හි "Not connected yet" ලෙස isolated seam එකක් පමණක් ඇත |

---

## 3. සමස්ත පද්ධති ගෘහ නිර්මාණ සටහන (System Architecture Diagram)

```mermaid
flowchart LR
    subgraph CinemaBrowser["Cinema Manager Browser (:5173)"]
        ReactUI["Cinema React + Vite SPA\n(White/Violet UI)"]
    end

    subgraph CinemaServer["Cinema Side (This Repository)"]
        ViteProxy["Vite Dev Proxy\n(/api -> :8082)"]
        SpringREST["Cinema Spring Boot REST\n(:8082, JWT Security)"]
        SpringGrpc["CatalogGrpcService\n(gRPC Server :9090)"]
        KafkaIn["ReservationKafkaConsumer\n(reservation.requests)"]
        KafkaOut["CatalogKafkaProducer &\nReservationResultProducer"]
        CinemaDB[("Cinema PostgreSQL\n(:5432)")]
    end

    subgraph SharedInfra["Shared Messaging"]
        Kafka["Apache Kafka Broker (:9092)\n1. cinema.catalog\n2. reservation.requests\n3. reservation.results"]
    end

    subgraph FanSide["Fan Side (Separate Partner Repo — Intended)"]
        FanBackend["Fan Spring Boot Backend\n(:8080)"]
        FanDB[("Fan Local Cache DB")]
        FanUI["Fan Customer UI"]
    end

    subgraph PlannedN8N["Future Phase (PLANNED)"]
        N8N["n8n AI Workflow\n(Read-only via Spring API)"]
    end

    ReactUI -->|"HTTP + JWT (/api/*)"| ViteProxy --> SpringREST
    SpringREST <-->|"JPA / Pessimistic Locks"| CinemaDB
    SpringREST -->|"AFTER_COMMIT Event"| KafkaOut
    KafkaOut -->|"Key: showtimeId"| Kafka
    Kafka -->|"cinema.catalog & reservation.results"| FanBackend
    FanBackend -->|"reservation.requests (Key: UUID)"| Kafka
    Kafka -->|"Consumes when enabled"| KafkaIn --> CinemaDB
    FanBackend -.->|"Startup Sync: gRPC ListShowtimes"| SpringGrpc
    SpringGrpc -->|"Read-only Snapshot"| CinemaDB
    FanUI <-->|"Customer REST"| FanBackend <--> FanDB
    SpringREST -.->|"PLANNED Read-only API"| N8N
```

---

## 4. තාක්ෂණික සන්නිවේදන මාර්ග 3 (REST vs Kafka vs gRPC)

1. **REST API (`HTTP + JSON`, port `8082`):**
   - Cinema Manager React app එක භාවිතා කරන **එකම** සන්නිවේදන ක්‍රමයයි.
   - Synchronous (ඉල්ලීම යැවූ විගස පිළිතුර ලැබේ). JWT Token මඟින් ආරක්ෂා කර ඇත.
2. **Apache Kafka (Asynchronous Event Streaming, port `9092`):**
   - React browser එක **කිසිවිටෙක** Kafka සමඟ සෘජුව සම්බන්ධ නොවේ.
   - Approved production topics 3:
     - `cinema.catalog` (Cinema -> Fan): Movie, poster URL, showtime, price, reservedSeats snapshot.
     - `reservation.requests` (Fan -> Cinema): Customer ගේ seat booking request (UUID key).
     - `reservation.results` (Cinema -> Fan): `CONFIRMED` හෝ `REJECTED` තීරණය.
   - Development test topic: `cine.connection-test` (`@Profile("dev")` `KafkaConnectionTestListener`).
3. **gRPC (`HTTP/2 + Protobuf`, port `9090`):**
   - React browser එක gRPC සමඟ සම්බන්ධ නොවේ (browser එකට `localhost:9090` call කළහොත් HTTP/1.x error එකක් ඒම සාමාන්‍ය දෙයකි).
   - Fan backend එක ආරම්භ වන විට Cinema `CatalogGrpcService.ListShowtimes` අමතා සියලුම showtimes එකවර sync කරගැනීමට භාවිතා කරයි.

---

## 5. ප්‍රධාන නිරීක්ෂණ සහ ඉගෙනුම් ප්‍රශ්න (Quick Self-Check)

1. **Cinema React frontend එක සෘජුවම PostgreSQL, Kafka, හෝ gRPC වෙත connect නොවන්නේ ඇයි?**
   - *පිළිතුර:* Browser කේතය (JavaScript) ඕනෑම පරිශීලකයෙකුට DevTools වලින් දැකිය හැකි බැවින් DB passwords හෝ Kafka broker write access browser එකේ තැබිය නොහැක. සියලුම validation, JWT check, transactional locking සහ Kafka/gRPC පණිවිඩ හුවමාරුව Spring Boot server එක තුළ ආරක්ෂිතව සිදු වේ.
2. **Customer කෙනෙක් seat select කරන විට Cinema manager UI එකෙන් seat click කර book කළ නොහැක්කේ ඇයි?**
   - *පිළිතුර:* Seat selection යනු Fan-side යෙදුමේ කාර්යයකි. Cinema Manager සඳහා ඇති `/seats` පිටුව read-only දසුනක් වන්නේ accidental bookings වැළැක්වීමට සහ real reservation validation Cinema backend transaction එකෙන් පමණක් පාලනය වීමටය.
