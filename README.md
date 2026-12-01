# Cine Cinema — Cinema Manager Platform (`cinema-app-cinema-side`)

**Cine Cinema (Cinema Manager Side)** යනු තනි සිනමා ශාලාවක (**One Cinema · One Physical Hall · Timezone: `Asia/Colombo`**) චිත්‍රපට, පෝස්ටර්, දර්ශන වේලා (showtimes), ආසන සැලසුම, වෙන්කිරීම් (reservations), මුදල් ගෙවීම්, සහ AI සහායක (n8n Manager Chatbot) කළමනාකරණය සඳහා නිර්මාණය කළ සම්පූර්ණ full-stack යෙදුමයි.

> **සටහන:** පාරිභෝගිකයින් (Movie Fans) ආසන වෙන්කරන **Movie Fan Side** යෙදුම partner විසින් වෙනම repository එකක සංවර්ධනය කරනු ලබයි. මෙම repository එක අඩංගු වන්නේ **Cinema Manager Side** (authoritative source of truth) සහ shared Kafka/gRPC කොන්ත්‍රාත් පමණි.

---

## ප්‍රධාන ලේඛන දොරටුව (Documentation Hub — Sinhala)

නව සංවර්ධකයෙකු හෝ විශ්වවිද්‍යාල Viva ඇගයීම්කරුවෙකු සඳහා සම්පූර්ණ සිංහල මාර්ගෝපදේශ මාලාව:

| දොරටුව / මාර්ගෝපදේශය | අන්තර්ගතය |
|---|---|
| **[docs/README.md](./docs/README.md)** | සම්පූර්ණ Cine Cinema Sinhala Documentation Portal (ප්‍රධාන සූචිය) |
| **[docs/00_START_HERE_SI.md](./docs/00_START_HERE_SI.md)** | ව්‍යාපෘතිය කියවීම ආරම්භ කළ යුතු අනුපිළිවෙළ සහ quick orientation |
| **[docs/01_PROJECT_OVERVIEW_SI.md](./docs/01_PROJECT_OVERVIEW_SI.md)** | Cinema vs Fan වෙන්වීම, domain නීති, tech stack |
| **[docs/02_COMPLETE_ARCHITECTURE_SI.md](./docs/02_COMPLETE_ARCHITECTURE_SI.md)** | REST, PostgreSQL, Kafka, gRPC, Scheduler සහ n8n සම්පූර්ණ ගෘහ නිර්මාණය |
| **[docs/workflows/README.md](./docs/workflows/README.md)** | UI සිට DB/Kafka/gRPC දක්වා **End-to-End Workflows 23** |
| **[docs/architecture/README.md](./docs/architecture/README.md)** | Mermaid Component, ER, Sequence, Security සහ Messaging සටහන් |
| **[docs/reference/README.md](./docs/reference/README.md)** | REST APIs, Java Classes/Methods (84), React Routes/Components, DB Tables, DTOs, Config |
| **[docs/guides/UNIVERSITY_VIVA_EXPLANATION_SI.md](./docs/guides/UNIVERSITY_VIVA_EXPLANATION_SI.md)** | විශ්වවිද්‍යාල Viva සඳහා විස්තරාත්මක සිංහල පැහැදිලි කිරීම් සහ ප්‍රශ්න 30+ |
| **[docs/CINEMA_FRONTEND_COMPLETENESS_AUDIT.md](./docs/CINEMA_FRONTEND_COMPLETENESS_AUDIT.md)** | Cinema Frontend Completeness Audit, History page වාර්තාව & coverage matrix |
| **[docs/DOCUMENTATION_AUDIT_REPORT.md](./docs/DOCUMENTATION_AUDIT_REPORT.md)** | Repository source vs documentation විගණන වාර්තාව |

### විශේෂිත ෆෝල්ඩර ලේඛන
- **ආරම්භක පිහිටුවීම:** [README_START_HERE.md](./README_START_HERE.md) · [docs/04_LOCAL_SETUP_AND_CONFIGURATION_SI.md](./docs/04_LOCAL_SETUP_AND_CONFIGURATION_SI.md) · [docs/guides/LOCAL_RUN_GUIDE_SI.md](./docs/guides/LOCAL_RUN_GUIDE_SI.md)
- **Backend File-by-File (`docs/sinhala/`):** [docs/sinhala/README.md](./docs/sinhala/README.md) · [Java Class Index](./docs/reference/JAVA_CLASS_AND_METHOD_INDEX_SI.md)
- **Frontend (`frontend/`):** [frontend/README.md](./frontend/README.md) · [frontend/docs/si/README_LEARN_SINHALA.md](./frontend/docs/si/README_LEARN_SINHALA.md) · [React Index](./docs/reference/REACT_COMPONENT_AND_ROUTE_INDEX_SI.md)
- **Postman, Kafka & gRPC Testing (`postman/`):** [postman/README_POSTMAN_TESTING.md](./postman/README_POSTMAN_TESTING.md) · [API Test Cases (169 Requests)](./postman/API_TEST_CASES.md) · [Kafka & gRPC Guide](./postman/KAFKA_AND_GRPC_TESTING.md)
- **AI Chatbot (`chatbot/`):** [chatbot/docs/si/00_LEARNING_ROADMAP_SI.md](./chatbot/docs/si/00_LEARNING_ROADMAP_SI.md) · [docs/guides/N8N_CHATBOT_GUIDE_SI.md](./docs/guides/N8N_CHATBOT_GUIDE_SI.md)

---

## තාක්ෂණික සාරාංශය (Technology Stack & Ports)

| ස්ථරය | තාක්ෂණය | Default Local Port | මූලාශ්‍ර ස්ථානය |
|---|---|---:|---|
| **Frontend SPA** | React 19, Vite 7, React Router 7, Lucide Icons | `5173` | [frontend/](./frontend/) |
| **Backend REST API** | Java 21, Spring Boot 4.1.2, Spring Security, JJWT 0.13.0 | `8082` | [backend/](./backend/) |
| **gRPC Server** | Spring gRPC Server, Protobuf (`CatalogService.ListShowtimes`) | `9090` | [catalog.proto](./backend/src/main/proto/catalog.proto) |
| **Database** | PostgreSQL 18 (Docker), Spring Data JPA / Hibernate | `5432` | [docker-compose.yml](./docker-compose.yml) · [schema.sql](./backend/src/main/resources/schema.sql) |
| **Message Broker** | Apache Kafka 4.3.2 (KRaft single-node Docker) | `9092` | [compose.kafka.yml](./compose.kafka.yml) |
| **AI Workflow Engine** | n8n 2.49.8 (localhost-only Docker) + Gemini/Grok | `5678` | [chatbot/compose.yaml](./chatbot/compose.yaml) |

---

## ඉක්මන් ධාවන විධාන (Quick Local Startup)

1. **Database, Kafka & n8n Containers ආරම්භ කිරීම:**
   ```bash
   docker compose up -d
   docker compose -f compose.kafka.yml up -d
   cd chatbot && docker compose up -d && cd ..
   ```
2. **Spring Boot Backend (`:8082` / `:9090`) ආරම්භ කිරීම:**
   ```bash
   cd backend && ./gradlew bootRun
   ```
3. **React Vite Frontend (`:5173`) ආරම්භ කිරීම:**
   ```bash
   cd frontend && npm install && npm run dev
   ```

සම්පූර්ණ environment variables, `.env` සැකසුම් සහ step-by-step troubleshooting සඳහා [README_START_HERE.md](./README_START_HERE.md) සහ [docs/guides/LOCAL_RUN_GUIDE_SI.md](./docs/guides/LOCAL_RUN_GUIDE_SI.md) බලන්න.
