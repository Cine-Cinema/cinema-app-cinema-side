# Workflow 02 — Movie Create / Edit / Delete & Poster Management + Kafka Catalog

## 1. User Action (පරිශීලක ක්‍රියාව)
1. Manager `/movies` පිටුවේ **"Add movie"** click කර Title, Description (<=500), Duration (minutes) පුරවා Save කරයි.
2. අලුත් movie card එකේ **"Poster"** click කර JPEG/PNG/WebP image (`<= 2MB`) තෝරා preview බලා **"Upload poster"** ඔබයි (හෝ පසුව Replace / Remove කරයි).
3. Movie metadata Edit කළහොත් ඊට අදාළ සියලුම showtimes සඳහා Kafka catalog refresh වේ.

---

## 2. System Sequence Diagram

```mermaid
sequenceDiagram
    actor Manager
    participant Movies as Movies.jsx
    participant App as App.jsx
    participant API as api.js
    participant MC as MovieController / MovieService
    participant MPC as MoviePosterController / Service
    participant DB as PostgreSQL (movie, movie_image)
    participant After as CatalogAfterCommitListener
    participant Kafka as Kafka (cinema.catalog)

    Manager->>Movies: Submit movie form
    Movies->>App: onSave(form, existing)
    App->>API: moviePayload(form) -> POST/PUT /api/movies
    API->>MC: JSON {title, description, durationMinutes}
    MC->>DB: INSERT or UPDATE movie
    alt Movie Update (PUT) & has showtimes
        MC->>After: publishEvent(CatalogRefreshRequestedEvent)
        DB-->>MC: Transaction COMMIT
        After->>Kafka: Publish 14-field snapshot per showtime
    end
    MC-->>App: 201/200 MovieResponse
    App->>App: reload()

    Note over Manager,Kafka: Poster Upload / Replace (Multipart field: "file")
    Manager->>Movies: Select image -> validatePosterFile(file)
    Movies->>App: onPoster(movie, 'upload' | 'replace', file)
    App->>API: FormData.append('file', file) -> POST/PUT /api/movies/{id}/poster
    API->>MPC: multipart/form-data (browser sets boundary)
    MPC->>MPC: ImageIO byte check (JPEG/PNG/WebP, <=2MB, dimensions)
    MPC->>DB: Save/Update movie_image BYTEA
    MPC->>After: requestRefreshForMovie(movieId)
    DB-->>MPC: Transaction COMMIT
    After->>Kafka: Publish updated posterUrl snapshot to cinema.catalog
    MPC-->>App: 201/200 MoviePosterResponse
    App->>App: setPosterVersion(v+1) + reload()
```

---

## 3. සැබෑ කේත විස්තර සහ අසාර්ථක අවස්ථා (Failure / Rollback Paths)

1. **Client Validation (`api.js` -> `moviePayload`, `validatePosterFile`):**
   - `title`: `1..150` chars, `description`: `<= 500` chars, `durationMinutes`: positive integer.
   - Poster: `image/jpeg`, `image/png`, `image/webp` සහ `<= 2MB`.
   - `FormData` යවන විට `Content-Type` header අතින් නොදමයි (`api.js` line 125) — browser එක ස්වයංක්‍රීයව multipart boundary සාදයි.
2. **Backend Validation & Rollback:**
   - `@Valid MovieRequest` fail වුවහොත් `GlobalExceptionHandler` `400` map එකක් එවයි -> `api.js` එය field errors ලෙස පෙන්වයි.
   - `MoviePosterService.validateAndDetectImage()` file extension නොව **සැබෑ image bytes** ImageIO මඟින් පරීක්ෂා කරයි. Corrupt file නම් `400` සහ DB write rollback වේ.
   - Movie එකට දැනටමත් poster ඇත්නම් `POST` මඟින් `409 Conflict` දෙයි (UI එක ස්වයංක්‍රීයව `posterUrl` ඇත්නම් `PUT` replace භාවිතා කරයි).
3. **Poster Cache Busting (`App.jsx` & `UI.jsx`):**
   - Backend `posterUrl` සැමවිටම `/api/movies/{id}/poster` බැවින් `posterVersion` වැඩි කර `<img src="...?v=1">` ලෙස browser cache refresh කරයි.
4. **Delete Movie (`DELETE /api/movies/{id}`):**
   - Movie එකට poster (`movie_image`) හෝ showtimes (`showtime`) ඇත්නම් PostgreSQL foreign-key නිසා `409 Conflict` එයි; `Movies.jsx` `ConfirmModal` හි පැහැදිලි පණිවිඩය පෙන්වයි.
5. **Fan Side (Intended / Partner-Owned):**
   - `cinema.catalog` හි `posterUrl` (`/api/movies/{id}/poster`) වෙනස් වූ විට Fan backend consumer එක එය local Fan DB හි update කිරීමට නියමිතය (`GET /api/movies/*/poster` public endpoint නිසා Fan UI එකට JWT නොමැතිව image load කළ හැක).
