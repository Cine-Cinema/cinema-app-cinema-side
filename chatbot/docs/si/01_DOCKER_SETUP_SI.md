# Lesson 3.1 — Docker Compose මඟින් n8n ආරම්භ කිරීම

## 1. අද ඉලක්කය

Cine Cinema **Cinema-side** repo එක තුළ වෙනම `chatbot/` folder එකක n8n run කරමු. Backend (Spring Boot :8082), Kafka (:9092), gRPC (:9090), PostgreSQL (:5432) වෙනස් කරන්නේ නැහැ.

```text
cinema-app-cinema-side/
  backend/
  frontend/
  chatbot/
    compose.yaml
    docs/si/00_LEARNING_ROADMAP_SI.md
    docs/si/01_DOCKER_SETUP_SI.md
```

## 2. Concept: n8n කියන්නේ මොකක්ද?

n8n කියන්නේ workflows සෑදීමට භාවිත කරන automation platform එකක්. Workflow එකක් **Trigger → Logic/Action nodes → Response** ලෙස ක්‍රියා කරයි. අද chatbot AI model අවශ්‍ය නැහැ.

## 3. Terminal commands

Project root එකෙන්:

```bash
pwd
# Expected: .../Desktop/Cine Cinema/cinema-app-cinema-side

docker --version
docker compose version
docker info > /dev/null && echo 'Docker engine running'

cd chatbot
docker compose config
docker compose up -d
docker compose ps
docker compose logs --tail=40 n8n
```

**තේරුම:**

- `docker compose config`: YAML configuration එක වැරදිද කියා පරීක්ෂා කරයි.
- `up -d`: container එක background එකේ start කරයි.
- `ps`: න8n container එකේ status සහ port බලයි.
- `logs`: startup errors සඳහා logs පෙන්වයි.

Browser එකෙන් `http://localhost:5678` යන්න. පළමු වරට n8n owner account එකක් සකස් කළ යුතු විය හැක. සැබෑ password එක chat එකට හෝ GitHub එකට paste කරන්න එපා.

## 4. Compose file විස්තරය

`name: cine-cinema-n8n`: මෙම Docker Compose project එක වෙනම හඳුනාගනී.

`image`: n8n Docker image එකේ pinned version එක. හිතුවක්කාරව `latest` upgrade නොකරමු.

`127.0.0.1:5678:5678`: න8n browser/editor **මෙම laptop එකෙන් පමණක්** භාවිත කරයි. පසු lesson වල Spring Boot gateway හරහා authenticated chat requests යවමු.

`TZ` සහ `GENERIC_TIMEZONE`: ශ්‍රී ලංකා වේලාව.

`extra_hosts`: container එකෙන් Ubuntu host එකේ backend වෙත `host.docker.internal` නමින් ලඟා වීමට. අද භාවිත නොකරයි; පසුව HTTP Request node එකේ පරීක්ෂා කරමු.

`n8n_data` volume: n8n workflow editor settings, credentials සහ built-in SQLite store පවත්වා ගනී. මෙය cinema PostgreSQL volume එක නොවේ. `docker compose down -v` **ක්‍රියාත්මක නොකරන්න**; එය volume data මකා දැමීමට හැක.

## 5. Expected results

`docker compose ps` මඟින් `n8n` service එක `Up`/running ලෙස පෙන්විය යුතුයි. Browser එකෙන් n8n login/setup screen එක දිස් විය යුතුයි.

Optional HTTP test:

```bash
curl -i http://localhost:5678/healthz
```

`200 OK` සහ health response එකක් ලැබීම සාමාන්‍යයි. Endpoint එක වෙනස් නම් browser + logs වලින් test කරන්න.

## 6. Common errors

| Error | හේතුව | විසඳුම |
|---|---|---|
| `Cannot connect to Docker daemon` | Docker Engine/Desktop නවතා ඇත | Docker start කර නැවත `docker info` |
| `port is already allocated` | 5678 port භාවිතයේ | `ss -ltnp | grep 5678` හරහා හඳුනා ගන්න |
| `manifest unknown` | Image tag ලබා ගත නොහැක | official stable version verify කර compose image update කරන්න |
| Browser පිටුව නොපෙනේ | container boot නොවී ඇත / port error | `docker compose logs --tail=80 n8n` |
| Owner login නැතිවේ | volume හෝ account issue | `down -v` භාවිත නොකර logs පරීක්ෂා කරන්න |

## 7. Stop / Restart

```bash
# chatbot/ තුළ සිට
docker compose stop   # stops n8n, does NOT remove saved workflows
docker compose start  # starts it again
docker compose logs -f n8n   # follow logs; Ctrl+C exits log viewer
```

## 8. දැන් තේරුම් ගැනීම පරීක්ෂා කරන්න

1. n8n container එකට Cinema PostgreSQL එකට direct access දෙන්නෙ නැත්තේ ඇයි?
2. `docker compose stop` සහ `docker compose down -v` වෙනස මොකක්ද?
3. `localhost:5678` Browser එකෙන් පෙන්වුවත් Fan laptop එකෙන් එය දැකිය හැකිද? ඇයි?

ඊළඟ lesson එක `3.2`: **Webhook → Edit Fields → Respond to Webhook**. `curl` request එකකට සරල JSON පිළිතුරක් ලබාදෙමු.
