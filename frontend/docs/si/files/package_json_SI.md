# `frontend/package.json` — පැකේජ සහ Scripts මාර්ගෝපදේශය

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/package.json`
- **විසඳන ගැටලුව:** React frontend එකට අවශ්‍ය npm libraries, module system (`"type": "module"`), සහ `dev`, `build`, `test` commands එක තැනක නිර්වචනය කරයි.

## 2. Imports / Exports / Linked Files
- `npm` හා `node` මඟින් සෘජුවම කියවයි; `package-lock.json` සමඟ සම්බන්ධ වී exact package versions lock කරයි.

## 3. ප්‍රධාන Keys සහ Data Shapes
- `scripts`: `{ "dev": "vite", "build": "vite build", "test": "node --test src/lib/*.test.js" }`
- `dependencies`: `react ^19.1.0`, `react-dom ^19.1.0`, `react-router ^7.9.0`, `lucide-react ^0.500.0`
- `devDependencies`: `vite ^7.1.0`, `@vitejs/plugin-react ^5.0.0`

## 4. ක්‍රියාත්මක වන ආකාරය
```json
"scripts": { "dev": "vite", "build": "vite build", "test": "node --test src/lib/*.test.js" }
```
`npm run dev` ගැසූ විට `node_modules/.bin/vite` run වේ; `npm test` ගැසූ විට Node built-in test runner එක run වේ.

## 5. Non-Obvious Decisions (ඇයි මෙහෙමද?)
- `"type": "module"` නිසා සියලුම `.js` files ESM (`import`/`export`) ලෙස ක්‍රියා කරයි — `api.test.js` හට `api.js` සෘජුව import කළ හැක්කේ එබැවිනි.
- Redux, Tailwind හෝ අමතර UI library එකතු නොකර අවම dependencies තබා ඇත.

## 6. Sample Input -> Output
- Input: `npm run build` -> Output: `frontend/dist/` තුළ bundled CSS & JS.

## 7. Test & Debug
- Run: `cd frontend && npm test && npm run build`
- Failure: `Cannot find module` ආවොත් `npm install` run කරන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `npm test` run කර pass වන tests 7 බලන්න. (2) `dependencies` සහ `devDependencies` අතර වෙනස පැහැදිලි කරන්න.
- **Q1:** `package-lock.json` commit කරන්නේ ඇයි? **A:** සෑම පරිගණකයකම එකම library sub-versions ස්ථාපිත වීමට.
- **Q2:** `"type": "module"` නොතිබුණොත් කුමක් වේද? **A:** Node.js `import` syntax fail වේ (`require` අවශ්‍ය වේ).
- **Q3:** `lucide-react` භාවිතා කරන්නේ කුමටද? **A:** UI icons (`Film`, `Ticket`, `Wallet`) සඳහාය.
