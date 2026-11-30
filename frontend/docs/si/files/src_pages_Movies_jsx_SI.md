# `frontend/src/pages/Movies.jsx` — Movie Catalog & Poster Management

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/pages/Movies.jsx`
- **විසඳන ගැටලුව:** Movie catalog list/search, Create/Edit (`POST`/`PUT /api/movies`), Delete (`DELETE /api/movies/{id}`), සහ Poster upload/replace/delete (`POST`/`PUT`/`DELETE /api/movies/{movieId}/poster`) කළමනාකරණය කරයි.

## 2. Imports / Exports & Linked Files
- Imports: `useSearchParams` (`react-router`), `ConfirmModal`, `EmptyState`, `Modal`, `Poster` (`../components/UI`), `validatePosterFile` (`../lib/api`).
- Linked: `App.jsx` callbacks (`onSave`, `onDelete`, `onPoster`).

## 3. Props & Local State
- **Props:** `{ movies, query, posterVersion, onSave, onDelete, onPoster, notice }`
- **State:** `modal`, `editing`, `form`, `formError`, `busy`, `posterMovie`, `posterFile`, `posterPreviewUrl`, `posterError`, `fileInputKey`, `deleteTarget`, `deleteError`, `confirmRemovePoster`.

## 4. User Interaction Flow
1. **Add/Edit Movie:** `?new=1` URL param තිබේ නම් `useSearchParams` මඟින් modal open කර param එක ඉවත් කරයි. `save()` submit කළ විට error ආවොත් modal වසන්නේ නැතිව `formError` පෙන්වයි.
2. **Poster Upload/Replace:** `handlePosterFileSelect()` වහාම `validatePosterFile(file)` check කර `URL.createObjectURL(posterFile)` මඟින් local preview පෙන්වයි. `posterMovie.posterUrl` ඇත්නම් `'replace'` (`PUT`), නැත්නම් `'upload'` (`POST`) යවයි.
3. **Delete Movie / Remove Poster:** Native `window.confirm` වෙනුවට `<ConfirmModal>` භාවිතා කරයි; PostgreSQL FK `409` ආවොත් poster/showtimes ඉවත් කළ යුතු බව පැහැදිලිව පෙන්වයි.

## 5. Non-Obvious Decisions
- **Object URL Cleanup:** `useEffect` return function එකේ `URL.revokeObjectURL(url)` මඟින් memory leak වළක්වයි.
- **500-char limit:** Backend `MovieRequest` `@Size(max = 500)` වලට ගැලපෙන ලෙස `maxLength={500}` සහ live character count පෙන්වයි.
- **Real Backend Posters:** සෑම movie එකකටම Poster upload/replace/delete බොත්තම් සෘජුවම `POST`/`PUT`/`DELETE /api/movies/{id}/poster` අමතයි.

## 6. Sample Input -> Request -> Response -> Render
`{ title: "Interstellar", description: "Space", durationMinutes: 169 }` -> `POST /api/movies` -> `201` -> `reload()` -> new card appears; then `POST /api/movies/1/poster` (`FormData` part `file`) -> `201` -> `posterVersion++` -> `Poster` displays uploaded image.

## 7. Run & Debug
- `/movies` හි PDF file එකක් poster ලෙස select කර client-side validation error (`Only JPEG, PNG, or WebP...`) බලන්න. Showtime ඇති movie එකක් delete කර `409` message බලන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `fileInputKey` state increment කරන්නේ ඇයි? (2) Description length counter JSX line එක සොයන්න.
- **Q1:** `fileInputKey` නොතිබුණහොත් කුමක් වේද? **A:** පළමු modal open එකේ select කළ file path එක HTML `<input type="file">` තුළ රැඳී තිබිය හැක.
- **Q2:** `PUT /api/movies/{id}` කළ විට Kafka වෙත message යනවාද? **A:** ඔව්, `MovieService.updateMovie` `MovieCatalogRefreshService` හරහා `cinema.catalog` refresh කරයි.
- **Q3:** `DELETE /api/movies/{id}` `409 Conflict` දෙන්නේ කවදාද? **A:** `movie_image` හෝ `showtime` table එකක එම movie ID reference වී ඇති විටය.
