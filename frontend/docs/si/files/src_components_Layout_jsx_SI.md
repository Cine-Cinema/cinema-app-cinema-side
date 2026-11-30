# `frontend/src/components/Layout.jsx` — App Shell, Navigation & Topbar

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/components/Layout.jsx`
- **විසඳන ගැටලුව:** Desktop sidebar, mobile slide-out drawer, mobile bottom bar, contextual search (`Ctrl+K`), topbar Refresh බොත්තම, manager account logout menu, සහ isolated n8n seam entry point සියලු protected පිටු වලට පොදුවේ ලබා දෙයි.

## 2. Imports / Exports & Linked Files
- Imports: `NavLink`, `useLocation`, `useNavigate`, Lucide icons, `AssistantSidebarCard`, `AssistantSeamModal`.
- Used by: `src/App.jsx`.

## 3. Props & Local State
- **Props:** `{ children, logout, query, setQuery, notice, refresh, refreshing, cinemaName, cinemaEmail }`
- **State:** `mobileOpen`, `searchOpen`, `userOpen`, `assistantOpen`
- **Refs:** `searchInputRef`, `userMenuRef`

## 4. User Interaction Flow
- `navItems` array එක desktop sidebar, mobile drawer, සහ mobile bottom nav (මූලික පිටු 4) අතර share වේ.
- `Ctrl+K` / `⌘K` search focus, `Escape`/outside click menu closing, mobile scroll lock (`document.body.style.overflow = 'hidden'`).
- **Topbar Refresh (`topbar-refresh`):** `refresh()` අමතා spinning indicator (`refreshing`) පෙන්වයි.
- **Account Menu (`userOpen`):** `cinemaName` සහ `cinemaEmail` පෙන්වා, **"Sign out"** click කළ විට `logout()` + `navigate('/login', { replace: true })` ක්‍රියාත්මක කරයි.

## 5. Non-Obvious Decisions
- **Single `navItems` array:** Mobile drawer එකේ route එකක් අමතක වීම වළක්වයි.
- **No Development Mode Banners:** Manager workspace UI පිරිසිදුව තබා ගැනීමට preview/connection status banners සම්පූර්ණයෙන් ඉවත් කර ඇත.
- **`/profile` හි search hide කිරීම (`searchDisabled`):** Settings පිටුවේ filter කිරීමට list එකක් නොමැති බැවින් අක්‍රිය search input එකක් නොපෙන්වයි.

## 6. Sample Interaction
User opens top-right user menu -> sees cinema name & manager email -> clicks **"Sign out"** -> `logout()` clears `cine_token` and navigates to `/login`.

## 7. Run & Debug
- Desktop හි `Ctrl+K` ඔබා search focus වේදැයි බලන්න; Mobile (`375px`) හි `.topbar-refresh` `44px` hit target, bottom nav සහ drawer check කරන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `mobile-bottom-nav` හි පෙන්වන පිටු 4 මොනවාද? (2) Topbar refresh button එකේ `aria-label` බලන්න.
- **Q1:** `useEffect(() => { ... }, [pathname])` ඇයි? **A:** Browser Back/Forward හෝ link click කර පිටුව මාරු වූ විගස open menus වැසීමට.
- **Q2:** `skip-link` එකේ ප්‍රයෝජනය කුමක්ද? **A:** Keyboard/screen-reader පරිශීලකයින්ට sidebar links මග හැර කෙලින්ම `#main-content` වෙත යෑමට.
- **Q3:** `navContent` variable එක දෙවරක් render කරන්නේ ඇයි? **A:** Desktop fixed sidebar සහ mobile overlay drawer යන දෙකම එකම navigation markup එක share කිරීමට.
