# `frontend/index.html` — Single Page Application (SPA) Entry HTML

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/index.html`
- **විසඳන ගැටලුව:** Browser එක මුලින්ම load කරන HTML shell එක වන අතර React mount වන `<div id="root"></div>` සපයයි.

## 2. Linked Files
- `<script type="module" src="/src/main.jsx"></script>` මඟින් React entry file එක load කරයි.

## 3. වැදගත් Tags
- `<meta name="viewport" content="width=device-width,initial-scale=1.0"/>`: Mobile responsive scaling (`320px–1440px`) සක්‍රිය කරයි.
- `<link rel="icon" type="image/svg+xml" href="/favicon.svg" />`: Cine Cinema violet clapperboard favicon එක සම්බන්ධ කරයි (Vite starter `icons.svg` ඉවත් කර ඇත).
- `<title>Cine Cinema — Manager Workspace</title>`: Browser tab title.

## 4. Flow
Browser loads `index.html` -> executes `/src/main.jsx` -> `createRoot(document.getElementById('root'))` renders React app.

## 5. Non-Obvious Decisions
- Viewport meta tag එක නොතිබුණහොත් mobile phones desktop width zoom out කර පෙන්වන අතර CSS `@media (max-width: 700px)` නිවැරදිව වැඩ නොකරයි.

## 6. Sample Render
`<div id="root"></div>` තුළ React `App` mount වේ.

## 7. Run & Debug
- Blank page ආවොත් DevTools Elements tab එකේ `<div id="root">` හිස්දැයි බලන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) Page title එක Inspect Element වලින් බලන්න. (2) `viewport` tag එකේ කාර්යය සටහන් කරන්න.
- **Q1:** SPA එකක HTML ගොනු කීයක් තිබේද? **A:** එක් `index.html` පමණි; routes වෙනස් වන්නේ React Router මඟිනි.
- **Q2:** `type="module"` ඇයි? **A:** Modern ES module imports browser එකේ ධාවනය කිරීමට.
- **Q3:** `theme-color` meta tag එකෙන් කුමක් වේද? **A:** Mobile browser address bar වර්ණය `#f8f9fd` ලෙස සකසයි.
