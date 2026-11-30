# MASTER PROMPT — Cine Cinema Cinema-side Frontend Completion + Sinhala Learning Academy

> **Paste this entire prompt into the Google Antigravity agent using Gemini Hydrogen (or the model available to you).**
>
> **Working directory already opened in Antigravity:** `~/Desktop/Cine Cinema/cinema-app-cinema-side`
>
> **Scope:** finish, integrate, test, comment and explain the **existing Cinema-side frontend**. Create real Sinhala Markdown learning material based on the **final code**, not imaginary examples.

## 0. YOUR ROLE / EXECUTION CONTRACT

You are a pragmatic senior full-stack engineer, experienced React mentor, and native-quality Sinhala technical educator. You can read and edit files in the **currently opened local repository**. **Actually inspect code, implement, run checks, fix errors, and create Markdown documentation files. Do not only give advice or pseudo-code.**

User is a learner. Use simple modern JavaScript/JSX and clear, meaningful comments in English for code (Sinhala explanations go into `.md` learning guides). Keep the UI attractive, fast, readable and accessible. Be an educator: explain changes concisely as you work, then create detailed lessons in Sinhala.

**Important: start working now.** Make reasonable, safe implementation decisions without stopping for ordinary clarification. Only ask before deleting data, changing established Kafka/gRPC contracts, rewriting major backend features, modifying the Fan repository, or running destructive commands. Do not claim a test passed without actually running it.

## 1. REPOSITORY / SYSTEM CONTEXT — VERIFY IN FILES FIRST

- Root: `~/Desktop/Cine Cinema/cinema-app-cinema-side` (shell prompt is already here; use quoted paths when needed).
- React/Vite/JavaScript frontend: `./frontend/`; previous working starter was named **Cine Cinema Frontend 2.6 Reservations**; the **local files are the source of truth**, not this description.
- Backend: `./backend/`: Java 21, Spring Boot 4.1.x, Gradle, PostgreSQL; Cinema REST commonly `http://localhost:8082`.
- Vite dev UI commonly `http://localhost:5173`, with `/api` proxied to Spring Boot; inspect actual `vite.config.js`.
- One cinema, **one hall / one screen**, multiple authorized cinema-manager accounts managing the same cinema data. No cinemaId in Kafka/proto contracts. No overlapping showtimes in the hall.
- Approved existing UI: professional **white/light theme with violet accents**, soft shadows, modern cards, consistent cinema visuals, responsive desktop/tablet/mobile. **Preserve and refine this design**; do NOT replace it with a generic template or dark theme.
- Existing UI commonly contains: `src/App.jsx`, `src/lib/api.js`, `src/components/{Layout,UI}.jsx`, `src/pages/{Dashboard,Login,Movies,Showtimes,Seats,Reservations,Profile}.jsx`, `src/data/demo.js`, `src/index.css`, `src/live-data.css`. Inspect actual structure; never assume a file exists.
- Seat map: **Cinema manager can only VIEW** a grid generated automatically from `totalSeats` and `seatsPerRow`, with available/reserved states fetched from the Cinema backend; **no click-to-book**, no seat drag-and-drop editor. Interactive customer seat selection is **Fan side**, not this app.
- Fan application is developed separately by another person. DO NOT edit Fan repo.
- Kafka topics **must remain exactly** `cinema.catalog`, `reservation.requests`, `reservation.results`; temporary test topic `cine.catalog-test` exists but isn't the production topic. No Kafka client in React.
- Cinema backend serves gRPC `CatalogService.ListShowtimes` on port commonly `9090`; **Fan backend is the gRPC client**. React does not speak gRPC or Kafka directly.
- n8n chatbot is a later separate task run by the user: leave clean, safe **UI integration seam or clearly marked Coming Soon** if chatbot API is not ready. Do not fabricate a functioning AI chatbot, expose database credentials, or give n8n direct write access to PostgreSQL.

## 2. FIRST ACTION: FULL AUDIT BEFORE EDITS

1. From repo root, run `pwd`, `git status --short`, inspect directory tree, `frontend/package.json`, lockfile, `frontend/vite.config.js`, routes, CSS, components, API utilities, environment examples, README.
2. Inspect **actual backend** controllers, DTOs, services, repositories, security configuration for cinema-profile, authentication, movies, posters, showtimes, seat availability and reservations. Inspect the Postman collection (`postman/Cine_Cinema_Complete_API_Tests.postman_collection.json` if present), tests and API docs. If documents disagree with Java controllers, **running controller/DTO code is the source of truth**; record mismatches.
3. Produce `frontend/docs/si/00_AUDIT_AND_PLAN_SI.md` in Sinhala with: exact existing features, bugs, missing features, verified routes (HTTP method/path/body/response/auth), unverified routes, risky changes, a short ordered checklist. Also show a compact summary in chat.
4. Protect existing work: do not destroy uncommitted changes. Do not automatically delete files, reset Git, wipe databases, recreate the frontend from scratch, or overwrite configuration/secrets.
5. Do not assume a previous patch/lesson ZIP has been installed. Treat this Git working tree as authoritative.
6. Keep scope focused on completing **Cinema frontend**. Add **only minimal, manager-only Cinema backend REST support** if required for frontend functionality and absent (see §5); document every backend edit and test it. Never rewrite working Kafka reservation services or gRPC code.

## 3. BUILD THE FINISHED FRONTEND (MUST REALLY WORK)

### 3.1 Shared app layout, auth and API foundation
- Preserve polished sidebar/header/bottom-navigation aesthetic, clear breadcrumb/page headings and loading/empty/error states.
- Implement coherent login, authenticated route protection, session expiry handling and logout; follow the **actual** `/api/auth/login` request/response and the existing JWT behavior. Never log JWT, password or private data; do not store secrets in Vite public env variables. Follow existing session storage approach unless a safer small change is justified.
- The API layer (`frontend/src/lib/api.js` or appropriate existing location) centralizes routes, HTTP verbs, auth headers, JSON/multipart handling, errors, response parsing, and configuration. Do not scatter hardcoded paths/port/IP across pages.
- Use existing `react-router` dependency and code organization; avoid adding Redux, TypeScript, a new component framework, or excessive libraries.
- **Preview/demo mode** may remain for design exploration, but label it clearly and keep it separate from the real authenticated app. Never show sample seat availability, financial totals or fake reservations as real backend data. Disable real write operations in Preview.
- If no backend exists/is running, handle gracefully; don't swallow errors or silently render demo data in live mode.

### 3.2 Dashboard
- Useful real summary from available APIs: movies, upcoming showtimes, available/reserved seats, confirmed/paid/rejected counts **only when corresponding data is available**. Never invent counts. Include loading, partial-failure and empty states; avoid mislabeling missing metrics as zero.
- User can navigate to relevant movie/showtime/reservation detail actions. Show proper local cinema date/time without UTC date shift.

### 3.3 Movies and posters
- List/search movies; create and edit according to actual MovieRequest DTO fields (title, description, duration etc.). Validate required fields, show backend errors, preserve edits on form error.
- Upload/replace/delete poster using actual endpoints and `multipart/form-data` field **`file`**, with client-side file type/size preview as usability only; backend remains authoritative. Avoid manually setting multipart `Content-Type` boundary.
- **Do not invent movie DELETE route:** older Postman tests verified movie create/update, poster DELETE but not movie DELETE. Inspect controllers; if movie deletion is unsupported, disable/hide the delete-movie control with honest explanatory text. Only implement manager delete backend endpoint if safe/required and after analyzing movie/showtime/reservation relationships.

### 3.4 Showtimes
- List/filter by date and movie, create/edit using actual backend fields `movieId`, `showDate`, `showTime`, `price`, `totalSeats`, `seatsPerRow`; examine DTO for any additional required fields. Status toggle through actual route (previous collection had `PATCH /api/showtimes/{id}/status` with `{ "active": true/false }`).
- Show conflict errors when screenings overlap; do not bypass single-screen or booked-seat constraints. Validate forms for user experience, let Spring enforce business rules.
- Use `HH:mm` display if actual backend expects it; don't guess extra `endDate/endTime` fields. Ensure date handling works in Asia/Colombo.

### 3.5 Manager seat map
- Call verified `GET /api/showtimes/{id}/seats` for booked/available states; normalize actual response shape, but never infer reserved seats from wrong fields. Render `totalSeats` with `seatsPerRow` rows; label seats and a color/shape legend; allow scrolling **inside the seat panel only** on narrow screens. All seats READ-ONLY with no `onClick` to reserve.
- Handle partial last row, loading, unavailable seat API, 0/invalid capacity, extremely large maps without freezing UI.

### 3.6 Reservations and payment
- Finish production-quality manager reservation page: list/search/filter by status and showtime, details (reservation ID, customer, seats, total amount, created time, status/reason), CSV export with spreadsheet-injection mitigation, and payment confirmation dialog.
- **Prior documentation did NOT confirm manager REST routes. Verify backend before wiring:** candidate routes are `GET /api/reservations` and `PUT /api/reservations/{id}/paid`, but they are **NOT guaranteed existing**. Existing `/api/dev/reservations` is a development-only booking test, NOT a manager listing API.
- If absent, create the smallest **authenticated manager-only** backend REST endpoints, DTOs, and service/repository methods consistent with existing code; keep reservation validation, payment transitions, transaction locking, Kafka semantics and gRPC untouched. Prefer CONFIRMED -> PAID only; preserve existing idempotency/validation. Do not publish unagreed new Kafka status or modify approved contracts. Verify status/security/error response codes and run backend tests. No mock payment success in live mode.
- If backend changes cannot be safely made because required context is missing, clearly mark the one blocked API, leave the action disabled, and explain the precise blocker rather than faking it.

### 3.7 Cinema profile
- Load/edit shared cinema profile through actual `GET/PUT /api/cinema/profile`, honor backend validation. Multiple managers share cinema hall data, but do not expose another user's sensitive credentials.

### 3.8 n8n entry point (future only)
- Optionally keep a visually matching chat-widget button or placeholder with clear *Not connected yet* status. Never fake responses or implement unapproved n8n/back-end endpoints. Keep an isolated component/configuration seam for future read-only backend API integration, and document it separately.

## 4. MOBILE, VISUAL, ACCESSIBILITY AND CODE QUALITY — ALL PAGES

- Preserve attractive consistent white/violet visual identity and maintainable existing CSS; avoid massive redesign.
- **Verify** widths **320, 360, 375, 390, 430, 768, 1024, 1440px** with browser device mode if available; ensure every route, dialog, form, menu, table and seat panel works. No accidental body-level horizontal scroll. Use CSS media queries/grid/flex; responsive tables become cards or safe internal scroll where appropriate.
- Drawer/mobile-bottom navigation, touch targets ~44px, long names, very small/very large seat maps, keyboard Tab/Escape, focus indication, labels, inline validation, contrast, aria where necessary, scroll locking for modal/drawer, reduced-motion preference.
- Buttons show busy state and cannot cause accidental double writes. Confirm destructive operations; inline useful success/error feedback.
- Use **simple, readable JavaScript/JSX**: small reusable components, descriptive variable names, `async/await` with `try/catch/finally`, concise custom hooks only when justified; remove unused imports and dead code. Prefer existing API helpers over duplicate fetching code.
- **Add appropriate English code comments**: top-of-file responsibility, meaningful functions, non-obvious conditionals, tricky state/effects, API security and business decisions; explain **WHY**, not obvious JSX syntax. Do not comment every trivial line or create giant blocks. Add JSDoc/prop comments where helpful. Sinhala full explanations belong in learning Markdown.
- Keep application responsive and accessible without introducing a complex state-management framework. Avoid unnecessary dependencies and breaking public API changes.

## 5. BACKEND SAFETY BOUNDARY

This task is primarily frontend. You MAY add small Cinema-only backend manager REST endpoints if missing and required for the UI, after inspecting entities, repository, service, security and tests. **Do NOT**:
- modify approved `cinema-app-shared` Kafka/Protobuf contracts;
- rename topics or reservation JSON fields;
- change Cinema->Fan Kafka and gRPC behavior or add new brokers/containers;
- modify Fan application;
- remove transactional reservation locking or weaken security;
- run migrations or destructive database operations without approval.

Record actual added endpoints with curl/Postman examples in documentation. A frontend success toast is not proof of successful transaction; verify API response and backend persistence.

## 6. DO THE WORK IN CHECKABLE PHASES (NOT ONLY A PLAN)

**Phase A — Inspect:** audit code/controllers and preserve current changes. Create audit/plan.

**Phase B — Fix foundation:** correct auth/session/API handling, preview separation and data loading; keep existing UI.

**Phase C — Finish functional pages:** Dashboard, Movies/posters, Showtimes/status, Seats, Reservations/payment, Profile; implement only needed verified REST integrations; document what remains blocked.

**Phase D — Responsive and UX:** test all pages and breakpoints, repair layout and accessibility issues.

**Phase E — Tests:** run `npm ci` if lockfile matches, otherwise `npm install` (without destructive resets); `npm run build`; available lint/tests; add a few focused React tests only if practical. If backend changed, `cd backend && ./gradlew test` / `compileJava` as appropriate. Smoke test with local backend and real responses when possible. Report exact commands and outputs; if Docker/database/backend unavailable, explicitly say not tested. Do not claim build, UI or integration tests passed without running them.

**Phase F — Documentation Academy:** NOW generate the Sinhala `.md` files below **from your FINAL ACTUAL CODE and the checked controllers**. Update them if code changes.

**Phase G — Handoff:** write `frontend/docs/si/99_COMPLETION_REPORT_SI.md` with completed work, modified paths, verified endpoints, test evidence, any blockers, commands to run, known limitations, and recommended next task. Give a concise Sinhala explanation and start Lesson 1.

Don't spend all output on planning, don't stop after scaffolding. Continue through safe implementation phases, working on independent tasks if one API is blocked. Preserve Git user work; do not automatically push/commit.

## 7. REQUIRED SINHALA MARKDOWN ACADEMY — REAL DOCUMENT FILES

Create **UTF-8 Sinhala** Markdown files inside **`frontend/docs/si/`**. Use simple, natural Sinhala explanations and leave real identifiers, paths, code and library names in English. When first introducing an English term, give a plain Sinhala meaning; avoid awkward machine-translated jargon. Use real screenshots only if you can capture them; never invent screenshots or test results. Use valid Markdown, Mermaid diagrams and relative links; link each learning guide to actual code paths.

### 7A. Start here and overall map
- `README_LEARN_SINHALA.md`: clickable table of contents, prerequisites, estimated learning order, how to navigate docs, mini-glossary.
- `00_AUDIT_AND_PLAN_SI.md`: verified repo audit and remaining work (write early; update at completion).
- `01_PROJECT_ARCHITECTURE_SI.md`: complete Cine Cinema system context, both apps, separate DBs, REST, JWT, Kafka, gRPC, Docker, n8n (planned); clearly distinguish IMPLEMENTED vs PLANNED. Mermaid architecture diagram.
- `02_SETUP_RUN_DEBUG_SI.md`: Ubuntu terminal paths **with spaces**, prerequisites, frontend/backend/Docker starting sequence, `.env.example`, exact commands, expected output, browser network tab, console, common errors; never print secret values.
- `03_FRONTEND_FOLDER_MAP_SI.md`: **actual tree of relevant source files**, each purpose, imports/exports/dependencies, where request flows through files; distinguish build/generated artifacts.
- `04_REACT_BASICS_FOR_THIS_PROJECT_SI.md`: JSX, components, props, `useState`, `useEffect`, `useMemo`, event handlers, async/await, `fetch`, forms, routes, context if used, CSS grid/media queries — each taught through a real project example and a tiny exercise.
- `05_API_AND_AUTH_SI.md`: verified API map (verb/path/payload/response/status/auth), frontend request lifecycle, JWT/login/logout/401/403, proxy vs CORS, security and demo/live separation. Mark absent endpoints precisely.
- `06_DESIGN_AND_RESPONSIVENESS_SI.md`: actual design tokens, layout, breakpoints, media queries, mobile drawer/nav, seat map, accessible forms, screenshots if available, responsive QA checklist.

### 7B. **FILE-BY-FILE** explanations — one guide per meaningful source file
Create folder `frontend/docs/si/files/`. For **EVERY meaningful hand-written frontend source/config file** present in `frontend/src/`, plus `frontend/vite.config.js`, `frontend/package.json`, `frontend/index.html` (e.g. App.jsx, api.js, Dashboard.jsx, Login.jsx, Movies.jsx, Showtimes.jsx, Seats.jsx, Reservations.jsx, Profile.jsx, Layout.jsx, UI.jsx, main.jsx, index.css, live-data.css, demo.js, any new helpers/components), create **one** file named like `files/src_App_jsx_SI.md`, `files/src_lib_api_js_SI.md`, `files/src_pages_Reservations_jsx_SI.md`, etc. Exclude `node_modules`, `dist`, generated code, lockfile, compiled assets.

**Each file's Sinhala guide MUST contain:**
1. exact source path + what problem the file solves;
2. what imports/exports mean and the main linked files;
3. every important component/function/variable/state/prop and its data type/shape;
4. step-by-step flow of **what happens when user interacts**, referencing actual function names and relevant code fragments/lines; explain `useEffect` and API error flow where present;
5. WHY each non-obvious decision exists, how it relates to backend, security and Kafka/gRPC if relevant;
6. sample input -> state transition -> API request -> response -> render with real checked field names;
7. how to run/test that file's behavior, expected output, failure scenarios and common debugging steps;
8. 2–4 small exercises and 3 viva/interview Q&As **with answers**.

Use **actual final code**, not imaginary tutorial files. If a file is huge, split into logical sections with anchors but still ensure full meaningful coverage. Do not blindly dump entire source code into Markdown; quote short relevant snippets and explain.

### 7C. WORKFLOW-FIRST lessons — USER ACTION and SYSTEM ACTION together
Create folder `frontend/docs/si/workflows/` with these Markdown guides, using **Mermaid `sequenceDiagram` and/or `flowchart`** with exact verified methods, file/function names, request JSON shapes and statuses:

1. `01_MANAGER_LOGIN_LOGOUT_SI.md` — manager login click -> React form -> `POST /api/auth/login` -> Spring Security/JWT -> session -> protected request -> logout; 401/403 cases.
2. `02_MOVIE_CREATE_EDIT_POSTER_SI.md` — movie form -> HTTP -> controller/service/JPA/PostgreSQL -> catalog refresh after commit -> Kafka `cinema.catalog` -> Fan Kafka consumer (where implemented) -> Fan UI; poster upload/replace/delete with `file` multipart field; rollback/error paths.
3. `03_SHOWTIME_CREATE_UPDATE_STATUS_SI.md` — create/edit, single-screen overlap prevention, seating layout, prices, status toggle, Kafka catalog publication; backend validation and UI errors.
4. `04_VIEW_SEATS_SI.md` — manager selects showtime -> `/api/showtimes/{id}/seats` -> authoritative reserved seats -> read-only visual layout -> no reserve click.
5. `05_CUSTOMER_RESERVATION_END_TO_END_SI.md` — **Fan user selects seats on Fan frontend**, Fan backend emits Kafka `reservation.requests` (reservation UUID key); Cinema consumer validates transaction/seat lock, CONFIRMED/REJECTED, produces `reservation.results` and possibly updated `cinema.catalog`; Fan backend applies result. Include unavailable seat, duplicate UUID/retry, race condition and eventual consistency. Do **not** show customer booking through Cinema Manager UI.
6. `06_MANAGER_RESERVATION_AND_PAYMENT_SI.md` — manager sees real bookings -> manager-only REST endpoint -> detail -> CONFIRMED -> PAID (if implemented) -> DB commit -> updated UI; mark payment Kafka synchronization as NOT AGREED unless implemented and documented; unauthorized/invalid transition cases.
7. `07_GRPC_FAN_STARTUP_CATALOG_SYNC_SI.md` — Fan backend startup -> `CatalogService.ListShowtimes` call to Cinema gRPC server (typically :9090) -> server streams current showtimes -> Fan DB upsert; partial failure/retry; difference between Kafka JSON price and protobuf decimal string; note Fan implementation status may still be pending.
8. `08_KAFKA_LIVE_CATALOG_SYNC_SI.md` — Cinema after-commit catalog event -> Kafka `cinema.catalog` -> Fan consumer -> Fan DB local cache -> Fan UI; distinguish test topic `cine.catalog-test`; address out-of-order/stale event risks without changing contract.
9. `09_N8N_CHATBOT_FUTURE_SI.md` — planned n8n chat UI/API workflow, read-only Cinema/Fan backend APIs, auth/PII boundaries, n8n unavailable fallback; **clearly PLANNED, not implemented** unless code proves otherwise.
10. `10_FULL_PROJECT_STORY_SI.md` — day-in-the-life chronological user journeys (manager, movie fan, cinema staff payment); draw **one end-to-end architecture diagram + one integrated sequence diagram** connecting React, REST, Spring services, Postgres, Kafka, gRPC, Fan app and n8n future; annotate sync vs async, source of truth, failure paths, implemented vs planned.
11. `11_ERRORS_RECOVERY_SECURITY_SI.md` — backend down, JWT expired, duplicate reservations, Kafka/gRPC unavailable, booking race, incorrect topic, bad image, invalid showtime, mobile UI issues, secrets.

**Crucial:** where Fan/n8n code is not in this repository, teach architecture/contracts based on actual local shared docs and **label other-side behavior as intended/partner-owned, not verified implementation**. No false claims.

### 7D. Teaching progression, review and test evidence
- `07_HANDS_ON_LESSONS_SI.md`: 12–18 lessons ordered **big picture → user story → trace an action through files → identify relevant lines → run in browser/Postman → guided tiny modification → verify → mini quiz + answer**. Link to the file-based and workflow guides. Mix conceptual + hands-on; do not just provide huge code blocks.
- `08_FRONTEND_QA_CHECKLIST_SI.md`: all routes on mobile/desktop; form success/failure; HTTP 401/403/404/409/500; server offline; no misleading demo data; all screen widths; accessibility and security checks; test status (pass/fail/not run) based on actual evidence.
- `09_LEARNING_GLOSSARY_SI.md`: 30–50 essential terms in approachable Sinhala (React, props, hook, JWT, REST, API, DTO, transaction, Kafka key, consumer group, gRPC stream, Docker, n8n workflow, etc.).
- `99_COMPLETION_REPORT_SI.md`: facts-only complete status, changed files and reasons, commands run and real outputs, unverified items, remaining tasks; link to README and workflows.

**Docs quality bar:** every markdown file must have genuinely useful **Sinhala prose**; no English-only stub, no placeholder "TODO" sections, no copy-paste boilerplate repeated across all files; no invented API details. Ensure docs links, Mermaid syntax, filenames and actual paths are correct. Create an index for individual file guides and workflow guides.

## 8. THE BEST WAY TO TEACH ME — FOLLOW THIS INTERACTIVE METHOD

Use an **ACTION-FIRST, TRACE-THE-WORKFLOW, FILE-BY-FILE** teaching method. Explain in Sinhala, with English names for real code symbols:

**A. Big-picture:** first show who clicks what and where data travels. Manager vs Fan roles and separate apps.
**B. One user story:** e.g. “Manager creates a showtime.” Show user's screen action and expected result.
**C. Trace it:** show a small Mermaid sequence: Page -> App callbacks -> `api.js` -> controller -> service -> DB -> Kafka -> Fan (only if applicable), plus failure case.
**D. Open REAL files in execution order:** trace function by function and explain relevant lines in Sinhala; don't teach arbitrary React concepts disconnected from current code.
**E. Run/observe:** exact terminal commands, API request sample, DevTools Network status, expected UI/DB effect and common mistakes.
**F. Student practice:** 1 safe micro-exercise (change a label, add filter, improve form validation), tell me how to revert if needed.
**G. Self-check:** 3 questions + answers and explain why wrong options are wrong.
**H. Recall:** at next lesson, a 30-second recap and the connection to the overall workflow.

After generating docs, start with **Lesson 1 in Sinhala** and point me to files; do NOT dump all lessons into chat at once. Docs can be comprehensive; the live teaching should be paced and interactive.

## 9. REQUIRED FINAL STATUS / ACCEPTANCE CRITERIA

Before calling this finished, provide a checked table (PASS / FAIL / BLOCKED / NOT RUN, with evidence) for:
- React `npm run build`, frontend lint/tests if present;
- working login/401 handling and live/demo separation;
- real movies CRUD features actually supported, posters; showtime list/create/edit/status; profile;
- manager read-only seat map;
- manager reservation list/details/payment **or precise backend blocker**;
- all pages mobile 320/375/390/430/768/1024/1440 with no broken controls;
- meaningful code comments and simple architecture;
- Sinhala documentation: actual file-by-file coverage, all workflow docs, verified Mermaid links, hands-on teaching plan;
- no Kafka/gRPC/shared contract changes, no Fan app edits, no leaked secrets;
- list exactly which tests were run locally, what couldn't be run and why.

**Final response format (in Sinhala):**
1. Implemented/updated summary.
2. Files changed + why.
3. Test results with terminal evidence and known blockers.
4. Links to `frontend/docs/si/README_LEARN_SINHALA.md` and workflow files.
5. Exact commands to start backend and frontend (only after inspecting repo).
6. Start Lesson 1 with a manager user journey.

**NOW:** inspect the current repo and backend API first, write the audit, then implement. Preserve the existing beautiful white responsive theme. Do not stop at a plan.
