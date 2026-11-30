# Workflow 09 — Planned n8n AI Chatbot Integration (PLANNED — Not Yet Implemented)

> 📋 **තත්ත්වය: PLANNED ONLY.** මෙම repository එකේ n8n webhook හෝ AI chatbot backend endpoint එකක් **තවම implement කර නැත**. Frontend එකේ ඇත්තේ `src/lib/assistant.js` සහ `src/components/N8nAssistantSeam.jsx` යන **isolated UI seam** එක පමණි (`Not connected yet`).

---

## 1. අනාගතයේ ක්‍රියාත්මක වීමට සැලසුම් කළ ආකාරය (Planned Architecture)

```mermaid
flowchart LR
    Manager["Cinema Manager\n(React UI :5173)"] -->|"JWT + Question\n(POST /api/assistant/query - PLANNED)"| Spring["Cinema Spring Boot\n(JWT Auth + Read-Only Query Service)"]
    Spring -->|"Safe Context / Read-only Data"| N8N["n8n AI Workflow\n(Webhook + LLM)"]
    N8N -->|"Structured Answer"| Spring
    Spring -->|"Sanitized Response"| Manager
    Spring -.->|"Read-Only JPA Queries\n(NO direct n8n -> DB access!)"| DB[("Cinema PostgreSQL")]
```

---

## 2. අනිවාර්ය ආරක්ෂක සීමා (Security & Privacy Boundaries)

1. **n8n වෙත Direct PostgreSQL Access තහනම්:**
   - n8n workflow එකට DB username/password හෝ write queries ලබා නොදේ; Spring Boot හරහා පමණක් read-only, scoped DTO දත්ත ලබා දිය යුතුය.
2. **React කිසිවිටෙක n8n Secrets තබා නොගනී:**
   - React browser එකෙන් කෙලින්ම n8n webhook secret/API key call නොකරයි. සියල්ල Spring Boot JWT layer එක හරහා යයි.
3. **PII / Customer Data Protection:**
   - Reservations summary අසන විට පවා අනවශ්‍ය personal details හෝ password hashes AI model එකට නොයැවිය යුතුය.
4. **n8n Unavailable Fallback:**
   - n8n server එක offline නම්, Cinema Manager UI එකේ Movie, Showtime, Seat, හා Payment කටයුතු කිසිදු බාධාවකින් තොරව සාමාන්‍ය පරිදි ක්‍රියාත්මක විය යුතුය; Assistant seam එක පමණක් `"Assistant temporarily unavailable"` ලෙස graceful error පෙන්වයි.
5. **වත්මන් React UI Seam (`N8nAssistantSeam.jsx`):**
   - Sidebar හි `"Meet your AI assistant — Not connected yet"` card එක click කළ විට architectural seam modal එක විවෘත වන අතර, fake AI replies කිසිවක් නිපදවන්නේ නැත.
