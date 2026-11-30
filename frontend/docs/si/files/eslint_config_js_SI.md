# `frontend/eslint.config.js` — JavaScript/JSX Code Quality Config

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/eslint.config.js`
- **විසඳන ගැටලුව:** `src/` තුළ JS/JSX code quality, React Hooks නීති, සහ unused variables පරීක්ෂා කිරීම සඳහා ESLint flat configuration සපයයි.

## 2. Imports / Linked Files
- `@eslint/js`, `globals`, `eslint-plugin-react-hooks`, `eslint-plugin-react-refresh`, `eslint/config`.
- *(සටහන: මෙම project `package.json` හි `eslint` package තවම install කර නැත; අවශ්‍ය නම් developer විසින් install කර භාවිතා කළ හැක.)*

## 3. Configuration Structure
- `globalIgnores(['dist'])`: Build output ignore කරයි.
- `files: ['**/*.{js,jsx}']`: සියලු JS/JSX files සඳහා browser globals සහ JSX parser සකසයි.

## 4. Flow
ESLint run කළහොත් `dist/` හැර සියලු `.js`/`.jsx` files parse කර React Hooks rules check කරයි.

## 5. Non-Obvious Decisions
- `reactHooks.configs.flat.recommended` නිසා `useEffect` dependency bugs හා conditional hook errors කලින් අල්ලාගත හැක.

## 6. Sample Rule Effect
Unused import හෝ missing `useEffect` dependency තිබේ නම් warning/error පෙන්වයි.

## 7. Run & Debug
- ESLint package එක project එකේ නොමැති නිසා syntax/render check සඳහා දැනට `npm test` සහ `npm run build` භාවිතා වේ.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `globalIgnores` හි `dist` ඇත්තේ ඇයි? (2) `ecmaFeatures: { jsx: true }` හි අර්ථය බලන්න.
- **Q1:** `dist/` ignore නොකළොත් කුමක් වේද? **A:** Minified Vite build files lint වී දෝෂ දහස් ගණනක් පෙන්වයි.
- **Q2:** `globals.browser` ඇයි? **A:** `window`, `document`, `sessionStorage`, `fetch` valid globals ලෙස හඳුනාගැනීමට.
- **Q3:** Hooks නීතියක් කියන්න. **A:** `useState`/`useEffect` top-level හි පමණක් call කළ යුතුය (`if` ඇතුළත නොවේ).
