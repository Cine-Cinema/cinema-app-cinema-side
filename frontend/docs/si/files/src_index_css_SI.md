# `frontend/src/index.css` — Core White/Violet Design System

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/index.css`
- **විසඳන ගැටලුව:** Cine Cinema හි සම්පූර්ණ visual theme (white cards, soft shadows, violet accents, typography, navigation, modals, seat grid, සහ responsive breakpoints) නිර්වචනය කරයි.

## 2. Linked Files
- Imported first in `src/main.jsx` (before `src/live-data.css`).

## 3. ප්‍රධාන CSS Variables & Layout Classes
- `:root` tokens: `--ink`, `--muted`, `--text`, `--purple (#6655e8)`, `--purple-dark`, `--border`, `--shadow`.
- Shell: `.app-shell`, `.sidebar`, `.main-column`, `.topbar`, `.page-container` (පැරණි `.mode-banner` UI එක `Layout.jsx` වෙතින් ඉවත් කර ඇත).
- Components: `.hero-banner`, `.metrics-grid`, `.panel`, `.movie-grid`, `.seat-grid`, `.modal-backdrop`, `.modal-card`, `.toast`, `.login-page`.

## 4. Responsive Mechanics (Code Snippet)
```css
@media (max-width: 700px) {
  .responsive-table tr {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .responsive-table td::before {
    content: attr(data-label);
  }
}
```
- `930px`: Desktop sidebar hidden -> `.mobile-sidebar` drawer.
- `700px`: Bottom nav appears, search bar moves below topbar, tables become 2-column cards.
- `430px` / `360px`: 1-column movie grid, compact padding, stacked modal forms.

## 5. Non-Obvious Decisions
- `#root { overflow-x: clip; }`: Sticky sidebar ක්‍රියාත්මක වීමට බාධා නොකර horizontal page overflow වළක්වයි (`overflow-x: hidden` sticky positions බිඳ දමයි!).
- `font-size: 16px` on mobile inputs: iOS Safari tap auto-zoom වළක්වයි.
- `@media (prefers-reduced-motion: reduce)`: Motion sensitivity ඇති අයට animations අක්‍රිය කරයි.

## 6. Sample Responsive Rule
`.movie-grid` goes 4 cols (`>1200px`) -> 3 cols (`<=1200px`) -> 2 cols (`<=700px`) -> 1 col (`<=430px`).

## 7. Run & Debug
- `vite build` හිදී CSS bundle වේ. Firefox Responsive Design Mode (`Ctrl+Shift+M`) මඟින් `320px–1440px` පරීක්ෂා කරන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `index.css` හි `:focus-visible` outline rule එක සොයන්න.
- **Q1:** `overflow-x: hidden` වෙනුවට `overflow-x: clip` දැමුවේ ඇයි? **A:** `position: sticky` sidebar එක නිවැරදිව වැඩ කිරීමට `clip` ඉඩ දෙන බැවිනි.
- **Q2:** Mobile inputs `16px` තබන්නේ ඇයි? **A:** `16px` ට වඩා කුඩා font ඇති input focus කළ විට iOS browsers page zoom කරන නිසාය.
- **Q3:** `.responsive-table` හි label පෙනෙන්නේ කෙසේද? **A:** HTML `td` element හි `data-label` attribute එක CSS `attr(data-label)` මඟින් කියවීමෙනි.
