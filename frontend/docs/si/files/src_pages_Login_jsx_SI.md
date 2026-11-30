# `frontend/src/pages/Login.jsx` — Cinema Manager Authentication Page

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/pages/Login.jsx`
- **විසඳන ගැටලුව:** Cinema Manager ගිණුමෙන් Spring Boot `POST /api/auth/login` වෙත sign in වීමට, `/register` පිටුවට පිවිසීමට, registration සාර්ථක වූ email auto-fill කර ගැනීමට, password toggle කිරීමට, හා errors inline ලෙස පෙන්වීමට UI සපයයි.

## 2. Imports / Exports & Linked Files
- Imports: `Link`, `useLocation`, `useNavigate`, Lucide icons, `login` (`../lib/api`).
- Exports: default `Login`, named `executeLogin`.
- Rendered at `/login` in `App.jsx`.

## 3. Props & State
- **Props:** `{ onLogin, notice, isSubmitting = false }`
- **Router State (`useLocation().state`):**
  - `registeredEmail`: [`Register.jsx`](./src_pages_Register_jsx_SI.md) සිට ආ විට email auto-fill කර **"Account created"** banner පෙන්වයි.
  - `from`: Unauthenticated visitor protected page එකකට යාමට උත්සාහ කළේ නම් sign-in පසු නැවත එම safe path එකටම යොමු කරයි.
- **Local State:** `email`, `password`, `visible`, `working`, `errorMessage`.

## 4. User Interaction Flow (`executeLogin` & `submit`)
```jsx
export async function executeLogin({
  email, password, loginFn = login, onLogin, notice, navigate, redirectTarget = '/', setErrorMessage, setWorking,
}) {
  setWorking(true);
  setErrorMessage('');
  try {
    const { token } = await loginFn(email, password);
    onLogin(token);
    notice?.('Signed in successfully.', 'success');
    navigate(redirectTarget, { replace: true });
    return true;
  } catch (error) {
    const msg = error.message || 'Sign in failed. Please check your email and password.';
    setErrorMessage(msg);
    notice?.(msg, 'error');
    return false;
  } finally {
    setWorking(false);
  }
}
```

## 5. Non-Obvious Decisions
- **Safe Redirect Check:** `fromPath.startsWith('/') && !fromPath.startsWith('//') && !fromPath.startsWith('/login') && !fromPath.startsWith('/register')` මඟින් external open redirects වළක්වයි.
- **`Link to="/register"`:** Header link ("Create manager account") සහ form පහළ ("Register here") යන දෙකම `/register` වෙත පැහැදිලිව සම්බන්ධ කරයි.
- **No Demo/Preview Copy:** Back-to-preview link හා preview sign-out බොත්තම් ඉවත් කර ඇත.

## 6. Sample Input -> API -> Render
`{ email: "manager@cine.lk", password: "..." }` -> `POST /api/auth/login` -> `200 { accessToken }` -> `onLogin(token)` -> navigates to `redirectTarget` (`'/'` or origin page).

## 7. Run & Debug
- `/register` සිට account සෑදූ විට `/login` හි **"Account created"** banner + email prefill දිස්වේද බලන්න; වැරදි මුරපදයකදී `401` inline alert පෙන්වයි.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) Password toggle button එකේ `aria-label` මාරු වන හැටි බලන්න. (2) `/register` සබැඳි 2 හඳුනාගන්න.
- **Q1:** `if (working) return;` ඇයි? **A:** Submit click කිහිපයක් මඟින් duplicate login requests යෑම වැළැක්වීමට.
- **Q2:** Already logged-in පරිශීලකයෙක් `/login` open කළ විට කුමක් වේද? **A:** `App.jsx` මඟින් Dashboard (`/`) වෙත redirect කරයි.
- **Q3:** `redirectTarget` හි `!fromPath.startsWith('//')` check එක ඇයි? **A:** Protocol-relative external redirect අවදානම වැළැක්වීමට.
