# `frontend/src/lib/assistant.js` — Planned n8n AI Seam Configuration

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/lib/assistant.js`
- **විසඳන ගැටලුව:** අනාගත n8n chatbot feature එක සඳහා configuration එක සම්පූර්ණ React app එකෙන් වෙන් කර (`isolated seam`) තබයි.

## 2. Exports & Linked Files
- Exports: `N8N_ASSISTANT_CONFIG`
- Imported by: `src/components/N8nAssistantSeam.jsx`

## 3. Data Shape
```js
export const N8N_ASSISTANT_CONFIG = Object.freeze({
  connected: false,
  statusLabel: 'Not connected yet',
  plannedEndpoint: '/api/assistant/query (planned, read-only)',
  examplePrompts: [ ... ],
});
```

## 4. Flow
`Layout.jsx` හි sidebar card click කළ විට `N8nAssistantSeam.jsx` මෙම config කියවා status badge හා example prompts පෙන්වයි.

## 5. Non-Obvious Decisions
- `Object.freeze()` මඟින් runtime හිදී වැරදීමකින් config වෙනස් වීම වළක්වයි.
- Backend n8n API endpoint එකක් සැබැවින්ම නොමැති නිසා `connected: false` තබා ඇත; DB credentials හෝ fake webhook URLs කිසිවක් නැත.

## 6. Sample State
`connected === false` -> UI input disabled, button disabled, label `"Not connected yet"`.

## 7. Run & Debug
- Sidebar හි `"Meet your AI assistant"` click කර modal status පරීක්ෂා කරන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `examplePrompts` array එක කියවන්න. (2) අනාගතයේ endpoint එක සූදානම් වූ විට මෙහි වෙනස් කළ යුතු fields මොනවාද?
- **Q1:** `N8N_ASSISTANT_CONFIG` වෙනම file එකක තැබුවේ ඇයි? **A:** n8n integration seam එක අනෙක් verified REST code වලින් isolate කර තැබීමට.
- **Q2:** n8n වෙත direct DB access නොදෙන්නේ ඇයි? **A:** Security boundary රැකීමට සහ SQL injection/accidental writes වැළැක්වීමට.
- **Q3:** දැනට chatbot reply එකක් fake නොකරන්නේ ඇයි? **A:** සත්‍ය API නැති විට ව්‍යාජ AI පිළිතුරු පෙන්වීම අවදානම් නිසාය.
