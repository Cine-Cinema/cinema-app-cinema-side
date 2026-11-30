# 06 — Design System, Accessibility සහ Mobile Responsiveness

Cine Cinema Frontend එක **White / Light Theme + Violet Accents** මත පදනම් වූ පිරිසිදු, වේගවත් හා ජංගම දුරකථන හිතකාමී UI එකකි.

---

## 1. Design Tokens (`src/index.css`)

- **පසුබිම (Background):** `#f7f8fc` (සහ panels සඳහා `#ffffff`)
- **Primary Accent (Violet):** `--purple: #6655e8`, `--purple-dark: #503cce`
- **Text Hierarchy:** `--ink: #242742` (headings), `--text: #5f6581` (body), `--muted: #9296a9`
- **Border & Soft Shadow:** `--border: #e9eaf2`, `--shadow: 0 10px 28px rgba(42,44,87,.035)`
- **Semantic Badges:**
  - `PAID` / `ACTIVE` -> Mint Green (`#e7f8ef` / `#2da876`)
  - `CONFIRMED` -> Soft Indigo (`#eef1ff` / `#7062e1`)
  - `REJECTED` / `INACTIVE` -> Coral Red (`#fff0ed` / `#e0816e`)

---

## 2. Responsive Breakpoints උපායමාර්ගය

| Breakpoint | ඉලක්ක උපාංගය | Layout හැසිරීම |
|---|---|---|
| **`>= 1201px`** | Desktop (`1440px`) | `256px` sticky sidebar, 4-col movie grid, 4-col metrics, සම්පූර්ණ data tables |
| **`<= 1200px`** | Laptop (`1024px`) | `231px` sidebar, 3-col movie grid, compressed padding |
| **`<= 930px`** | Tablet (`768px`) | Desktop sidebar සැඟවී Hamburger button + slide-out `.mobile-sidebar` drawer පෙන්වයි |
| **`<= 700px`** | Mobile Phones | Fixed bottom nav (Home, Movies, Shows, Bookings), search expands below topbar, 2-col metrics, **tables convert to labeled mobile cards**, toast moves above bottom nav (`bottom: 82px`), **`>= 44px` touch targets** |
| **`<= 430px`** | Small Phones (`375px–430px`) | 1-col movie grid, modal form grids stack vertically (`1fr`), full-width modal buttons |
| **`<= 360px`** | Ultra-compact (`320px–360px`) | Reduced padding (`9px`), responsive `clamp()` font sizing, zero horizontal body overflow (`overflow-x: clip`) |

---

## 3. ප්‍රධාන Responsive & Accessibility විසඳුම්

1. **Table-to-Card Transformation (`<= 700px`):**
   - Showtimes සහ Reservations වැනි තීරු 7ක tables දුරකථන තිරයේ කුඩා නොකර, CSS `.responsive-table` මඟින් සෑම `<tr>` එකක්ම 2-column labeled card එකක් බවට හරවයි (`td::before { content: attr(data-label); }`).
2. **Seat Map Internal Horizontal Scroll (`Seats.jsx`):**
   - `seatsPerRow` විශාල වුවද මුළු පිටුවම sideways scroll නොවී, `.seat-grid-scroll` box එක ඇතුළත පමණක් `overflow-x: auto` මඟින් swipe කළ හැකිය.
   - ආසන `> 300` ඇති විශාල ශාලා වලදී row-pagination මඟින් browser freeze වීම වළක්වයි.
   - Available (solid violet) සහ Reserved (diagonal-hatched slate) ලෙස වර්ණ මෙන්ම **රටා වෙනසක්ද** ඇති බැවින් color-blind accessibility රැකේ.
3. **Keyboard & Screen-Reader Accessibility:**
   - `Skip to page content` link (`#main-content`)
   - `Ctrl+K` / `Cmd+K` search shortcut
   - `Modal`: body scroll lock, `Escape` key close, `Tab` focus trap, සහ close වූ පසු trigger button එකට focus return කිරීම
   - iOS Safari auto-zoom වැළැක්වීමට mobile inputs `font-size: 16px`
   - `@media (prefers-reduced-motion: reduce)` සඳහා animations අවම කිරීම

---

## 4. Responsive QA Checklist (අතින් Firefox/Chrome හි පරීක්ෂා කිරීම සඳහා)

`Ctrl + Shift + M` (Firefox Responsive Design Mode) විවෘත කර **`320, 360, 375, 390, 430, 768, 1024, 1440px`** පරීක්ෂා කරන්න:
- [ ] **All 8 routes (`/login`, `/register`, `/`, `/movies`, `/showtimes`, `/seats`, `/reservations`, `/profile`):** Horizontal page scrollbar එකක් නොමැත (`document.documentElement.scrollWidth <= window.innerWidth`).
- [ ] **Login & Register (`320px–1440px`):** `.login-art` desktop හි දිස්වේ; `<= 700px` හි සැඟවී clean white/violet form එක පමණක් දිස්වේ (`Sign in instead` / `Create manager account` link overlap නොවේ).
- [ ] Mobile drawer විවෘත කර සියලුම පිටු 6ට පිවිසිය හැක; `Escape` මඟින් වැසේ.
- [ ] Bottom nav bar එක `<= 700px` හි දිස්වේ; Toast notification එක එය මත වැටෙන්නේ නැත.
- [ ] Movies / Showtimes / Reservations modals තිරයෙන් පිටතට නොයයි; keyboard `Tab` ඇතුළත රැඳේ.
- [ ] Seat grid පැනලය ඇතුළත පමණක් swipe වේ; seat එකක් click කළ විට කිසිවක් book නොවේ.

*(මෙම environment එකේ `chrome_devtools` MCP සම්බන්ධ වී නොතිබූ බැවින් සජීවී Chrome browser viewport test එක පරිශීලකයා විසින් සිය Firefox/Chrome browser එකේ run කර තහවුරු කළ යුතුය — විස්තර `08_FRONTEND_QA_CHECKLIST_SI.md` හි ඇත.)*
