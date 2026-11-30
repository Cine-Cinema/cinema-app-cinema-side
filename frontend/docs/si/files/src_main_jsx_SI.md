# `frontend/src/main.jsx` — React Application Bootstrap

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/main.jsx`
- **විසඳන ගැටලුව:** HTML `#root` element එක සොයාගෙන, global CSS stylesheets import කර, `<App />` render කරයි.

## 2. Imports & Linked Files
- `react`, `react-dom/client` (`createRoot`)
- `./App.jsx`, `./index.css`, `./live-data.css`

## 3. Code Structure
```jsx
createRoot(document.getElementById('root')).render(
  <React.StrictMode><App /></React.StrictMode>
);
```

## 4. Flow
`index.html` load -> `main.jsx` imports `index.css` then `live-data.css` -> mounts `<App />` inside `StrictMode`.

## 5. Non-Obvious Decisions
- `live-data.css` පසුව import කිරීමෙන් එහි responsive/polish overrides `index.css` මත cascade වේ.
- `<React.StrictMode>` dev mode හි side-effect bugs (cleanup නොකළ `useEffect`) හඳුනාගැනීමට උපකාරී වේ.

## 6. Sample Effect
Browser render tree එක `div#root` ඇතුළත ආරම්භ වේ.

## 7. Run & Debug
- `vite build` හි entry point මෙයයි (`index.html` මඟින් refer වේ).

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `index.css` හා `live-data.css` import order බලන්න. (2) Unused Vite template `App.css` ඉවත් කර ඇති බව තහවුරු කරන්න.
- **Q1:** `StrictMode` dev mode හි effects දෙවරක් run කරන්නේ ඇයි? **A:** Cleanup functions නිවැරදිව ලියා ඇත්දැයි පරීක්ෂා කිරීමට.
- **Q2:** `createRoot` යනු කුමක්ද? **A:** React 18/19 concurrent rendering root API එකයි.
- **Q3:** `live-data.css` මුලින් දැමුවහොත් කුමක් වේද? **A:** `index.css` හි පැරණි rules එය override කළ හැක.
