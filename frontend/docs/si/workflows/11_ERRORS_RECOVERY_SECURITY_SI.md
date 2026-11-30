# Workflow 11 — දෝෂ හැසිරවීම, Recovery සහ ආරක්ෂක නීති (Errors, Recovery & Security)

මෙම ලේඛනයේ පද්ධතියේ සිදුවිය හැකි ප්‍රධාන දෝෂ 11ක් සහ ඒවා නිවැරදිව handle කරන ආකාරය දැක්වේ.

| # | ගැටලුව / Error Scenario | සැබෑ කේතයේ ප්‍රතිචාරය (Actual Behavior) | Recovery / විසඳුම |
|---|---|---|---|
| 1 | **Backend Offline (`:8082` down)** | `api.js` `fetch` catch කර `"Cannot reach Spring Boot..."` error දෙයි; `App.jsx` live mode හි `api-error-panel` + **Retry** පෙන්වයි (sample data නොපෙන්වයි). | `./gradlew bootRun` start කර **Retry** හෝ **Refresh** click කරන්න. |
| 2 | **JWT Expired (`401 Unauthorized`)** | `JwtAuthenticationFilter` `401` JSON return කරයි; `App.jsx` `guard()`/`reload()` `cine_token` මකා `/login` වෙත යවයි. | නැවත manager credentials වලින් Sign in වන්න. |
| 3 | **Duplicate Reservation Request (Kafka Retry)** | `ReservationService.resultFromExisting()` UUID පරීක්ෂා කර අමතර seats allocate නොකර පෙර තීරණයම (`PAID` නම් `CONFIRMED` ලෙස) ආපසු යවයි. | පද්ධතිය ස්වයංක්‍රීයව idempotent ලෙස handle කරයි. |
| 4 | **Kafka Broker Down (`:9092` unreachable)** | `CatalogAfterCommitListener` DB commit rollback නොකර `logger.error("Catalog refresh failed AFTER database commit...")` log කරයි. | Docker `cine-kafka` start කර, Fan startup sync (`gRPC ListShowtimes`) හෝ `/api/dev/catalog/publish-live/{id}` (dev) මඟින් sync කරන්න. |
| 5 | **gRPC Server Down (`:9090`)** | Fan backend startup sync fail විය හැක (`CatalogGrpcService` `Status.INTERNAL` හෝ connection refused). | Cinema backend run වන බව හා port `9090` firewall/LAN හි විවෘත බව බලන්න. |
| 6 | **Booking Race Condition (දෙදෙනෙකු එකම seat click)** | `ShowtimeRepository.findByIdForUpdate` pessimistic write lock + `uq_showtime_seat` DB constraint නිසා පළමුවැන්නා `CONFIRMED`, දෙවැන්නා `REJECTED` වේ. | ස්වයංක්‍රීයව ආරක්ෂිතයි; කිසිදු double-booking සිදු නොවේ. |
| 7 | **Wrong Kafka Topic Name** | `application.properties` හි `cinema.catalog` හා `ReservationResultProducer` හි `reservation.results`, `ReservationKafkaConsumer` හි `reservation.requests` තහවුරු කර ඇත. | Topics auto-create off කර ඇති බැවින් (`KAFKA_AUTO_CREATE_TOPICS_ENABLE=false`), නිවැරදි නම් 3 ඇත්දැයි `kafka-topics --list` බලන්න. |
| 8 | **Corrupt / Oversized Poster (`>2MB` or PDF renamed `.jpg`)** | `Movies.jsx` `validatePosterFile()` මුලින් block කරයි; bypass කළහොත් `MoviePosterService` ImageIO byte decode මඟින් `400 Bad Request` return කරයි. | Valid JPEG/PNG/WebP `<= 2MB` පමණක් upload කරන්න. |
| 9 | **Invalid / Overlapping Showtime** | `ShowtimeService` past date (`400`), `seatsPerRow > totalSeats` (`400`), overlap (`409`), හෝ booked lock (`409`) return කරයි. `Showtimes.jsx` modal inputs මකා නොදමා error පෙන්වයි. | Modal එකේ error කියවා වේලාව/ආසන නිවැරදි කර නැවත Save කරන්න. |
| 10 | **Mobile Horizontal Scroll / Hidden Actions** | `index.css` & `live-data.css` tables -> mobile cards බවට හරවයි, seat grid internal scroll දෙයි, toast bottom nav එකට ඉහළින් තබයි. | `Ctrl+Shift+M` හි `320px–1440px` පරීක්ෂා කරන්න. |
| 11 | **Leaked Secrets / CSV Formula Injection** | `.env` `.gitignore` කර ඇත; JWT console logs නැත; `Reservations.jsx` `safeCsvCell()` මඟින් `= + @ -` prefix cells escape කරයි. | `.env` හෝ `cine_token` කිසිවිටෙක commit හෝ share නොකරන්න. |
