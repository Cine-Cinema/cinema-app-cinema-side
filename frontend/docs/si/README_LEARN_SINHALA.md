# 🎬 Cine Cinema — සිංහල ඉගෙනුම් මධ්‍යස්ථානය (Sinhala Learning Academy)

සාදරයෙන් පිළිගනිමු! මෙම ලේඛන මාලාව සකස් කර ඇත්තේ **Cine Cinema (Cinema-Side)** ව්‍යාපෘතියේ සැබෑ React Frontend කේතය, Spring Boot Backend කේතය, PostgreSQL දත්ත ගබඩාව, Apache Kafka සහ gRPC සම්බන්ධතා සරල, ස්වාභාවික සිංහලෙන් පියවරෙන් පියවර ඉගෙන ගැනීම සඳහාය.

> මෙහි සඳහන් සෑම API path එකක්ම, React component නමක්ම, Java class නමක්ම සහ ක්‍රියාපටිපාටියක්ම මෙම repository එකේ **සැබෑ අවසාන කේතය** පරීක්ෂා කර ලියා ඇත.

---

## 🧭 ඉගෙන ගත යුතු අනුපිළිවෙළ (Recommended Learning Path)

1. **මුලින්ම ලොකු පින්තූරය (Big Picture) බලන්න:**
   - [01 — සමස්ත පද්ධති ගෘහ නිර්මාණය](./01_PROJECT_ARCHITECTURE_SI.md) (Cinema app vs Fan app, Kafka, gRPC, Docker, n8n planned)
   - [02 — Setup, Run සහ Debug මාර්ගෝපදේශය](./02_SETUP_RUN_DEBUG_SI.md) (Ubuntu terminal, Docker, Spring Boot, Vite, DevTools)
2. **Frontend ව්‍යුහය හා React මූලිකාංග හඳුනාගන්න:**
   - [03 — Frontend Folder සිතියම](./03_FRONTEND_FOLDER_MAP_SI.md)
   - [04 — මෙම ව්‍යාපෘතිය හරහා React මූලිකාංග](./04_REACT_BASICS_FOR_THIS_PROJECT_SI.md)
   - [05 — API, JWT Authentication සහ ආරක්ෂාව](./05_API_AND_AUTH_SI.md)
   - [06 — Design System සහ Mobile Responsiveness](./06_DESIGN_AND_RESPONSIVENESS_SI.md)
3. **Workflow-First පාඩම් (User Action + System Action එකට trace කරන්න):**
   - [Workflows සූචිය (workflows/README.md)](./workflows/README.md) — Login, Registration, Movies/Posters, Showtimes, Seat View, Customer Kafka Reservation, Manager Payment, gRPC Sync, Live Kafka Catalog, Future n8n Chatbot, Full Story, Errors & Security.
4. **File-by-File Code Guides (එක් එක් ගොනුවේ කේතය ගැඹුරින්):**
   - [Source Files සූචිය (files/README.md)](./files/README.md) — සෑම `.jsx`, `.js`, `.css`, සහ config ගොනුවකටම වෙනම සිංහල මාර්ගෝපදේශයක්.
5. **ප්‍රායෝගික පාඩම්, QA සහ වචන මාලාව:**
   - [07 — ප්‍රායෝගික පාඩම් 15 (Hands-on Lessons)](./07_HANDS_ON_LESSONS_SI.md)
   - [08 — Frontend QA Checklist සහ පරීක්ෂණ වාර්තාව](./08_FRONTEND_QA_CHECKLIST_SI.md)
   - [09 — ඉගෙනුම් පාරිභාෂික ශබ්දකෝෂය (Glossary)](./09_LEARNING_GLOSSARY_SI.md)
   - [00 — Repository Audit සහ සැලැස්ම](./00_AUDIT_AND_PLAN_SI.md)
   - [99 — අවසාන සම්පූර්ණ කිරීමේ වාර්තාව (Completion Report)](./99_COMPLETION_REPORT_SI.md)

---

## 📋 පූර්ව අවශ්‍යතා (Prerequisites)

- මූලික HTML/CSS සහ JavaScript (variables, functions, arrays, objects, promises) පිළිබඳ මූලික අවබෝධය.
- Ubuntu terminal එකේ directory මාරු කිරීම (`cd`), Node.js (`npm run dev`), Java/Gradle (`./gradlew bootRun`) run කිරීම.
- Browser DevTools (**Network** tab සහ **Console**) විවෘත කර බැලීමට හැකි වීම.

---

## 🗂️ සම්පූර්ණ ලේඛන සූචිය (Master Table of Contents)

### ප්‍රධාන මාර්ගෝපදේශ (Core Guides)
| ලිපිගොනුව | අන්තර්ගතය |
|---|---|
| [00_AUDIT_AND_PLAN_SI.md](./00_AUDIT_AND_PLAN_SI.md) | Repository audit, සොයාගත් දෝෂ සහ කළ වැඩ සැලැස්ම |
| [01_PROJECT_ARCHITECTURE_SI.md](./01_PROJECT_ARCHITECTURE_SI.md) | Cinema & Fan apps, DBs, REST, JWT, Kafka, gRPC, n8n (planned) |
| [02_SETUP_RUN_DEBUG_SI.md](./02_SETUP_RUN_DEBUG_SI.md) | Ubuntu terminal paths, Docker, Backend, Frontend run/debug commands |
| [03_FRONTEND_FOLDER_MAP_SI.md](./03_FRONTEND_FOLDER_MAP_SI.md) | `frontend/` ගොනු ව්‍යුහය සහ දත්ත ගලායාම |
| [04_REACT_BASICS_FOR_THIS_PROJECT_SI.md](./04_REACT_BASICS_FOR_THIS_PROJECT_SI.md) | JSX, hooks, forms, routing, CSS media queries සැබෑ උදාහරණ සමඟ |
| [05_API_AND_AUTH_SI.md](./05_API_AND_AUTH_SI.md) | සියලු verified REST endpoints, JWT, 401/403, proxy vs CORS |
| [06_DESIGN_AND_RESPONSIVENESS_SI.md](./06_DESIGN_AND_RESPONSIVENESS_SI.md) | White/violet theme, breakpoints (`320px–1440px`), accessibility |
| [07_HANDS_ON_LESSONS_SI.md](./07_HANDS_ON_LESSONS_SI.md) | පියවරෙන් පියවර ප්‍රායෝගික පාඩම් 15 සහ quizzes |
| [08_FRONTEND_QA_CHECKLIST_SI.md](./08_FRONTEND_QA_CHECKLIST_SI.md) | Pass / Fail / Not Run පරීක්ෂණ වාර්තාව |
| [09_LEARNING_GLOSSARY_SI.md](./09_LEARNING_GLOSSARY_SI.md) | තාක්ෂණික වචන 40+ සරල සිංහල පැහැදිලි කිරීම් |
| [99_COMPLETION_REPORT_SI.md](./99_COMPLETION_REPORT_SI.md) | වෙනස් කළ ගොනු, test outputs, blockers සහ ඊළඟ පියවර |

### Workflow Guides (`workflows/`)
- [workflows/README.md](./workflows/README.md) — Workflow-first ලේඛන 12ටම (Registration ඇතුළුව) පිවිසුම.

### File-by-File Guides (`files/`)
- [files/README.md](./files/README.md) — සෑම frontend source/config ගොනුවකටම (`Register.jsx` ඇතුළුව) පිවිසුම.

---

## 🧩 කෙටි වචන මාලාව (Mini-Glossary)

- **Component (සංරචකය):** UI එකේ නැවත භාවිත කළ හැකි කොටසක් (උදා: `Poster`, `Modal`, `Dashboard`).
- **State (තත්ත්වය):** Component එකක් ඇතුළත කාලයත් සමඟ වෙනස් වන දත්ත (`useState`).
- **Props:** Parent component එකකින් child component එකකට යවන දත්ත හෝ functions.
- **DTO (Data Transfer Object):** API එක හරහා JSON ලෙස හුවමාරු වන ආරක්ෂිත Java data structure එක (`MovieResponse`, `ManagerReservationResponse`).
- **JWT (JSON Web Token):** Manager login වූ පසු server එක දෙන, අත්සන් කළ (signed) හැඳුනුම්පත.
- **Kafka Topic:** Services දෙකක් අතර asynchronous පණිවිඩ හුවමාරු කරන නාලිකාවක් (`cinema.catalog`, `reservation.requests`, `reservation.results`).
- **gRPC Stream:** Fan backend ආරම්භයේදී Cinema backend වෙතින් catalog එක එකවර stream කර ලබාගන්නා වේගවත් binary RPC ක්‍රමය (`ListShowtimes`).
