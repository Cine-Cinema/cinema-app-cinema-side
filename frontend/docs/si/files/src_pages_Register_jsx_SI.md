# `frontend/src/pages/Register.jsx` — Cinema Manager Registration Page

## 1. මෙම ගොනුව පවතින්නේ ඇයි? (Why This File Exists)
- **Path:** `frontend/src/pages/Register.jsx`
- නව Cinema Manager ගිණුමක් සාදාගැනීම සඳහා පිරිසිදු, ආරක්ෂිත සහ mobile-responsive registration පිටුවක් (`/register`) ලබා දීමට මෙම ගොනුව පවතී.
- Spring Boot backend හි සැබෑ `RegisterRequest` DTO නීති වලට අනුකූලව data validate කර, `POST /api/auth/register` endpoint එකට යවා, සාර්ථක වූ පසු manager ව `/login` පිටුව වෙත යොමු කරයි.

---

## 2. Frontend Architecture තුළ මෙහි ස්ථානය
- **Public Authentication Route (`/register`):** [`src/App.jsx`](../files/src_App_jsx_SI.md) හි `<Routes>` ඇතුළත render වේ.
- පරිශීලකයා දැනටමත් sign in වී ඇත්නම් (`isAuthenticated === true`), `App.jsx` මඟින් ස්වයංක්‍රීයව `/` (Dashboard) වෙත redirect කරයි.
- API calls සෘජුව `fetch()` වලින් නොකර, centralized [`src/lib/api.js`](./src_lib_api_js_SI.md) හි ඇති `registerPayload()` සහ `register()` භාවිත කරයි.

---

## 3. Imports හා සම්බන්ධිත ගොනු (Required Imports)
```jsx
import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import {
  ArrowLeft, ArrowRight, Building2, Clapperboard, Eye, EyeOff,
  LockKeyhole, Mail, MapPin, ShieldCheck, Sparkles, AlertCircle
} from 'lucide-react';
import { register, registerPayload } from '../lib/api';
```
- `useNavigate`: සාර්ථක registration එකකින් පසු `/login` වෙත email state සමඟ යොමු කිරීමට.
- `Link`: `/login` පිටුවට ආපසු යාමට (`Sign in instead`, `Sign in here`).
- `lucide-react`: පවතින white/violet Login design එකට ගැළපෙන icons.

---

## 4. Props සහ Local State
- **Props:** `{ notice, isSubmitting = false }`
  - `notice(message, type)`: `App.jsx` මඟින් ලබා දෙන toast notification function එක.
  - `isSubmitting`: default `false`; button busy/disabled තත්ත්වය SSR පරීක්ෂණවලදී පරීක්ෂා කිරීමටත් උපකාරී වේ.
- **Local State:**
  - `form`: `{ name: '', address: '', email: '', password: '', confirmPassword: '' }`
  - `showPassword` / `showConfirm`: Password සහ Confirm password ඇතුළත් කළ අගයන් පෙන්වීම/සැඟවීම සඳහා boolean state දෙකක්.
  - `working`: API request එකක් යන අතරතුර `true` වේ (loading UI + double-submit වැළැක්වීම).
  - `errorMessage`: Form මුදුනේ inline error banner එක පෙන්වීමට.

---

## 5. Form Fields (Spring Boot `RegisterRequest.java` අනුව)
Backend `RegisterRequest.java` DTO එක පරීක්ෂා කර ස්ථිර කළ නිවැරදි fields 4 + client-only confirm field එක:

| Field (`name`) | Required? | Constraints | Backend DTO mapping |
|---|---|---|---|
| `name` | ඔව් (`*`) | `@NotBlank`, max 100 chars | `RegisterRequest.name` |
| `address` | නැත (`optional`) | max 200 chars; හිස් නම් `null` ලෙස යවයි | `RegisterRequest.address` |
| `email` | ඔව් (`*`) | `@NotBlank`, `@Email`, max 100 chars, trimmed & lowercase | `RegisterRequest.email` |
| `password` | ඔව් (`*`) | `@NotBlank`, 8–100 chars | `RegisterRequest.password` |
| `confirmPassword` | Frontend පමණි | `password` හා සමාන විය යුතුය | **Backend වෙත නොයවයි** |

---

## 6. Client-Side Validation නීති (`registerPayload`)
[`src/lib/api.js`](./src_lib_api_js_SI.md) හි ඇති `registerPayload(form)` submit කිරීමට පෙර පහත දේ පරීක්ෂා කරයි:
1. `name` හිස් නම් හෝ අක්ෂර 100 ඉක්මවයි නම් Error විසි කරයි.
2. `address` අක්ෂර 200 ඉක්මවයි නම් Error විසි කරයි (`''` නම් `null` බවට පත් කරයි).
3. `email` හිස් නම්, invalid email format නම්, හෝ අක්ෂර 100 ඉක්මවයි නම් Error විසි කරයි (`trim().toLowerCase()`).
4. `password` අක්ෂර 8ට අඩු හෝ 100ට වැඩි නම් Error විසි කරයි.
5. `password !== confirmPassword` නම් `'Passwords do not match.'` Error විසි කරයි.

---

## 7. `confirmPassword` Backend වෙත නොයවන්නේ ඇයි?
- Backend `RegisterRequest.java` හි ඇත්තේ `name`, `address`, `email`, `password` පමණි; `confirmPassword` field එකක් එහි නැත.
- එය client-side typing වැරදි වැළැක්වීමේ UX ආරක්ෂාවක් පමණක් වන අතර, `registerPayload(form)` මඟින් JSON payload එකෙන් `confirmPassword` සම්පූර්ණයෙන්ම ඉවත් කර පිරිසිදු `{ name, address, email, password }` පමණක් Spring Boot වෙත යවයි.

---

## 8. Password Show / Hide Toggles
- `password` සහ `confirmPassword` input දෙකටම වෙන වෙනම toggle buttons (`Eye` / `EyeOff`) ඇත.
- Button `type="button"` නිසා එය click කළ විට form එක submit නොවේ.
- Screen readers සඳහා `aria-label` එක `'Show password'` <-> `'Hide password'` (සහ `'Show confirm password'` <-> `'Hide confirm password'`) ලෙස මාරු වේ.

---

## 9. Loading State & Double-Submit වැළැක්වීම
```jsx
async function submit(event) {
  event.preventDefault();
  if (working) return;
  await executeRegistration({ form, setErrorMessage, setWorking, notice, navigate });
}
```
- Submit කළ මොහොතේ `setWorking(true)` වේ -> button එක `disabled={working}` වී `'Creating account…'` ලෙස පෙන්වයි.
- Request එක අවසන් නොවී නැවත click කළහොත් `if (working) return;` මඟින් අමතර request යාම වළක්වයි.
- `finally { setWorking(false); }` නිසා error එකක් ආවත් button එක නැවත සක්‍රීය වේ.

---

## 10. සාර්ථක Flow සහ `/login` වෙත Redirect වීම
- Spring Boot `AuthController.register()` return කරන්නේ `201 Created` සමඟ `CinemaResponse { id, name, address, email }` පමණි (**JWT එකක් නොදෙයි**).
- එබැවින් `executeRegistration()`:
  1. `notice('Account created for ... Sign in to continue.', 'success')` පෙන්වයි.
  2. `navigate('/login', { replace: true, state: { registeredEmail: createdEmail } })` මඟින් `/login` වෙත යොමු කරයි.
  3. [`Login.jsx`](./src_pages_Login_jsx_SI.md) එම email එක auto-fill කර, **"Account created"** success කොටුව පෙන්වයි.

---

## 11. Error Handling (දෝෂ හැසිරවීම)
| දෝෂය | මූලාශ්‍රය | UI ප්‍රතිචාරය |
|---|---|---|
| Client validation error / mismatch | `registerPayload()` | API call නොකරම `errorMessage` inline alert එක පෙන්වයි |
| `400 Bad Request` | Spring `@Valid` `GlobalExceptionHandler` | `ApiError.extractErrorDetails` field errors පණිවිඩය inline alert + toast ලෙස පෙන්වයි |
| `409 Conflict` | `AuthService`: `"This email is already registered"` | Inline alert box (`role="alert"`) + error toast මඟින් duplicate email බව පැහැදිලිව පෙන්වයි |
| Network / server down (`status 0`) | `api.js` `request()` `catch` | `'Unable to reach the server. Please check your connection and try again.'` පෙන්වයි (fake success නොපෙන්වයි) |

---

## 12. White/Violet Theme සහ Responsive Layout
- [`Login.jsx`](./src_pages_Login_jsx_SI.md) හි ඇති `.login-page` two-column grid එකම භාවිත කරයි:
  - **Desktop (`> 700px`):** වම් පස violet `.login-art` panel එක (*"One cinema, one shared team."*); දකුණු පස සුදු `.login-form-side.register-form-side` form එක.
  - **Mobile (`<= 700px`):** `.login-art` සැඟවී form එක සම්පූර්ණ screen width එක ගනී; `.register-form-side` padding `68px 20px 44px` වන අතර `.back-preview` link එක ඉහළ දකුණේ (`top: 22px`) පිරිසිදුව ස්ථානගත වේ.

---

## 13. Accessibility (ප්‍රවේශ්‍යතාව)
- සෑම field එකක්ම semantic `<label>` තුළ ඇත; අවශ්‍ය fields සඳහා `*` සහ optional field සඳහා `(optional)` ලකුණු කර ඇත.
- Browser autofill සඳහා `autoComplete="organization"`, `"street-address"`, `"email"`, `"new-password"`.
- Keyboard users සඳහා `live-data.css` හි `:focus-visible` violet outline (`#7661ef`) සකසා ඇත.
- Error box එකට `role="alert"` ලබා දී ඇත; decorative icons වලට `aria-hidden="true"` ඇත.

---

## 14. සැබෑ කේත පැහැදිලි කිරීම (`executeRegistration` + Form)
```jsx
export async function executeRegistration({
  form,
  registerFn = register,
  setErrorMessage,
  setWorking,
  notice,
  navigate,
}) {
  setErrorMessage('');
  try {
    registerPayload(form); // confirmPassword check + strip
  } catch (validationError) {
    setErrorMessage(validationError.message);
    return false;
  }

  setWorking(true);
  try {
    const created = await registerFn(form);
    const createdEmail = created?.email || form.email.trim().toLowerCase();
    notice?.(`Account created for ${createdEmail}. Sign in to continue.`, 'success');
    navigate('/login', {
      replace: true,
      state: { registeredEmail: createdEmail },
    });
    return true;
  } catch (error) {
    const msg = error.message || 'Registration failed. Please check your details and try again.';
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}
```

---

## 15. පියවරෙන් පියවර උදාහරණයක් (Sample Trace)
1. Manager `Register` පිටුවේ ඇතුළත් කරයි:
   - Name: `"Cine Cinema"`
   - Address: `"42 Galle Road, Colombo 03"`
   - Email: `"Manager2@CineCinema.LK "`
   - Password: `"SecretPass99"`
   - Confirm: `"SecretPass99"`
2. `registerPayload(form)` නිපදවන JSON body:
   `{ "name": "Cine Cinema", "address": "42 Galle Road, Colombo 03", "email": "manager2@cinecinema.lk", "password": "SecretPass99" }`
3. `POST /api/auth/register` -> `AuthService.register()` password hash කර PostgreSQL `cinema` වගුවට insert කර `201 Created` JSON `{ "id": 2, "name": "Cine Cinema", "address": "42 Galle Road, Colombo 03", "email": "manager2@cinecinema.lk" }` return කරයි.
4. Frontend එක manager ව `/login` වෙත ගෙන ගොස් `"manager2@cinecinema.lk"` email input එක පුරවයි.

---

## 16. Single-Cinema Multi-Manager ගෘහ නිර්මාණය
- මෙම ව්‍යාපෘතියේ `AuthService.java` තුළ single-account lock එක ඉවත් කර ඇති බැවින් (`existsByEmail` පමණක් පරීක්ෂා වේ), එකම සිනමාහල (Screen 01) සඳහා manager accounts කිහිපයක් register කළ හැක.
- Database හි `movie`, `showtime`, `reservation` වගු වල `cinema_id` foreign key එකක් නොමැති නිසා, සෑම manager account එකක්ම **එකම සිනමාහලේ එකම Screen 01 catalog සහ bookings** කළමනාකරණය කරයි; වෙනම cinemas හෝ halls නොසෑදේ.

---

## 17. ප්‍රායෝගික අභ්‍යාස (Hands-On Exercises)
1. **Validation පරීක්ෂාව:** Password එකට `"123456"` (අක්ෂර 6ක්) සහ Confirm හි වෙනස් අගයක් ගසා submit කර, Network tab එකේ කිසිදු API request එකක් **නොයන** බව තහවුරු කරන්න.
2. **Payload පරීක්ෂාව:** නිවැරදි දත්ත ඇතුළත් කර submit කළ විට Browser DevTools -> Network -> `/api/auth/register` Request Payload එකේ `confirmPassword` **නැති බව** බලන්න.
3. **Mobile Resize:** DevTools `375px` width හිදී `.login-art` සැඟවී ඇති ආකාරය සහ `"Sign in instead"` link එක form icon එක සමඟ නොගැටෙන බව බලන්න.

---

## 18. පුහුණු ප්‍රශ්න සහ පිළිතුරු (Exercises Q&A)
- **Q1:** `Register.jsx` සාර්ථක වූ පසු එකවර Dashboard (`/`) වෙත නොයවා `/login` වෙත යවන්නේ ඇයි?
  **A:** Spring Boot `POST /api/auth/register` endpoint එක `CinemaResponse` පමණක් return කරන අතර JWT token එකක් නිකුත් නොකරන බැවිනි. Authentication සඳහා `POST /api/auth/login` කළ යුතුමය.
- **Q2:** නව manager කෙනෙක් register වූ පසු නව auditorium/hall එකක් හැදෙනවාද?
  **A:** නැත. Backend `cinema` table එකේ නව manager login row එකක් පමණක් සෑදෙන අතර, සියලුම `movies`, `showtimes`, `seats`, සහ `reservations` Screen 01 සඳහා පොදුවේ පවතී.
- **Q3:** Submit button එක click කළ විට `disabled={working}` තිබීම වැදගත් ඇයි?
  **A:** Network ප්‍රමාදයකදී පරිශීලකයා දෙවරක් click කළහොත් පළමු request එකෙන් account සෑදී දෙවැන්නෙන් `409 Conflict` error එකක් ඒම වළක්වා ගැනීමටයි.
