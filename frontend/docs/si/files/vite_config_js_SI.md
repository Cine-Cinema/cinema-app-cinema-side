# `frontend/vite.config.js` — Vite Dev Server සහ API Proxy

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/vite.config.js`
- **විසඳන ගැටලුව:** Development හිදී React (:5173) හා Spring Boot (:8082) අතර CORS ගැටලු නොමැතිව `/api/*` requests backend වෙත forward කරයි.

## 2. Linked Files
- `vite`, `@vitejs/plugin-react` import කරයි; `src/lib/api.js` හි relative `/api/...` paths මෙම proxy එක හරහා යයි.

## 3. ප්‍රධාන වින්‍යාසය
- `server.port: 5173`
- `server.proxy['/api'].target`: `env.VITE_BACKEND_TARGET || 'http://localhost:8082'`
- `changeOrigin: true`

## 4. Flow (Code Snippet)
```js
proxy: {
  '/api': {
    target: env.VITE_BACKEND_TARGET || 'http://localhost:8082',
    changeOrigin: true,
  }
}
```
Browser -> `http://localhost:5173/api/movies` -> Vite -> `http://localhost:8082/api/movies`.

## 5. Non-Obvious Decisions
- `loadEnv(mode, process.cwd(), '')` නිසා `.env.local` තුළ `VITE_BACKEND_TARGET` වෙනස් කර වෙන port එකකටද යොමු කළ හැක.
- Secret values Vite config තුළ hardcode නොකරයි.

## 6. Sample Request
- Browser `POST /api/auth/login` -> Proxy forwards to `http://localhost:8082/api/auth/login` -> `200 OK` JWT.

## 7. Run & Debug
- Run: `npm run dev`
- Debug: `ECONNREFUSED 127.0.0.1:8082` terminal log එක ආවොත් Spring Boot start වී නැත.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `vite.config.js` port `5173` සොයාගන්න. (2) `VITE_BACKEND_TARGET` භාවිතා වන තැන බලන්න.
- **Q1:** Vite proxy එක production build (`dist/`) තුළ වැඩ කරයිද? **A:** නැත, එය dev server සඳහා පමණි; production හි Nginx හෝ reverse proxy භාවිතා කරයි.
- **Q2:** `changeOrigin: true` ඇයි? **A:** Target server එකට ගැලපෙන `Host` header යැවීමට.
- **Q3:** `/api/movies/1/poster` proxy වන්නේ කෙසේද? **A:** `/api` prefix එක නිසා එයද `:8082` වෙත forward වේ.
