# Cine Cinema — n8n Chatbot ඉගෙනීමේ මාර්ගසටහන

අපි **එක් lesson එකක් → run → test → තේරුම් ගැනීම → ඊළඟ lesson එක** ලෙස ඉගෙන ගනිමු. එක් එක් lesson එකේ **අදහස, හේතුව, කේතය/setting එක, output, errors, workflow diagram, කුඩා exercise** තිබිය යුතුයි.

## ආරක්ෂිත architecture

```mermaid
flowchart TD
  C[Cinema React] --> CB[Cinema Spring Boot :8082]
  F[Fan React] --> FB[Fan Spring Boot]
  FB -. authorized chat routing, future .-> CB
  CB --> N[n8n chatbot container :5678 localhost-only]
  N --> CREAD[Cinema read-only API]
  N --> FREAD[Fan read-only API]
  CREAD --> CDB[(Cinema PostgreSQL)]
  FREAD --> FDB[(Fan PostgreSQL)]
```

මේක **planned target design** එකක්; ක්‍රියාත්මක වී ඇති බව අදහස් නොවේ. නව chatbot endpoints තවම පරීක්ෂා/ක්‍රියාත්මක කර නැත.

- n8n එක PostgreSQL databases දෙකට කෙළින් connect කරන්නේ නැහැ.
- Cinema backend තමයි booking/seat availability වල authoritative source.
- Kafka සහ gRPC contracts වෙනස් නොකරන්න.
- Browser එකට n8n API key, manager JWT, database credentials යවන්න එපා.
- Chatbot එකෙන් මුලින් **read-only public movie / showtime / price / availability** විමසීම් පමණක් ඉඩ දෙමු.
- Booking status වැනි customer-private තොරතුරු authorization පරීක්ෂාවෙන් පසුව පමණක්.
- n8n AI Assistant (n8n editor සඳහා ඇති helper) සහ අපි හදන Cine Cinema customer chatbot වෙනස් දේවල්.

## Lessons

| පාඩම | අරමුණ | Verification |
|---|---|---|
| 3.1 | Docker Compose තුළ n8n start කිරීම | `localhost:5678` තුළ owner setup |
| 3.2 | Webhook → Set/Edit Fields → Respond to Webhook | `curl` මඟින් JSON reply |
| 3.3 | Webhook request validation, errors, authentication | Invalid input reject |
| 3.4 | HTTP Request node එකෙන් Cinema read-only API | Real movie/showtime info |
| 3.5 | සරල rule-based answer generation | Sinhala/English FAQ answers |
| 3.6 | Optional AI model credentials & restricted tools | AI + verified facts, no hallucinated prices |
| 3.7 | Spring Boot chatbot gateway/API | Browser → Backend → n8n |
| 3.8 | Cinema React `N8nAssistantSeam` integration | Mobile working chatbot UI |
| 3.9 | Fan backend and frontend integration | Same service across laptops |
| 3.10 | Security, failure handling, data privacy, tests | End-to-end checks |

> **කේත සටහන්:** JavaScript/Java comments English වලින්, ඉගෙනුම් සටහන් Sinhala වලින්. අලුත් file එකක් පරිපූර්ණ වූ පසු එහි file-by-file explanation එක `docs/si/files/` තුළ සකස් කරමු.

## පළමු lesson පස්සේ දැනගත යුතු කරුණු

1. `image` සහ `container` අතර වෙනස.
2. `ports: 127.0.0.1:5678:5678` කියන්නේ මොකක්ද?
3. Docker volume නැති වුණොත් workflows සහ owner settings වලට මොකක් වෙයිද?
4. n8n එක `cinema_db` වෙනුවට ස්වයං SQLite data store එකක් භාවිත කරන්නේ ඇයි?
5. Browser එකෙන් `localhost` සහ Docker container එකෙන් `localhost` එකම දේද?
