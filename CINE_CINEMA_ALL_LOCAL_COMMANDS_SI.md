# Cine Cinema — සම්පූර්ණ Local Command Handbook (සිංහල)

**Scope:** `cinema-app-cinema-side` · Java 21 / Spring Boot 4.1.2 / React / PostgreSQL / Docker / Kafka / gRPC / n8n / Postman.  
**Working folder (සාමාන්‍ය):** `~/Desktop/Cine Cinema/cinema-app-cinema-side`  
**වර්ග:** 🟢 **READ-ONLY** = තත්ත්වය පමණක් බලයි · 🟡 **START/CHANGE** = process, container හෝ test topic/data වෙනස් කරයි · 🔴 **REAL DATA RISK** = ඇත්ත booking/catalog data වෙනස් විය හැකියි.  
**මූලාශ්‍ර:** Cinema-side GitHub repository එකේ `docker-compose.yml`, `compose.kafka.yml`, `chatbot/compose.yaml`, `backend/src/main/resources/application.properties`, `backend/src/main/proto/catalog.proto`, Java controller සහ frontend configuration (2026-12-01 snapshot). **ඔබගේ local code වෙනස් වී ඇත්නම් local configuration එකට ප්‍රමුඛත්වය දෙන්න.**

> **පළමුව කියවන්න:** `cine.catalog-test` කියන්නේ ඔයා දුන් **test topic** නමකි; application එක භාවිත කරන official catalog topic එක **`cinema.catalog`**. අනෙක් official topics: **`reservation.requests`** සහ **`reservation.results`**. Kafka broker එක Cinema laptop එකේ තිබෙන අතර උදාහරණ LAN address එක `10.20.11.179:9092` පමණි; IP මාරු වී ඇත්නම් `.env` සහ commands update කරන්න. Kafka, gRPC, n8n එකම protocol එකක් නොවේ: `kcat` Kafka සඳහා; `grpcurl` / `grpcui` gRPC සඳහා; browser එක n8n UI සඳහා.

---

## අන්තර්ගතය

1. [Terminal / project root](#1-terminal--project-root)
2. [Ports සහ quick reference](#2-ports-සහ-quick-reference)
3. [Tools installed ද?](#3-tools-installed-ද)
4. [Docker commands](#4-docker-commands)
5. [PostgreSQL commands](#5-postgresql-commands)
6. [Kafka broker start/stop](#6-kafka-broker-startstop)
7. [Kafka topics — create/list/describe](#7-kafka-topics--createlistdescribe)
8. [kcat — monitor, read, produce](#8-kcat--monitor-read-produce)
9. [Kafka CLI — inside container](#9-kafka-cli--inside-container)
10. [gRPC — compile, call with grpcurl](#10-grpc--compile-call-with-grpcurl)
11. [grpcui — Browser UI](#11-grpcui--browser-ui)
12. [n8n — Docker & editor](#12-n8n--docker--editor)
13. [Spring Boot backend](#13-spring-boot-backend)
14. [React frontend](#14-react-frontend)
15. [REST API / Postman / JWT](#15-rest-api--postman--jwt)
16. [Network and troubleshooting](#16-network-and-troubleshooting)
17. [Git / documentation / safe shutdown](#17-git--documentation--safe-shutdown)
18. [Daily startup/shutdown checklist](#18-daily-startupshutdown-checklist)
19. [Command flag cheat sheet](#19-command-flag-cheat-sheet)

---

## 1. Terminal / project root

### 1.1 Project root එකට යන්න 🟢

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
```

**කරන්නේ:** `backend/`, `frontend/`, `chatbot/`, Docker Compose files තියෙන Cinema-side root එකට යනවා. Folder නමේ space එක නිසා quotes වැදගත්.

### 1.2 දැන් ඉන්නේ කොහේද? 🟢

```bash
pwd
```

**කරන්නේ:** current working directory print කරනවා.

### 1.3 Root folders බලන්න 🟢

```bash
ls -la
```

**කරන්නේ:** hidden files සහ folders ඇතුළුව පෙන්වනවා. `.env` හි **contents** share කරන්න එපා.

### 1.4 Commands වලට reusable broker variable එකක් තබාගන්න 🟡 (terminal variable only)

```bash
export KAFKA_BROKER="10.20.11.179:9092"
```

**කරන්නේ:** මේ terminal session එකේ `$KAFKA_BROKER` කියන නමට broker address එක තබාගනී. IP එක වෙනස් නම් නිවැරදි IP භාවිත කරන්න; permanent system configuration වෙනස් නොවේ.

### 1.5 පවතින network IP බලන්න 🟢

```bash
hostname -I
```

**කරන්නේ:** Cinema machine එකේ LAN IP හඳුනාගැනීමට උදව් වේ. `10.20.11.179` තවම නිවැරදිද verify කරන්න.

---

## 2. Ports සහ quick reference

| Service | Location | Configured port | Access |
|---|---|---:|---|
| Cinema Spring Boot REST | Cinema laptop | `8082` | `http://localhost:8082` |
| React Vite dev server | Cinema laptop | `5173` | `http://localhost:5173` |
| PostgreSQL Docker | Cinema laptop | `5432` | JDBC / `psql` |
| Kafka external listener | Cinema laptop LAN | `9092` | `10.20.11.179:9092` (example) |
| Kafka internal listener | Kafka container network | `19092` | `kafka:19092` **container තුළ** |
| Kafka KRaft controller | Kafka container | `9093` | Application clients සඳහා නොවේ |
| Cinema gRPC server | Cinema laptop | `9090` | `localhost:9090` / LAN IP:9090 |
| n8n editor/webhook | Cinema laptop only | `5678` | `http://127.0.0.1:5678` |
| grpcui web interface | ඔබ start කරන terminal | `8089` (මෙම guide එකේ තේරීම) | `http://127.0.0.1:8089` |

**සටහන:** gRPC port `9090` සහ Kafka port `9092` දෙක වෙනස්. `grpcui` browser port `8089` වෙනමයි. `app.kafka.reservation.consumer-enabled=false` යන default setting එක නිසා Kafka booking consumer එක auto-start නොවිය හැකියි.

---

## 3. Tools installed ද?

### 3.1 Java 🟢

```bash
java -version
```

**කරන්නේ:** Java 21 ඇතැයි තහවුරු කරන්න.

### 3.2 Docker 🟢

```bash
docker --version
```

**කරන්නේ:** Docker CLI version එක පෙන්වනවා.

### 3.3 Docker Compose 🟢

```bash
docker compose version
```

**කරන්නේ:** Docker Compose plugin එක ඇතැයි පරීක්ෂා කරනවා.

### 3.4 Node/npm 🟢

```bash
node --version
```

```bash
npm --version
```

**කරන්නේ:** React/Vite build/run සඳහා Node සහ npm ඇතැයි පරීක්ෂා කරනවා.

### 3.5 Kafka/kcat/grpc tools 🟢

```bash
kcat -V
```

```bash
grpcurl -help
```

```bash
grpcui -help
```

**කරන්නේ:** CLI tools install වී තිබේද බලනවා. `command not found` ආවොත් install section බලන්න.

### 3.6 Ubuntu packages install කිරීම 🟡 (one-time)

```bash
sudo apt update
```

**කරන්නේ:** Ubuntu package index refresh කරනවා.

```bash
sudo apt install -y kcat jq netcat-openbsd
```

**කරන්නේ:** `kcat` (Kafka), `jq` (JSON), `nc` (port connectivity) install කරනවා. Repositories අනුව packages වෙනස් විය හැකියි.

### 3.7 grpcurl / grpcui install (Go installed නම්) 🟡 (one-time)

```bash
go version
```

**කරන්නේ:** Go toolchain එක තිබේද පරීක්ෂා කරනවා. නොමැති නම් පළමුව supported Go version එක install කරන්න.

```bash
go install github.com/fullstorydev/grpcurl/cmd/grpcurl@latest
```

**කරන්නේ:** gRPC CLI client එක userගේ Go binary folder එකට install කරනවා.

```bash
go install github.com/fullstorydev/grpcui/cmd/grpcui@latest
```

**කරන්නේ:** gRPC browser UI server command එක install කරනවා.

```bash
export PATH="$PATH:$(go env GOPATH)/bin"
```

**කරන්නේ:** මේ terminal session එකේ Go-installed binaries සොයාගැනීමට PATH update කරනවා. `grpcurl -help` / `grpcui -help` නැවත run කරන්න. Permanent ලෙස අවශ්‍ය නම් shell profile එකට add කරන්න, නමුත් duplicate entries avoid කරන්න.

---

## 4. Docker commands

**මෙම section එකේ commands root folder සිට execute කරන්න.**

### 4.1 Docker daemon සම්බන්ධද? 🟢

```bash
docker info
```

**කරන්නේ:** Docker engine ක්‍රියාත්මකද තහවුරු කරනවා; connection error නම් Docker Desktop/daemon start කරන්න.

### 4.2 සියලු running containers 🟢

```bash
docker ps
```

**කරන්නේ:** running containers පමණක් පෙන්වනවා.

### 4.3 Stopped containers ඇතුළුව 🟢

```bash
docker ps -a
```

**කරන්නේ:** සියලු containers පෙන්වනවා.

### 4.4 PostgreSQL Compose file check 🟢

```bash
docker compose config --quiet
```

**කරන්නේ:** root `docker-compose.yml` syntax සහ `.env` interpolation validate කරනවා. Secrets render විය හැකි නිසා `docker compose config` output public share කරන්න එපා.

### 4.5 Kafka Compose file check 🟢

```bash
docker compose -f compose.kafka.yml config --quiet
```

**කරන්නේ:** Kafka Compose config validate කරනවා. `KAFKA_LAN_HOST` `.env` එකේ නිවැරදිව සපයා තිබිය යුතුයි.

### 4.6 n8n Compose file check 🟢

```bash
docker compose -f chatbot/compose.yaml config --quiet
```

**කරන්නේ:** n8n config validate කරනවා.

### 4.7 Docker logs පරීක්ෂා කිරීම 🟢

```bash
docker logs --tail 80 cine-cinema-postgres
```

**කරන්නේ:** PostgreSQL container එකේ අලුත්ම logs 80 පෙන්වනවා.

```bash
docker logs --tail 80 cine-kafka
```

**කරන්නේ:** Kafka container එකේ අලුත්ම logs 80 පෙන්වනවා.

```bash
docker compose -f chatbot/compose.yaml logs --tail 80 n8n
```

**කරන්නේ:** n8n service logs 80ක් පෙන්වනවා.

### 4.8 Live logs බලන්න 🟢

```bash
docker logs -f cine-kafka
```

**කරන්නේ:** Kafka logs continuously stream කරනවා; **Ctrl+C** logs view එක නවත්වනවා, container එක නවත්වන්නේ නැහැ.

---

## 5. PostgreSQL commands

### 5.1 PostgreSQL start 🟡

```bash
docker compose up -d postgres
```

**කරන්නේ:** root Compose file එකේ `postgres` service එක background run කරනවා. Existing `postgres_data` volume එක තබාගනී.

### 5.2 PostgreSQL status 🟢

```bash
docker compose ps postgres
```

**කරන්නේ:** PostgreSQL container running/healthy ද බලනවා.

### 5.3 psql shell 🟢 (query මත රඳා පවතී)

```bash
docker compose exec postgres sh -lc 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

**කරන්නේ:** Docker container ඇතුළේ නිවැරදි `.env` DB user/name සමඟ PostgreSQL console එකට යනවා. `cinema_db`/`cinema_user` වැනි credentials අතින් hardcode කිරීම අවශ්‍ය නැහැ.

**psql console තුළ වෙන වෙනම run කරන්න:**

```sql
\dt
```

**කරන්නේ:** tables list කරනවා.

```sql
\d reservation
```

**කරන්නේ:** `reservation` table columns/constraints පෙන්වනවා.

```sql
\d reservation_archive
```

**කරන්නේ:** archived-history schema පෙන්වනවා.

```sql
SELECT current_database(), current_user;
```

**කරන්නේ:** connect වූ DB/user verify කරනවා.

```sql
SELECT status, COUNT(*) FROM reservation GROUP BY status ORDER BY status;
```

**කරන්නේ:** වර්තමාන reservations statuses අනුව ගණන් කරනවා. Data වෙනස් නොවේ.

```sql
SELECT COUNT(*) FROM reservation_archive;
```

**කරන්නේ:** archived reservation count එක බලනවා.

```sql
\q
```

**කරන්නේ:** psql console එකෙන් පිටවෙනවා.

### 5.4 Single DB query without entering psql 🟢

```bash
docker compose exec -T postgres sh -lc 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT current_database(), current_user;"'
```

**කරන්නේ:** shell එකෙන් එකම SQL query එක run කරලා result දෙනවා. `-T` කියන්නේ pseudo-TTY නොමැති බව.

### 5.5 PostgreSQL stop 🟡

```bash
docker compose stop postgres
```

**කරන්නේ:** container stop කරනවා; persisted volume එක delete කරන්නේ නැහැ. **DB volume delete කරන `down -v`/`volume rm` commands මෙහි ඇතුළත් කර නැහැ.**

> **වැදගත්:** `spring.jpa.hibernate.ddl-auto=none` සහ `spring.sql.init.mode=never` නිසා backend start වුණාම schema automatically create නොවිය හැකියි. පවතින production-like database එකට `schema.sql` හෝ migration scripts අන්ධ ලෙස නැවත run කරන්න එපා.

---

## 6. Kafka broker start/stop

### 6.1 Kafka container start 🟡

```bash
docker compose -f compose.kafka.yml up -d kafka
```

**කරන්නේ:** Kafka broker එක background start කරයි. `.env` හි `KAFKA_LAN_HOST` නිවැරදි LAN IP විය යුතුයි.

### 6.2 Kafka status 🟢

```bash
docker compose -f compose.kafka.yml ps
```

**කරන්නේ:** Kafka Compose project එකේ running services පෙන්වනවා.

### 6.3 Kafka startup logs 🟢

```bash
docker compose -f compose.kafka.yml logs --tail 100 kafka
```

**කරන්නේ:** startup errors සහ broker listeners පරීක්ෂා කරනවා.

### 6.4 Kafka host address reachable ද? 🟢

```bash
nc -vz 10.20.11.179 9092
```

**කරන්නේ:** host එකේ Kafka TCP port 9092 open ද බලනවා. `succeeded` ලැබුණත් Kafka metadata/advertised listener හරිද verify කිරීමට `kcat -L` අවශ්‍යයි.

### 6.5 Kafka stop 🟡

```bash
docker compose -f compose.kafka.yml stop kafka
```

**කරන්නේ:** Kafka container stop කරනවා; persistent Kafka topic/message volume එක නොමකයි.

### 6.6 Kafka නැවත start 🟡

```bash
docker compose -f compose.kafka.yml start kafka
```

**කරන්නේ:** existing Kafka container නැවත start කරනවා.

---

## 7. Kafka topics — create/list/describe

**Official application topics:** `cinema.catalog`, `reservation.requests`, `reservation.results`. Broker එකේ `auto.create.topics.enable=false` නිසා required topics manually create කිරීමට සිදුවිය හැකියි. **මේ commands Cinema laptop එකෙන් execute කරන්න.**

### 7.1 Existing topics list 🟢

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --list
```

**කරන්නේ:** Kafka container internal listener එකෙන් topics list කරනවා. `kafka:19092` භාවිත කරන්නේ **container තුළ පමණයි**.

### 7.2 `cinema.catalog` create 🟡

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --create --if-not-exists --topic cinema.catalog --partitions 1 --replication-factor 1
```

**කරන්නේ:** Cinema → Fan catalog snapshots සඳහා official topic create කරනවා. තිබේ නම් skip කරනවා.

### 7.3 `reservation.requests` create 🟡

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --create --if-not-exists --topic reservation.requests --partitions 1 --replication-factor 1
```

**කරන්නේ:** Fan → Cinema booking request topic create කරනවා.

### 7.4 `reservation.results` create 🟡

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --create --if-not-exists --topic reservation.results --partitions 1 --replication-factor 1
```

**කරන්නේ:** Cinema → Fan reservation decision/result topic create කරනවා.

### 7.5 Official topics තුන එක command එකෙන් create 🟡 (optional)

```bash
for topic in cinema.catalog reservation.requests reservation.results; do docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --create --if-not-exists --topic "$topic" --partitions 1 --replication-factor 1; done
```

**කරන්නේ:** ඉහත official topics තුනටම `--if-not-exists` සමඟ create requests යවනවා. වෙන වෙනම commands run කරලා තිබේ නම් නැවත අවශ්‍ය නැහැ.

### 7.6 ඔබ සඳහන් කළ `cine.catalog-test` **test topic** create 🟡

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --create --if-not-exists --topic cine.catalog-test --partitions 1 --replication-factor 1
```

**කරන්නේ:** test message produce/read කිරීම සඳහා වෙනම topic create කරනවා. **Application එක default ලෙස මේ topic එකට publish කරන්නේ නැහැ.**

### 7.7 Topic details 🟢

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --describe --topic cinema.catalog
```

**කරන්නේ:** partitions, replication factor, leader, ISR යනාදිය පෙන්වනවා.

### 7.8 Consumer groups list 🟢

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:19092 --list
```

**කරන්නේ:** broker එකේ consumer groups ලැයිස්තුව බලනවා.

### 7.9 Cinema reservation consumer group inspect 🟢

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:19092 --describe --group cinema-reservation-service
```

**කරන්නේ:** consumer offsets/lag පෙන්වනවා. Consumer එක enable කරලා නොමැති නම් group එක නොතිබිය හැකියි; එය හදිසි error එකක් නොවේ.

---

## 8. kcat — monitor, read, produce

`kcat` කියන්නේ Kafka protocol හරහා broker එකට connect වෙන external client එකක්. Terminal එක Cinema laptop හෝ broker වෙත LAN access ඇති Fan laptop එකක් විය හැකියි. **IP වෙනස් නම් `$KAFKA_BROKER` update කරන්න.**

### 8.1 Broker metadata 🟢

```bash
kcat -b "$KAFKA_BROKER" -L
```

**කරන්නේ:** broker සහ topics metadata ලබාගනී. `10.20.11.179:9092` වෙත connect වුණත් metadata එකේ වැරදි advertised IP තිබුණොත් client පසුව fail වෙන්න පුළුවන්.

### 8.2 Real catalog topic — **අලුතින් එන messages පමණක්** 🟢

```bash
kcat -b "$KAFKA_BROKER" -t cinema.catalog -C -o end -f 'Key: %k\nValue: %s\n'
```

**කරන්නේ:** `cinema.catalog` topic එකේ command එක start කළ පසු **නව messages** පමණක් monitor කරනවා. ඔබ ඉල්ලූ format එකම. Message එකක් තවම publish නොවුණොත් terminal එක wait වෙනවා; Ctrl+C දී නවත්වන්න.

### 8.3 Real catalog topic — පරණ messages ඇතුළුව 🟢

```bash
kcat -b "$KAFKA_BROKER" -t cinema.catalog -C -o beginning -e -f 'Topic: %t | Partition: %p | Offset: %o\nKey: %k\nValue: %s\n---\n'
```

**කරන්නේ:** retained beginning සිට messages read කරනවා. `-e` නිසා current end එකට ගියාම exit වෙනවා. Large topic එකක් නම් output විශාල විය හැකියි.

### 8.4 Fan booking requests — live monitor 🟢

```bash
kcat -b "$KAFKA_BROKER" -t reservation.requests -C -o end -f 'Key: %k\nValue: %s\n'
```

**කරන්නේ:** Fan backend එකෙන් එන නව CREATE/CANCEL requests නිරීක්ෂණය කරනවා. Read-only; reservation create කරන්නේ නැහැ.

### 8.5 Cinema booking results — live monitor 🟢

```bash
kcat -b "$KAFKA_BROKER" -t reservation.results -C -o end -f 'Key: %k\nValue: %s\n'
```

**කරන්නේ:** Cinema backend publish කරන CONFIRMED/REJECTED සහ supported cancellation outcomes නිරීක්ෂණය කරනවා.

### 8.6 ඔබ දුන් exact test topic monitor 🟢

```bash
kcat -b 10.20.11.179:9092 -t cine.catalog-test -C -o end -f 'Key: %k\nValue: %s\n'
```

**කරන්නේ:** `cine.catalog-test` වෙත **නව test messages** එන තුරු බලා සිටිනවා. **මුලින් 7.6 මඟින් topic create කරන්න.** මෙය `cinema.catalog` නොවේ.

### 8.7 Test topic එකට harmless message එකක් publish 🟡 (test topic only)

```bash
printf '%s\n' 'demo-1|{"kind":"TEST_ONLY","message":"Hello from kcat"}' | kcat -b "$KAFKA_BROKER" -t cine.catalog-test -P -K '|'
```

**කරන්නේ:** `cine.catalog-test` topic එකට `demo-1` key එක සහ JSON payload එක publish කරනවා. **Real reservation requests topic එකට publish නොකරයි.** 8.6 හි monitor terminal එකෙන් result බලන්න.

### 8.8 Test topic history read 🟢

```bash
kcat -b "$KAFKA_BROKER" -t cine.catalog-test -C -o beginning -e -f 'Key: %k\nValue: %s\n'
```

**කරන්නේ:** test topic එකේ පවතින messages read කරලා current end එකේ exit වෙනවා.

### 8.9 Consumer metadata short output 🟢

```bash
kcat -b "$KAFKA_BROKER" -L -t cinema.catalog
```

**කරන්නේ:** topic-specific broker metadata ලබාගන්නවා.

### 8.10 🔴 Real reservation request publish කිරීම ගැන

`reservation.requests` topic එකට `kcat -P` භාවිත කර real booking JSON publish කළොත් Cinema consumer enabled ඇති විට **actual PostgreSQL reservations සහ seat allocations වෙනස් විය හැකියි**. එබැවින් මේ guide එක default ලෙස ඒ command එක executable උදාහරණයක් ලෙස නොදක්වයි. Integration demonstration සඳහා **නිවැරදි existing test showtime + අලුත් UUID + test-only customer/seat data** තහවුරු කරලා partner සමඟ coordinate කරන්න. `app.kafka.reservation.consumer-enabled=false` නම් message එක process නොවිය හැකියි.

---

## 9. Kafka CLI — inside container

Apache Kafka Docker image එකේ CLI scripts සඳහා `/opt/kafka/bin/` භාවිත කරනවා. මෙහි `kafka:19092` internal listener එකයි.

### 9.1 Topic list 🟢

```bash
docker exec cine-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:19092 --list
```

**කරන්නේ:** topic names ලබාගන්නවා.

### 9.2 Catalog message console consumer 🟢

```bash
docker exec -it cine-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:19092 --topic cinema.catalog --property print.key=true --property key.separator=' => '
```

**කරන්නේ:** `cinema.catalog` topic එකේ **අලුතින් එන** messages console එකේ පෙන්වනවා. Ctrl+C exit.

### 9.3 Previous catalog messages too 🟢

```bash
docker exec -it cine-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:19092 --topic cinema.catalog --from-beginning --property print.key=true --property key.separator=' => '
```

**කරන්නේ:** retained messages මුල සිට පෙන්වමින් අලුත් messages සඳහාත් wait වෙනවා.

### 9.4 Reservation results console consumer 🟢

```bash
docker exec -it cine-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:19092 --topic reservation.results --property print.key=true --property key.separator=' => '
```

**කරන්නේ:** Cinema reservation outcomes stream කරනවා.

### 9.5 Kafka container shell 🟢

```bash
docker exec -it cine-kafka bash
```

**කරන්නේ:** Kafka container එකේ shell එකට යනවා. Shell ඇතුළේ `exit` command එකෙන් පිටවෙන්න. මෙහි කුමන commands execute කරනවාද කියන එක අනුව state වෙනස් විය හැකියි.

---

## 10. gRPC — compile, call with grpcurl

**Source:** `backend/src/main/proto/catalog.proto` · **Service:** `cinecinema.catalog.v1.CatalogService` · **RPC:** `ListShowtimes` · **Port:** `9090`. මේ RPC එක **server-streaming** (එක් request එකකට showtime snapshots 0..N). Spring Boot backend start නොකර gRPC call වැඩ කරන්නේ නැහැ.

### 10.1 gRPC proto generated Java files build 🟡 (build output only)

**Root සිට:**

```bash
cd backend
```

```bash
./gradlew generateProto
```

**කරන්නේ:** Gradle protobuf plugin configured නම් authored `src/main/proto/catalog.proto` අනුව generated Java/gRPC sources සාදනවා.

```bash
./gradlew compileJava
```

**කරන්නේ:** Java backend compile කරනවා. Generated files/build output පමණක් වෙනස් වෙයි.

```bash
cd ..
```

**කරන්නේ:** නැවත project root එකට යනවා.

### 10.2 gRPC server start 🟡

```bash
cd backend
```

```bash
./gradlew bootRun
```

**කරන්නේ:** Spring Boot backend start වෙනවා; එය REST `8082` සහ configured gRPC `9090` දෙකම host කරනවා. **වෙනම standalone gRPC server/container එකක් start කරන්න අවශ්‍ය නැහැ.** Terminal එක open තබන්න.

**ඊළඟ gRPC commands සඳහා වෙනත් terminal එකක root එකට යන්න:**

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
```

### 10.3 gRPC port listening ද? 🟢

```bash
ss -lnt | grep ':9090'
```

**කරන්නේ:** port 9090 listen වෙනවාද බලනවා. `ss` output පෙන්වීම තනිව RPC success තහවුරු නොකරයි.

### 10.4 grpcurl — `.proto` source අනුව service list 🟢

```bash
grpcurl -plaintext -import-path backend/src/main/proto -proto catalog.proto localhost:9090 list
```

**කරන්නේ:** local proto definition එක භාවිත කර gRPC service descriptions load කරයි. **Server reflection enabled නොවුණත් වැඩ කළ හැකියි.** Expected service: `cinecinema.catalog.v1.CatalogService`.

### 10.5 grpcurl — method details 🟢

```bash
grpcurl -plaintext -import-path backend/src/main/proto -proto catalog.proto localhost:9090 describe cinecinema.catalog.v1.CatalogService.ListShowtimes
```

**කරන්නේ:** `ListShowtimes` RPC input/output signature පෙන්වනවා.

### 10.6 grpcurl — actual catalog streaming RPC 🟢 (read-only gRPC call)

```bash
grpcurl -plaintext -import-path backend/src/main/proto -proto catalog.proto -d '{}' localhost:9090 cinecinema.catalog.v1.CatalogService/ListShowtimes
```

**කරන්නේ:** Cinema backend DB එකේ showtime snapshots stream කර JSON ලෙස terminal එකේ පෙන්වනවා. `ListShowtimesRequest` empty බැවින් `{}`. Record zero නම් empty stream විය හැකියි.

### 10.7 Output file එකකට save 🟢 (local file created)

```bash
grpcurl -plaintext -import-path backend/src/main/proto -proto catalog.proto -d '{}' localhost:9090 cinecinema.catalog.v1.CatalogService/ListShowtimes > /tmp/cine-grpc-showtimes.json
```

**කරන්නේ:** gRPC output `/tmp/cine-grpc-showtimes.json` file එකට redirect කරනවා. Server-side data වෙනස් නොවේ. Multiple streamed JSON objects ලැබිය හැකි නිසා file එක single JSON array එකක් ලෙස assume කරන්න එපා.

### 10.8 Reflection-enabled නම් පමණක් — `list` 🟢

```bash
grpcurl -plaintext localhost:9090 list
```

**කරන්නේ:** server reflection මඟින් services list කරනවා. `server does not support reflection` error ආවොත් 10.4 වැනි `-proto` command භාවිත කරන්න.

### 10.9 Fan laptop එකෙන් Cinema gRPC reach කරන්න 🟢

```bash
nc -vz 10.20.11.179 9090
```

**කරන්නේ:** Fan laptop එකෙන් Cinema gRPC TCP port එක reachable ද බලනවා. Machine IP වෙනස් නම් නිවැරදි IP දාන්න.

**Fan laptop එකේ දේශීය `catalog.proto` copy එක තිබේ නම්:**

```bash
grpcurl -plaintext -import-path ./proto -proto catalog.proto -d '{}' 10.20.11.179:9090 cinecinema.catalog.v1.CatalogService/ListShowtimes
```

**කරන්නේ:** Fan laptop එකේ working directory තුළ `./proto/catalog.proto` තිබේ නම් Cinema server එකෙන් showtime snapshots ගන්නවා. **`./proto` කියන path එක ඔබගේ actual location එකට ගැළපෙන්න වෙනස් කරන්න.** Shared repository `proto/` copy එක තිබෙනවාද පරීක්ෂා කරන්න.

---

## 11. grpcui — Browser UI

`grpcui` කියන්නේ browser හරහා gRPC RPC methods invoke කිරීමට උපකාරී වන **local web UI** එකක්. Cinema server එක port `9090` මත running තිබිය යුතුයි.

### 11.1 Root සිට grpcui start (recommended) 🟡 (local UI server)

```bash
grpcui -plaintext -import-path backend/src/main/proto -proto catalog.proto -bind 127.0.0.1 -port 8089 localhost:9090
```

**කරන්නේ:** `catalog.proto` metadata භාවිත කර local-only grpcui browser app එක port **8089** හි start කරනවා. Backend gRPC endpoint `localhost:9090` වෙත connect වෙනවා. Terminal එක open තබන්න.

### 11.2 Browser URL 🟢

```text
http://127.0.0.1:8089
```

**කරන්නේ:** browser එකේ grpcui form එක open කරන්න. `cinecinema.catalog.v1.CatalogService` → `ListShowtimes` තෝරලා `{}` request එක invoke කළ හැකියි. **gRPC UI port 8089; gRPC server port 9090.**

### 11.3 Reflection enabled නම් simpler grpcui 🟡

```bash
grpcui -plaintext -bind 127.0.0.1 -port 8089 localhost:9090
```

**කරන්නේ:** server reflection භාවිත කර grpcui start කරනවා. Reflection disabled නම් 11.1 command භාවිත කරන්න.

### 11.4 grpcui stop 🟡

```text
Ctrl+C
```

**කරන්නේ:** grpcui start කළ terminal එකේ Ctrl+C දී **grpcui web UI process එක පමණක්** නවත්වනවා. Spring Boot gRPC server එක එයින් නවතින්නේ නැහැ.

---

## 12. n8n — Docker & editor

### 12.1 n8n start 🟡

```bash
docker compose -f chatbot/compose.yaml up -d n8n
```

**කරන්නේ:** `chatbot/compose.yaml` මඟින් local n8n Docker container start කරනවා.

### 12.2 n8n status 🟢

```bash
docker compose -f chatbot/compose.yaml ps
```

**කරන්නේ:** n8n running ද බලනවා.

### 12.3 n8n logs live 🟢

```bash
docker compose -f chatbot/compose.yaml logs -f n8n
```

**කරන්නේ:** n8n runtime logs පෙන්වනවා. Ctrl+C දී logs view එක stop කරන්න.

### 12.4 n8n editor 🟢

```text
http://127.0.0.1:5678
```

**කරන්නේ:** browser එකෙන් n8n owner login/workflow editor open කරන්න. Compose config එක editor එක **loopback** හි පමණක් expose කරයි; LAN සිට directly access නොවන ලෙසයි.

### 12.5 n8n HTTP check 🟢

```bash
curl -i http://127.0.0.1:5678/
```

**කරන්නේ:** local editor HTTP endpoint එකට connectivity පරීක්ෂා කරනවා. HTML/redirect response ලැබිය හැකියි. **Webhook URL සහ private secret public කරන්න එපා.**

### 12.6 n8n stop 🟡

```bash
docker compose -f chatbot/compose.yaml stop n8n
```

**කරන්නේ:** n8n container stop කරනවා; `n8n_data` volume නොමකයි. Workflow/credentials volume එක පවතිනවා.

---

## 13. Spring Boot backend

### 13.1 Backend folder එකට යන්න 🟢

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/backend
```

**කරන්නේ:** Gradle wrapper (`./gradlew`) ඇති directory එකට යනවා.

### 13.2 Gradle version 🟢

```bash
./gradlew --version
```

**කරන්නේ:** Java/Gradle toolchain version බලනවා.

### 13.3 Compile backend 🟡 (build output)

```bash
./gradlew compileJava
```

**කරන්නේ:** main Java code compile කරනවා; source code edit නොකරයි.

### 13.4 Run backend (REST + gRPC) 🟡

```bash
./gradlew bootRun
```

**කරන්නේ:** Spring Boot start කර REST `8082`, gRPC `9090` configure කරයි. DB/Kafka environment සහ services ready විය යුතුයි. Terminal එක open තබන්න. **Ctrl+C** දී backend stop කරන්න.

### 13.5 Enable `dev` profile (development only!) 🟡

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

**කරන්නේ:** `@Profile("dev")` controllers, උදා: `/api/dev/reservations` හා `/api/dev/catalog/publish-live/{showtimeId}`, enable කර backend start කරනවා. මේ endpoints **real database/Kafka වෙනස් කළ හැකියි**, එබැවින් real dataset එකේ test කරන්න එපා.

### 13.6 Reservation Kafka consumer explicitly enable 🟡🔴 (real messages processed)

```bash
./gradlew bootRun --args='--app.kafka.reservation.consumer-enabled=true'
```

**කරන්නේ:** Kafka `reservation.requests` listener enable කරයි. **Already queued messages process විය හැකි නිසා real reservations/seat state වෙනස් විය හැකියි.** Partner සමඟ agree කළ පසු පමණක් භාවිත කරන්න.

### 13.7 Gradle tests 🟡 (tests may need services)

```bash
./gradlew test
```

**කරන්නේ:** configured JUnit tests run කරනවා. Integration tests test configuration අනුව DB/Kafka භාවිත කළ හැකි නිසා ඒවා පරීක්ෂා කරන්න.

### 13.8 Backend test reports 🟢

```bash
ls build/reports/tests/test/
```

**කරන්නේ:** generated test report location පෙන්වනවා. `index.html` browser එකෙන් open කළ හැකියි.

### 13.9 REST hello 🟢

```bash
curl -i http://localhost:8082/api/hello
```

**කරන්නේ:** backend connectivity පරීක්ෂා කරන public smoke endpoint එක. Expected HTTP 200 සහ `Cinema back-end is running.` වැනි body එකක්.

### 13.10 Backend configuration keys inspection 🟢

```bash
grep -nE '^(server.port|spring.grpc.server.port|spring.grpc.server.address|app.kafka\.|spring.kafka.bootstrap-servers|app.chatbot.webhook-url)' src/main/resources/application.properties
```

**කරන්නේ:** port, Kafka feature flags, n8n URL template පෙන්වනවා. **Secrets-containing lines output නොකිරීමට** pattern සීමා කර ඇත.

---

## 14. React frontend

### 14.1 Frontend folder එකට යන්න 🟢

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/frontend
```

**කරන්නේ:** Vite frontend project එකට යනවා.

### 14.2 Install dependencies 🟡 (first-time / lockfile sync)

```bash
npm ci
```

**කරන්නේ:** `package-lock.json` අනුව dependencies install කරනවා. `node_modules` overwrite විය හැකියි; source/lockfile සාමාන්‍යයෙන් edit නොකරයි.

### 14.3 Run React UI 🟡

```bash
npm run dev
```

**කරන්නේ:** Vite dev server start කරනවා. Browser: `http://localhost:5173`. `/api` requests Spring Boot `http://localhost:8082` වෙත proxy කරනවා. Terminal open තබන්න.

### 14.4 Build frontend 🟡 (build output)

```bash
npm run build
```

**කරන්නේ:** frontend assets compile කර `dist/` folder එකට දානවා.

### 14.5 Frontend tests 🟡

```bash
npm test
```

**කරන්නේ:** `package.json` අනුව `node --test src/lib/*.test.js` tests run කරනවා. දැනට package එකේ `lint` script නොමැති නිසා `npm run lint` default ලෙස run කරන්න එපා.

### 14.6 Frontend UI 🟢

```text
http://localhost:5173
```

**කරන්නේ:** Cinema Manager login/dashboard/pages access කරන browser address එක. Project version අනුව `/history` route එක අලුතින් implement කර තිබේ නම් එයද මෙතැනින් access කළ හැකියි.

---

## 15. REST API / Postman / JWT

### 15.1 Public backend health 🟢

```bash
curl -i http://localhost:8082/api/hello
```

**කරන්නේ:** REST server reachable ද verify කරනවා.

### 15.2 Manager JWT සුරක්ෂිතව ලබාගැනීම 🟢 (authentication request)

**Backend running තිබිය යුතුයි. `jq` install වී තිබිය යුතුයි.**

```bash
read -rp 'Cinema manager email: ' CINEMA_EMAIL
```

**කරන්නේ:** email terminal variable එකට ලබාගන්නවා.

```bash
read -rsp 'Cinema manager password: ' CINEMA_PASSWORD; echo
```

**කරන්නේ:** password screen එකේ නොපෙන්වා terminal variable එකට ලබාගන්නවා. Shell history එකට literal password command line එකක type නොකරන්න.

```bash
CINEMA_JWT="$(curl -fsS -X POST http://localhost:8082/api/auth/login -H 'Content-Type: application/json' -d "$(jq -n --arg email "$CINEMA_EMAIL" --arg password "$CINEMA_PASSWORD" '{email:$email,password:$password}')" | jq -r '.accessToken // empty')"
```

**කරන්නේ:** real `LoginResponse.accessToken` field එකෙන් JWT ලබාගෙන shell variable එකක තබාගන්නවා; print කරන්නේ නැහැ. Wrong credentials නම් curl error හෝ empty token විය හැකියි.

```bash
unset CINEMA_PASSWORD
```

**කරන්නේ:** plaintext password shell variable එකෙන් ඉවත් කරනවා.

```bash
if [ -n "$CINEMA_JWT" ]; then echo 'JWT captured'; else echo 'JWT missing — check login/credentials'; fi
```

**කරන්නේ:** secret එක print නොකර token ලැබී තිබේද verify කරනවා.

### 15.3 Protected manager profile 🟢

```bash
curl -sS -H "Authorization: Bearer $CINEMA_JWT" http://localhost:8082/api/cinema/profile | jq .
```

**කරන්නේ:** authenticated Cinema profile එක read කරනවා.

### 15.4 Showtimes 🟢

```bash
curl -sS -H "Authorization: Bearer $CINEMA_JWT" http://localhost:8082/api/showtimes | jq .
```

**කරන්නේ:** showtimes list කරනවා.

### 15.5 Seat availability 🟢

```bash
curl -sS -H "Authorization: Bearer $CINEMA_JWT" http://localhost:8082/api/showtimes/1/seats | jq .
```

**කරන්නේ:** **showtime ID 1 පවතිනවා නම්** seat availability read කරයි. අවශ්‍ය නම් `/1/` වෙනුවට actual showtime ID දාන්න.

### 15.6 Current reservations 🟢 (sensitive data)

```bash
curl -sS -H "Authorization: Bearer $CINEMA_JWT" http://localhost:8082/api/reservations | jq .
```

**කරන්නේ:** Managerට authorization ඇති reservation data read කරනවා. Customer personal information ඇතුළත් විය හැකි නිසා output public share කරන්න එපා.

### 15.7 Archived reservations / History API 🟢 (sensitive data)

```bash
curl -sS -H "Authorization: Bearer $CINEMA_JWT" http://localhost:8082/api/reservations/archive | jq .
```

**කරන්නේ:** archived booking/payment records read කරනවා. Empty array `[]` නම් historical archive record නැති වීම විය හැකියි; authentication/API failure වෙන් කර verify කරන්න.

### 15.8 Public vs unauthorized check 🟢

```bash
curl -i http://localhost:8082/api/reservations
```

**කරන්නේ:** JWT නැති request එකට expected `401 Unauthorized` ලැබේද check කරනවා.

### 15.9 Postman files 🟢

```bash
ls postman/
```

**කරන්නේ:** **project root** එකේ සිට Postman collection/environment/documentation files list කරනවා. `frontend/` folder එකෙන් නැවත root එකට `cd ..` යන්න.

```bash
python3 -m json.tool postman/Cine_Cinema_Complete_API_Tests.postman_collection.json > /dev/null
```

**කරන්නේ:** collection JSON syntax valid ද check කරනවා; HTTP calls නොයවයි.

```bash
python3 -m json.tool postman/Cine_Cinema_Local.postman_environment.json > /dev/null
```

**කරන්නේ:** environment JSON syntax valid ද check කරනවා.

**Postman UI:** `postman/` හි collection JSON සහ environment JSON Postman Desktop → **Import** තුළ select කරන්න. Environment `baseUrl=http://localhost:8082`, JWT/password fields private තබාගන්න. JSON syntax validation ≠ APIs live verified.

> **අවවාදය:** Chatbot REST `POST /api/chatbot/message` සාමාන්‍යයෙන් n8n/AI API call කරන නිසා paid model usage ඇති විය හැකියි. මෙහි automated chatbot request command එකක් දාලා නැහැ.

---

## 16. Network and troubleshooting

### 16.1 Ports 5432/8082/9090/9092/5678/5173 බලන්න 🟢

```bash
ss -lnt | grep -E ':(5432|8082|9090|9092|5678|5173)\b'
```

**කරන්නේ:** host එකේ listen වෙන relevant TCP ports පෙන්වනවා. Port නොපෙනුණොත් corresponding service start වී නැති විය හැකියි.

### 16.2 Cinema machine IPv4 details 🟢

```bash
ip -br -4 addr
```

**කරන්නේ:** network interfaces සහ IPv4 addresses සරලව පෙන්වනවා.

### 16.3 Host firewall status 🟢

```bash
sudo ufw status
```

**කරන්නේ:** Ubuntu firewall rules status පෙන්වනවා. **Security හේතු නිසා මෙහි firewall disable command එකක් දී නැහැ.**

### 16.4 Fan laptop → Kafka TCP check 🟢

```bash
nc -vz 10.20.11.179 9092
```

**කරන්නේ:** Kafka TCP listener reachable ද check කරනවා. Fan machine එකේ terminal එකෙන් run කරන්න.

### 16.5 Fan laptop → gRPC TCP check 🟢

```bash
nc -vz 10.20.11.179 9090
```

**කරන්නේ:** gRPC TCP reachable ද check කරනවා.

### 16.6 Kafka timeout / `LEADER_NOT_AVAILABLE` / wrong broker address

```bash
kcat -b 10.20.11.179:9092 -L
```

**කරන්නේ:** broker metadata සහ advertised address check කරනවා. `KAFKA_LAN_HOST` තවම old IP නම් `.env` update කර broker restart/recreate අවශ්‍ය විය හැකියි. Container logs බලන්න; blindly reset Kafka volumes කරන්න එපා.

### 16.7 gRPC reflection error

```bash
grpcurl -plaintext -import-path backend/src/main/proto -proto catalog.proto -d '{}' localhost:9090 cinecinema.catalog.v1.CatalogService/ListShowtimes
```

**කරන්නේ:** reflection මත නොරඳා authored `.proto` මඟින් RPC එක call කරයි. Root folder සිට run කරන්න.

### 16.8 `connection refused` on gRPC

```bash
ss -lnt | grep ':9090'
```

**කරන්නේ:** backend gRPC port එක run වෙනවාද බලනවා. `./gradlew bootRun` logs ද පරීක්ෂා කරන්න.

### 16.9 `kcat: command not found`

```bash
sudo apt install -y kcat
```

**කරන්නේ:** kcat install කරනවා.

### 16.10 `grpcurl: command not found`

```bash
export PATH="$PATH:$(go env GOPATH)/bin"
```

**කරන්නේ:** Go install directory PATH එකට එකතු කරනවා. Go/install command 3.7 බලන්න.

---

## 17. Git / documentation / safe shutdown

### 17.1 Git status 🟢

```bash
git status --short
```

**කරන්නේ:** modified/untracked files බලනවා; commit නොකරයි.

### 17.2 Changed file summary 🟢

```bash
git diff --stat
```

**කරන්නේ:** tracked files වල වෙනස්වීම් summary පෙන්වනවා.

### 17.3 Documentation list 🟢

```bash
find docs -type f -name '*.md' | sort
```

**කරන්නේ:** `docs/` folder එක තිබේ නම් සියලු Markdown docs list කරනවා.

### 17.4 Safe PostgreSQL stop 🟡

```bash
docker compose stop postgres
```

**කරන්නේ:** PostgreSQL නවත්වයි; volumes delete නොකරයි.

### 17.5 Safe Kafka stop 🟡

```bash
docker compose -f compose.kafka.yml stop kafka
```

**කරන්නේ:** Kafka නවත්වයි; topic/message data persistent volume එකේ පවතී.

### 17.6 Safe n8n stop 🟡

```bash
docker compose -f chatbot/compose.yaml stop n8n
```

**කරන්නේ:** n8n නවත්වයි; workflow/credential volume තබාගනී.

> **මෙහි අරමුණ startup/shutdown guide එකක් දීමයි; `docker compose down -v`, `docker volume rm`, Kafka topic delete, `DROP TABLE`, database reset, `git reset --hard` වැනි destructive commands හිතාමතාම දී නැහැ.**

---

## 18. Daily startup/shutdown checklist

**පහත commands වෙන වෙනම run කරන්න. Backend සහ frontend වැනි foreground processes සඳහා වෙනම terminals අවශ්‍යයි.**

### Terminal A — Docker dependencies (project root)

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
```

```bash
docker compose up -d postgres
```

```bash
docker compose -f compose.kafka.yml up -d kafka
```

```bash
docker compose -f chatbot/compose.yaml up -d n8n
```

```bash
docker compose ps
```

```bash
docker compose -f compose.kafka.yml ps
```

```bash
docker compose -f chatbot/compose.yaml ps
```

**කරන්නේ:** PostgreSQL, Kafka, n8n start කර status බලනවා. Kafka topics already තිබේද section 7 අනුව verify කරන්න.

### Terminal B — Spring Boot (REST + gRPC)

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/backend
```

```bash
./gradlew bootRun
```

**කරන්නේ:** Cinema backend `8082` REST + `9090` gRPC run කරයි. `Ctrl+C` මඟින් stop.

### Terminal C — React

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side/frontend
```

```bash
npm run dev
```

**කරන්නේ:** Cinema frontend `5173` run කරයි. `Ctrl+C` මඟින් stop.

### Terminal D — Kafka live catalog monitor

```bash
kcat -b 10.20.11.179:9092 -t cinema.catalog -C -o end -f 'Key: %k\nValue: %s\n'
```

**කරන්නේ:** manager frontend එකෙන් catalog-impacting update කළ විට Kafka message ඇත්ද නිරීක්ෂණය කිරීම. **IP එක update කරන්න.**

### Terminal E — gRPC UI (project root)

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
```

```bash
grpcui -plaintext -import-path backend/src/main/proto -proto catalog.proto -bind 127.0.0.1 -port 8089 localhost:9090
```

**කරන්නේ:** `http://127.0.0.1:8089` වෙතින් `CatalogService.ListShowtimes` interactive invoke කිරීම.

### Safe shutdown order

1. Terminal E `Ctrl+C` → grpcui නවත්වන්න.
2. Terminal D `Ctrl+C` → kcat consumer නවත්වන්න.
3. Terminal C `Ctrl+C` → Vite නවත්වන්න.
4. Terminal B `Ctrl+C` → Spring Boot නවත්වන්න.
5. Terminal A හි පහත stop commands run කරන්න:

```bash
docker compose -f chatbot/compose.yaml stop n8n
```

```bash
docker compose -f compose.kafka.yml stop kafka
```

```bash
docker compose stop postgres
```

**කරන්නේ:** services gracefully stop කර persistent volumes රඳවාගනී.

---

## 19. Command flag cheat sheet

| Command/flag | අර්ථය |
|---|---|
| `cd` | directory එක වෙනස් කිරීම |
| `pwd` | current directory පෙන්වීම |
| `docker compose up -d` | containers background create/start කිරීම |
| `docker compose ps` | compose services status |
| `docker compose logs -f` | logs continuously බලනවා |
| `docker compose stop` | service stop; volume රැකෙනවා |
| `docker exec` | running container එකක command execute කිරීම |
| `-it` | interactive TTY; Ctrl+C/terminal UI සඳහා |
| `kcat -b HOST:PORT` | Kafka broker bootstrap address |
| `kcat -t TOPIC` | Kafka topic name |
| `kcat -C` | consumer — **read** messages |
| `kcat -P` | producer — **write** messages |
| `kcat -L` | broker/topic metadata |
| `kcat -o end` | දැනට ඇති messages වල අවසානයෙන් **new messages** බලා සිටීම |
| `kcat -o beginning` | retained messages මුල සිට read කිරීම |
| `kcat -e` | current end එකට ගියාම exit වීම |
| `kcat -f` | output formatting string |
| `kcat -K '|'` | producer input තුළ key හා value වෙන් කරන delimiter |
| `%k` | message key |
| `%s` | message value/payload |
| `%t` | topic name |
| `%p` | partition number |
| `%o` | message offset |
| `\n` in `-f` | output එකේ newline |
| `grpcurl -plaintext` | local/LAN gRPC plaintext (TLS නැති) |
| `grpcurl -proto` | compiled/reflection නොමැතිවිට source `.proto` භාවිත කිරීම |
| `grpcurl -import-path` | `.proto` search folder |
| `grpcurl -d '{}'` | empty JSON request body |
| `grpcui -port 8089` | browser UI port |
| `grpcui -bind 127.0.0.1` | browser UI එක local-only bind කිරීම |
| `Ctrl+C` | foreground command/log stream safely interrupt කිරීම |

### Core source links (repository-relative)

- [`docker-compose.yml`](../docker-compose.yml) — PostgreSQL
- [`compose.kafka.yml`](../compose.kafka.yml) — Kafka listeners and broker
- [`chatbot/compose.yaml`](../chatbot/compose.yaml) — n8n
- [`backend/src/main/resources/application.properties`](../backend/src/main/resources/application.properties) — backend ports and feature flags
- [`backend/src/main/proto/catalog.proto`](../backend/src/main/proto/catalog.proto) — gRPC API contract
- [`backend/src/main/java/com/cinemaapp/cinema/grpc/CatalogGrpcService.java`](../backend/src/main/java/com/cinemaapp/cinema/grpc/CatalogGrpcService.java) — gRPC server implementation
- [`backend/src/main/java/com/cinemaapp/cinema/kafka/ReservationKafkaConsumer.java`](../backend/src/main/java/com/cinemaapp/cinema/kafka/ReservationKafkaConsumer.java) — reservation Kafka listener
- [`frontend/vite.config.js`](../frontend/vite.config.js) — frontend API proxy
- [`postman/README_POSTMAN_TESTING.md`](../postman/README_POSTMAN_TESTING.md) — Postman-specific guide

> **Path note:** මේ relative source links ලියා තිබෙන්නේ මෙම Markdown file එක project root **`docs/CINE_CINEMA_ALL_LOCAL_COMMANDS_SI.md`** ලෙස save කරන විට වැඩ කරන ලෙසයි. File එක වෙනත් directory එකක තබනවා නම් links adjust කරන්න.

### Official CLI references

- Kafka Docker/CLI: <https://kafka.apache.org/quickstart/>
- kcat usage: <https://github.com/edenhill/kcat>
- grpcurl usage: <https://github.com/fullstorydev/grpcurl>
- grpcui usage: <https://github.com/fullstorydev/grpcui>

**අවසාන මතක් කිරීම:** `kcat`/Kafka consumer commands සාමාන්‍යයෙන් read-only. Kafka topic එකකට write (`-P`) කිරීම, backend එක consumer-enabled නම් booking business logic trigger කළ හැකියි. `cine.catalog-test` භාවිත කර harmless test messages send කරන්න; real booking topics සඳහා partner coordination සහ test-only data භාවිත කරන්න.
