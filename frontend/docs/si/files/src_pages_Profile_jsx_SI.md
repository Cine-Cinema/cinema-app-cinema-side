# `frontend/src/pages/Profile.jsx` — Manager Profile & Shared Hall Workspace

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/pages/Profile.jsx`
- **විසඳන ගැටලුව:** `GET/PUT /api/cinema/profile` මඟින් cinema/manager ගිණුමේ නම, ලිපිනය, හා email බැලීමට/සංස්කරණය කිරීමට සහ තනි ශාලා workspace පිළිවෙත් ("Workspace overview") පෙන්වීමට ඉඩ සලසයි.

## 2. Imports / Exports & Linked Files
- Imports: Lucide icons, `ConfirmModal` (`../components/UI`), `profilePayload` (`../lib/api`).
- Linked: `App.jsx` (`profile`, `loading`, `onSaveProfile`, `onReload`), `CinemaProfileController.java`.

## 3. Props & State
- **Props:** `{ profile, loading, onSaveProfile, onReload, notice }`
- **State:** `form`, `editing`, `busy`, `error`, `confirmEmailChange`.

## 4. User Interaction Flow
1. `useEffect([profile])` මඟින් `App.jsx` load කළ `profile` object එක `form` තුළට sync කරයි.
2. **"Edit profile"** click -> inputs edit කර Save ඔබයි.
3. `profilePayload(form)` validate කරයි (`name <= 100`, `address <= 200`, valid `email <= 100`).
4. Email වෙනස් කර ඇත්නම් `<ConfirmModal>` පෙන්වා confirmation ගත් පසු `onSaveProfile(form)` (`PUT /api/cinema/profile`) call කරයි.
5. Backend load error විට `Retry loading profile` button එක පෙන්වයි (`onReload`).

## 5. Non-Obvious Decisions
- **Email Change Warning:** Email යනු manager sign-in identifier එක බැවින් අත්වැරදීමකින් වෙනස් වීම වැළැක්වීමට explicit confirm modal එකක් පෙන්වයි.
- **Manager-Facing "Workspace overview":** Developer infrastructure details (host/port/Kafka/PostgreSQL) UI හි නොපෙන්වා manager කෙනෙකුට අදාළ *Single auditorium (Screen 01)*, *Overlap protection*, *Shared team access*, සහ *AI assistant (Coming soon)* තොරතුරු පෙන්වයි.
- **Null Address Fallback:** `CinemaProfileService` blank address `null` කරන බැවින් UI එක `'No address set'` පෙන්වයි.

## 6. Sample Request -> Response
`PUT /api/cinema/profile { "name": "Cine Cinema", "address": "Colombo 03", "email": "admin@cine.lk" }` -> `200 OK CinemaResponse` (password field කිසිවිටෙක return නොවේ).

## 7. Run & Debug
- Existing email වෙනත් manager account එකක email එකකට මාරු කිරීමට උත්සාහ කළ විට backend `409 Conflict` inline error පෙන්වනවාද බලන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `Profile.jsx` හි `maxLength` attributes 3 බලන්න. (2) Workspace overview card 4 කියවන්න.
- **Q1:** `CinemaProfileController` URL path එකේ `/{id}` නොගෙන `/api/cinema/profile` පමණක් ගන්නේ ඇයි? **A:** `@AuthenticationPrincipal Long cinemaId` හරහා JWT token එකෙන් ID ගන්නා නිසා වෙනත් අයගේ ID spoof කළ නොහැක.
- **Q2:** `CinemaResponse` හි `password` නැත්තේ ඇයි? **A:** BCrypt hash එක API client වෙත leak නොකිරීමට.
- **Q3:** Backend technical connection details UI එකෙන් ඉවත් කළේ ඇයි? **A:** සාමාන්‍ය Cinema Manager කෙනෙකුට internal server/database තොරතුරු අනවශ්‍ය වන අතර UI පිරිසිදුව තබා ගැනීමටය.
