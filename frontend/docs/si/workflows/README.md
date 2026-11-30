# Workflow-First ඉගෙනුම් සූචිය (Workflow Guides Index)

මෙම folder එකේ සෑම ලේඛනයක්ම එක් සැබෑ පරිශීලක ක්‍රියාවක් (**User Action**) මුලින් තබා, එය React Frontend -> `api.js` -> Spring Boot Controller -> Service -> PostgreSQL -> Kafka / gRPC හරහා ගමන් කරන ආකාරය (**System Workflow**) සම්පූර්ණයෙන් trace කරයි.

> **සටහන:** Fan-side application කේතය මෙම repository එකේ නොමැති බැවින්, Fan-side හැසිරීම සඳහන් තැන්වල එය **Intended / Partner-Owned** ලෙස පැහැදිලිව වෙන් කර ඇත.

| # | ලේඛනය | ආවරණය වන ප්‍රවාහය |
|---|---|---|
| 01 | [01_MANAGER_LOGIN_LOGOUT_SI.md](./01_MANAGER_LOGIN_LOGOUT_SI.md) | Manager Login -> JWT -> Protected Requests -> 401 Expiry -> Logout |
| 02 | [02_MOVIE_CREATE_EDIT_POSTER_SI.md](./02_MOVIE_CREATE_EDIT_POSTER_SI.md) | Movie Create/Edit/Delete + Multipart Poster (`file`) + Kafka Catalog Refresh |
| 03 | [03_SHOWTIME_CREATE_UPDATE_STATUS_SI.md](./03_SHOWTIME_CREATE_UPDATE_STATUS_SI.md) | Single-Screen Overlap Check, Showtime Create/Edit, Status Toggle, Kafka Refresh |
| 04 | [04_VIEW_SEATS_SI.md](./04_VIEW_SEATS_SI.md) | Read-Only Manager Seat Grid + Authoritative `/api/showtimes/{id}/seats` |
| 05 | [05_CUSTOMER_RESERVATION_END_TO_END_SI.md](./05_CUSTOMER_RESERVATION_END_TO_END_SI.md) | Fan Booking -> Kafka `reservation.requests` -> DB Lock -> `reservation.results` |
| 06 | [06_MANAGER_RESERVATION_AND_PAYMENT_SI.md](./06_MANAGER_RESERVATION_AND_PAYMENT_SI.md) | Manager List -> Detail -> `CONFIRMED -> PAID` -> DB Commit |
| 07 | [07_GRPC_FAN_STARTUP_CATALOG_SYNC_SI.md](./07_GRPC_FAN_STARTUP_CATALOG_SYNC_SI.md) | Fan Startup -> Cinema gRPC `:9090` `ListShowtimes` -> Stream Sync |
| 08 | [08_KAFKA_LIVE_CATALOG_SYNC_SI.md](./08_KAFKA_LIVE_CATALOG_SYNC_SI.md) | `AFTER_COMMIT` Event -> `cinema.catalog` -> Fan DB Update & Ordering Risks |
| 09 | [09_N8N_CHATBOT_FUTURE_SI.md](./09_N8N_CHATBOT_FUTURE_SI.md) | Planned Read-Only n8n Chatbot Architecture & Security Boundaries |
| 10 | [10_FULL_PROJECT_STORY_SI.md](./10_FULL_PROJECT_STORY_SI.md) | සම්පූර්ණ දිනයක කතාව: End-to-End Architecture + Integrated Sequence Diagram |
| 11 | [11_ERRORS_RECOVERY_SECURITY_SI.md](./11_ERRORS_RECOVERY_SECURITY_SI.md) | Common Errors, Recovery Paths, Security & Edge-Case Playbook |
| 12 | [12_MANAGER_REGISTRATION_SI.md](./12_MANAGER_REGISTRATION_SI.md) | Manager Registration (`/register`), Validation, Duplicate Email 409 & Shared Hall Access |

[← ප්‍රධාන ඉගෙනුම් මධ්‍යස්ථානයට ආපසු](../README_LEARN_SINHALA.md)
