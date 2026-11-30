# 02 — පරිසරය සැකසීම, ධාවනය සහ Debugging (Setup, Run & Debug Guide)

මෙම ලේඛනයෙන් Ubuntu පරිගණකයේ Cine Cinema පද්ධතියේ සියලුම කොටස් නිවැරදි අනුපිළිවෙළට start කරන ආකාරය සහ දෝෂ (errors) සොයාගන්නා ආකාරය ඉගෙන ගනිමු.

> ⚠️ **වැදගත් (Paths with Spaces):** ඔබගේ project folder නමේ **`Cine Cinema`** ලෙස හිස්තැනක් (space) ඇත! Terminal commands වලදී සෑම විටම පථය උද්ධෘත (`"..."`) තුළ තබන්න:
> `cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side`

---

## 1. පූර්ව අවශ්‍යතා (Prerequisites)

- **Java 21** (OpenJDK 21 — `java -version`)
- **Node.js & npm** (පරීක්ෂා කළ අනුවාදය: Node `v26.13.1`, npm `11.20.0` via NVM)
- **Docker & Docker Compose** (PostgreSQL `postgres:18` සහ Apache Kafka `apache/kafka:4.3.2` containers සඳහා)
- **Root `.env` ගොනුව** (`.env.example` අනුව ඔබගේ පරිගණකයේ සැකසූ local environment variables)

### `.env.example` සැකිල්ල (රහස් අගයන් Git වලට නොදමන්න)
```dotenv
POSTGRES_DB=cinema_db
POSTGRES_USER=cinema_user
POSTGRES_PASSWORD=replace_with_your_local_password
```
මීට අමතරව `backend/src/main/resources/application.properties` සහ `compose.kafka.yml` සඳහා root `.env` හි පහත keys අවශ්‍ය වේ (`JWT_SECRET` යනු අවම වශයෙන් 32-byte Base64 අගයකි):
- `JWT_SECRET`
- `KAFKA_LAN_HOST`
- `KAFKA_BOOTSTRAP_SERVERS`
- `CINEMA_PROFILE_ID`

*(ආරක්ෂාව සඳහා කිසිවිටෙකත් සැබෑ `.env` අගයන් GitHub හෝ screenshots වලට share නොකරන්න.)*

---

## 2. ආරම්භ කිරීමේ නිවැරදි අනුපිළිවෙළ (Startup Sequence)

### පියවර 1: PostgreSQL සහ Kafka Docker Containers Start කිරීම
Terminal 1:
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
docker compose up -d
docker compose -f compose.kafka.yml up -d
docker ps
```
**අපේක්ෂිත ප්‍රතිදානය (Expected Output):**
`cine-cinema-postgres` (healthy, port `5432`) සහ `cine-kafka` (port `9092`) running ලෙස පෙන්විය යුතුය.

*(පළමු වරට database schema සකසන්නේ නම් `backend/src/main/resources/schema.sql` PostgreSQL තුළ apply කර තිබිය යුතුය.)*

### පියවර 2: Spring Boot Cinema Backend Start කිරීම (port `8082` + gRPC `9090`)
Terminal 2:
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/backend
./gradlew bootRun
```
සංවර්ධන පරීක්ෂණ (`dev` profile + Kafka reservation consumer) සක්‍රියව start කිරීමට නම්:
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/backend
./gradlew bootRun --args='--spring.profiles.active=dev --app.kafka.reservation.consumer-enabled=true'
```
**අපේක්ෂිත ප්‍රතිදානය:**
- `Started BackendApplication in ... seconds`
- Tomcat started on port `8082`
- gRPC Server listening on `0.0.0.0:9090`

### පියවර 3: React / Vite Frontend Start කිරීම (port `5173`)
Terminal 3:
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/frontend
npm install   # පළමු වරට හෝ package.json වෙනස් වූ විට පමණක්
npm run dev
```
**අපේක්ෂිත ප්‍රතිදානය:**
```text
VITE v7.3.8  ready in ... ms
➜  Local:   http://localhost:5173/
```

---

## 3. Build සහ Automated Tests ධාවනය කිරීම

### Frontend Unit Tests + Production Build
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/frontend
npm test
npm run build
```
- `npm test`: `src/lib/api.test.js` සහ `src/lib/render.test.js` (Node built-in test runner මඟින් API helpers සහ සියලු පිටු SSR smoke checks පරීක්ෂා කරයි).
- `npm run build`: `frontend/dist/` folder එක නිපදවයි.

### Backend Unit / WebMvc Tests
```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/backend
./gradlew test --tests "com.cinemaapp.cinema.controller.*" --tests "com.cinemaapp.cinema.service.ManagerReservationServiceTest"
```
*(සටහන: `BackendApplicationTests.contextLoads()` ධාවනය කිරීමට PostgreSQL හා `.env` අවශ්‍ය වේ; slice/unit tests database නොමැතිව ධාවනය වේ.)*

---

## 4. Browser DevTools භාවිතයෙන් Debug කරන හැටි

1. Firefox හෝ Chrome විවෘත කර `http://localhost:5173` වෙත යන්න.
2. **F12** (හෝ `Ctrl + Shift + I`) ඔබා DevTools විවෘත කරන්න:
   - **Network -> Fetch/XHR:** Login වන විට `POST /api/auth/login` (status `200`), ඉන්පසු `/api/movies`, `/api/showtimes`, `/api/showtimes/{id}/seats`, `/api/reservations`, `/api/cinema/profile` requests වල **Request Headers** (`Authorization: Bearer ...`), **Payload**, සහ **Response JSON** බලන්න.
   - **Console:** React JavaScript runtime errors හෝ network exceptions තිබේදැයි බලන්න.
   - **Application / Storage -> Session Storage:** `cine_token` key එක login වූ පසු ගබඩා වන අතර Logout වූ විට හෝ 401 expiry වූ විට ඉවත් වන බව තහවුරු කරගන්න.
   - **Responsive Design Mode (`Ctrl + Shift + M`):** `320, 360, 375, 390, 430, 768, 1024, 1440px` widths පරීක්ෂා කරන්න.

---

## 5. බහුලව ඇතිවන දෝෂ සහ විසඳුම් (Common Errors)

| දෝෂය / රෝග ලක්ෂණය | හේතුව | විසඳුම |
|---|---|---|
| `Cannot reach Spring Boot. Check port 8082` | Backend server start කර නැත හෝ port 8082 හි listen නොවේ | Terminal 2 හි `./gradlew bootRun` start වී ඇත්දැයි බලන්න |
| `node: command not found` | NVM PATH එක shell එකට load වී නැත | `source ~/.nvm/nvm.sh` හෝ නව login shell එකක් විවෘත කරන්න |
| `401 Unauthorized` + `/login` වෙත redirect වීම | JWT token එක කල් ඉකුත් වී ඇත (විනාඩි 60 - `3600000ms`) හෝ invalid | නැවත manager credentials වලින් Sign in වන්න |
| `409 Conflict` Movie delete කරද්දී | Movie එකට Poster එකක් හෝ Showtimes සම්බන්ධ වී ඇත | පළමුව poster ඉවත් කරන්න; showtimes තිබේ නම් delete කළ නොහැක |
| `409 Conflict` Showtime create/update කරද්දී | තනි hall එකේ වෙනත් showtime එකක් සමඟ වේලාව ගැටේ, හෝ ticket book කළ showtime එකක price/time වෙනස් කිරීමට උත්සාහ කිරීම | Network tab හි backend message කියවා වේලාව/නීති නිවැරදි කරන්න |
| Poster upload `400 Bad Request` | ගොනුව 2MB ඉක්මවයි හෝ valid JPEG/PNG/WebP image byte එකක් නොවේ | සැබෑ JPEG/PNG/WebP (`<= 2MB`) image එකක් තෝරන්න |
| `HTTP/1.x` error on port `9090` | Browser එකකින් gRPC port `9090` open කිරීමට උත්සාහ කිරීම | Browser UI භාවිතා කරන්නේ `5173` (Vite) සහ `8082` (REST) පමණි |
