# 09 — ඉගෙනුම් පාරිභාෂික ශබ්දකෝෂය (Learning Glossary — Sinhala)

Cine Cinema ව්‍යාපෘතියේදී හමුවන ප්‍රධාන තාක්ෂණික වචන 42ක් සරල සිංහලෙන්:

1. **API (Application Programming Interface):** මෘදුකාංග දෙකක් (උදා: React හා Spring Boot) අතර දත්ත හුවමාරු කරගැනීමේ නිල අතුරුමුහුණත.
2. **REST (Representational State Transfer):** HTTP methods (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`) සහ JSON භාවිතයෙන් APIs ගොඩනගන ක්‍රමය.
3. **Endpoint / Route:** API එකක නිශ්චිත URL පථය (උදා: `/api/movies`, `/api/reservations/{id}/paid`).
4. **React Component:** UI එකේ නැවත භාවිත කළ හැකි JavaScript function කොටස (`Modal`, `Poster`, `Movies`).
5. **JSX (JavaScript XML):** JavaScript කේතය ඇතුළත HTML වැනි UI ලියන syntax එක.
6. **Props:** Parent component එකකින් child component එකකට යවන read-only දත්ත හෝ functions.
7. **State (`useState`):** Component එකක් ඇතුළත වෙනස් වන දත්ත (state වෙනස් වූ විට UI නැවත render වේ).
8. **Hook (`useEffect`, `useMemo`, `useCallback`, `useRef`):** React functional components වලට state, lifecycle සහ optimization එකතු කරන විශේෂ functions.
9. **Side Effect (`useEffect`):** API calls, timers, event listeners, හෝ DOM වෙනස්කම් වැනි render එකෙන් පිටත සිදුවන ක්‍රියා.
10. **SPA (Single Page Application):** පිටු මාරු වීමේදී browser refresh නොකර JavaScript මඟින් DOM update කරන web app එක (React).
11. **Vite:** React project ඉතා වේගයෙන් run (`dev`) හා bundle (`build`) කරන modern build tool එක.
12. **Vite Proxy:** Development හිදී `/api/*` requests React port (`5173`) සිට Spring Boot (`8082`) වෙත forward කරන පාලම.
13. **CORS (Cross-Origin Resource Sharing):** වෙනස් domain/port එකකින් එන browser requests වලට server එක අවසර දෙන ආරක්ෂක නීතිය.
14. **JWT (JSON Web Token):** පරිශීලකයා login වූ පසු server එක sign කර නිකුත් කරන ආරක්ෂිත authentication token එක.
15. **Bearer Token:** `Authorization: Bearer <JWT>` header එක හරහා යවන token ආකෘතිය.
16. **Stateless Authentication:** Server RAM එකේ login sessions තබා නොගෙන සෑම request එකකම JWT verify කිරීම.
17. **BCrypt:** Passwords ආපසු හැරවිය නොහැකි (one-way salted hash) ලෙස PostgreSQL හි ගබඩා කරන encryption ක්‍රමය.
18. **DTO (Data Transfer Object):** Entity එක කෙලින්ම expose නොකර API හරහා යැවීමට සාදන ආරක්ෂිත Java class එක (`MovieResponse`, `ManagerReservationResponse`).
19. **JPA Entity:** PostgreSQL table එකක පේළියක් නියෝජනය කරන Java class එක (`@Entity`).
20. **Repository:** Database queries (SQL/JPQL) ක්‍රියාත්මක කරන Spring Data JPA interface එක.
21. **Transaction (`@Transactional`):** Database ක්‍රියා කිහිපයක් එකම ඒකකයක් ලෙස save (`COMMIT`) හෝ අසාර්ථක නම් ආපසු හැරවීම (`ROLLBACK`).
22. **Pessimistic Lock (`PESSIMISTIC_WRITE`):** එක් transaction එකක් row එකක් update කර අවසන් වන තුරු වෙනත් transaction එකකට එය වෙනස් කිරීමට ඉඩ නොදී block කිරීම.
23. **Idempotency:** එකම request එක (උදා: එකම UUID හෝ `PUT .../paid`) දෙවරක් හෝ කිහිප වරක් ආවත් පද්ධතියේ තත්ත්වය දෙවරක් වෙනස් නොවී එකම ප්‍රතිඵලය ලැබීම.
24. **Race Condition:** පරිශීලකයින් දෙදෙනෙකු එකම මොහොතේ එකම ආසනය වෙන් කිරීමට උත්සාහ කිරීමෙන් ඇතිවන ගැටුම.
25. **Foreign Key Constraint (`409 Conflict`):** වෙනත් table එකක reference වී ඇති දත්තයක් (උදා: showtime ඇති movie එකක්) delete කිරීම වැළැක්වීමේ DB නීතිය.
26. **Multipart Form Data (`multipart/form-data`):** JSON වෙනුවට binary image files (`file` part) upload කිරීමේ HTTP format එක.
27. **BYTEA:** PostgreSQL තුළ binary bytes (poster images) ගබඩා කරන column data type එක.
28. **Apache Kafka:** Microservices අතර asynchronous events හුවමාරු කරන distributed message broker එක.
29. **Kafka Topic:** Kafka තුළ පණිවිඩ වර්ග කර තබන නාලිකාව (`cinema.catalog`, `reservation.requests`, `reservation.results`).
30. **Kafka Key:** පණිවිඩ නිවැරදි partition එකට හා අනුපිළිවෙළට යැවීමට යොදන හඳුනාගැනීමේ අගය (`showtimeId`, `reservationId`).
31. **Consumer Group:** Kafka topic එකකින් messages කියවන consumer instances කණ්ඩායම (`cinema-reservation-service`).
32. **`AFTER_COMMIT` (`@TransactionalEventListener`):** Database transaction සාර්ථකව commit වූ පසු පමණක් Kafka message publish කිරීමේ Spring යාන්ත්‍රණය.
33. **gRPC:** HTTP/2 සහ Protocol Buffers භාවිතයෙන් microservices අතර අධිවේගී සන්නිවේදනය සිදු කරන RPC ක්‍රමය.
34. **Protobuf (`.proto`):** gRPC messages සහ service interfaces නිර්වචනය කරන binary schema ගොනුව (`catalog.proto`).
35. **gRPC Server Streaming:** එක් request එකකට පිළිතුරු messages රාශියක් (`stream ShowtimeSnapshot`) පිට පිට යැවීම.
36. **Eventual Consistency:** Distributed databases දෙකක් (Cinema DB හා Fan DB) ක්ෂණිකව නොව කෙටි කාලයකින් සමපාත වීම.
37. **Breakpoint (`@media`):** Responsive CSS හි තිර පළල අනුව layout මාරු වන සීමාවන් (`360px`, `430px`, `700px`, `930px`, `1200px`).
38. **Focus Trap:** Modal dialog එකක් ඇතුළත `Tab` key එබූ විට focus එළියට නොගොස් dialog තුළම රැඳීම.
39. **CSV Formula Injection:** CSV cell එකක් `=`, `+`, `@`, `-` වලින් පටන් ගෙන Excel හි code run වීමේ ආරක්ෂක අවදානම (`safeCsvCell` මඟින් වළක්වයි).
40. **n8n Workflow:** Nodes සම්බන්ධ කර AI chatbots හා automation workflows සාදන low-code automation tool එක (මෙහි future planned).
41. **Docker & Docker Compose:** PostgreSQL සහ Kafka වැනි සේවාවන් isolated containers ලෙස පහසුවෙන් ධාවනය කරන මෙවලම්.
42. **Source of Truth:** යම් දත්තයක (උදා: seat availability) අවසන් නීත්‍යානුකූල සත්‍යය රඳවා තබා ගන්නා ප්‍රධාන පද්ධතිය (**Cinema PostgreSQL**).
