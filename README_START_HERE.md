# Cine Cinema — Developer Quick Start (`README_START_HERE.md`)

> **මෙම ගොනුව:** නව developer කෙනෙකුට ඔබේ Ubuntu / Linux පරිගණකයේ **Cine Cinema (Cinema Manager Side)** සම්පූර්ණ local stack එක ආරම්භ කර පරීක්ෂා කිරීමේ පියවර සපයයි. සම්පූර්ණ සිංහල documentation සූචිය සඳහා [docs/README.md](./docs/README.md) සහ [README.md](./README.md) බලන්න.

---

## 1. සමස්ත Local Stack එක කෙටියෙන්

| සේවාව | Port | Compose / Folder | සටහන |
|---|---:|---|---|
| **PostgreSQL 18** | `5432` | [docker-compose.yml](./docker-compose.yml) | Container: `cine-cinema-postgres` (`schema.sql` / `V1` + `V2`) |
| **Apache Kafka 4.3.2** | `9092` | [compose.kafka.yml](./compose.kafka.yml) | Container: `cine-kafka` (`AUTO_CREATE_TOPICS_ENABLE=false`) |
| **n8n AI Engine** | `5678` | [chatbot/compose.yaml](./chatbot/compose.yaml) | Container: `n8n` (bound `127.0.0.1:5678` only) |
| **Spring Boot REST + gRPC** | `8082` / `9090` | [backend/](./backend/) | `TimeConfig` (`Asia/Colombo`), JWT auth, Kafka, gRPC, Chatbot gateway |
| **React + Vite SPA** | `5173` | [frontend/](./frontend/) | Vite `/api` proxy -> `http://localhost:8082` |

---

## 2. ආරම්භ කිරීමට පෙර අවශ්‍යතා (Prerequisites)

1. Java `21`, Docker & Docker Compose, Node.js (`v26.13.1` හෝ LTS) + `npm`.
2. Repository root හි `.env` ගොනුව නිවැරදි variables සමඟ සකසා තිබීම ([backend/src/main/resources/application.properties](./backend/src/main/resources/application.properties) `spring.config.import=optional:file:../.env[.properties]` හරහා කියවයි):
   - `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`
   - `JWT_SECRET` (Base64-encoded අවම වශයෙන් bytes 32ක්)
   - `KAFKA_BOOTSTRAP_SERVERS`, `KAFKA_LAN_HOST`, `CINEMA_PROFILE_ID`
   - `N8N_WEBHOOK_URL` (optional override; default `http://127.0.0.1:5678/webhook/cine-manager-chat`), `N8N_WEBHOOK_SECRET`
3. Database schema initialization (`spring.jpa.hibernate.ddl-auto=none`, `spring.sql.init.mode=never` බැවින් අතින් SQL apply කර තිබිය යුතුය — විස්තර [docs/05_DATABASE_ARCHITECTURE_SI.md](./docs/05_DATABASE_ARCHITECTURE_SI.md)).

---

## 3. Terminal අනුපිළිවෙළින් Run කිරීම

### Terminal 1 — Docker Infrastructure (`PostgreSQL`, `Kafka`, `n8n`)
```bash
# PostgreSQL start
docker compose up -d
docker compose ps

# Kafka broker start (KAFKA_LAN_HOST env සමඟ)
docker compose -f compose.kafka.yml up -d
docker compose -f compose.kafka.yml ps

# n8n AI workflow engine start
cd chatbot
docker compose config
docker compose up -d
docker compose ps
cd ..
```

### Terminal 2 — Spring Boot Backend (`:8082` REST + `:9090` gRPC)
```bash
cd backend
# Default mode (Kafka consumer off):
./gradlew bootRun

# හෝ Fan reservation tests & cancellation dev tests සඳහා:
./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true'
```

### Terminal 3 — React Vite Frontend (`:5173`)
```bash
cd frontend
npm install
npm run dev
```
Browser හි **`http://localhost:5173`** විවෘත කරන්න (`/register` හරහා පළමු manager ගිණුම සාදා `/login` හරහා පිවිසෙන්න).

---

## 4. ඓතිහාසික සටහන (`chatbot/` Starter Note Reconciliation)

> **මෙම ගොනුවේ මුල් අනුවාදය (Lesson 3.1 starter)** සඳහන් කළේ *"does not yet implement an intelligent chatbot"* ලෙසය. වර්තමාන codebase හි `ChatbotController`, `ChatbotGatewayService`, `ChatbotContextService`, `ChatbotRateLimiter`, `ReservationStatisticsService`, සහ React `N8nAssistantSeam.jsx` / `Layout.jsx` / `App.jsx` AI chat UI සියල්ල **සම්පූර්ණයෙන් ක්‍රියාත්මක කර ඇත**.

Docker n8n setup විස්තර සහ workflow guidelines සඳහා:
- [chatbot/docs/si/01_DOCKER_SETUP_SI.md](./chatbot/docs/si/01_DOCKER_SETUP_SI.md)
- [chatbot/docs/si/00_LEARNING_ROADMAP_SI.md](./chatbot/docs/si/00_LEARNING_ROADMAP_SI.md)
- [docs/workflows/18_MANAGER_AI_CHATBOT_SI.md](./docs/workflows/18_MANAGER_AI_CHATBOT_SI.md)
- [docs/guides/LOCAL_RUN_GUIDE_SI.md](./docs/guides/LOCAL_RUN_GUIDE_SI.md)
- [postman/README_POSTMAN_TESTING.md](./postman/README_POSTMAN_TESTING.md)
