# `frontend/src/live-data.css` — Live Data, Reservations & Accessibility Layer

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/live-data.css`
- **විසඳන ගැටලුව:** `index.css` පිටුපසින් cascade වෙමින් API error/loading states, Reservations KPI/toolbar/modals, ConfirmModal, n8n seam modal, showtime filter bar, row-labeled seat grid, diagonal-hatched reserved seats, සහ `>=44px` mobile touch targets සපයයි.

## 2. Linked Files
- Imported second in `src/main.jsx` (overrides `src/index.css`).

## 3. Key Class Groups
- **Live Feedback:** `.api-error-panel`, `.api-loading-state`, `.topbar-refresh`
- **Authentication & Register:** `.register-form-side`, `.req-mark`, `.opt-mark`, `.field-hint`, `.auth-switch-copy`, `.auth-inline-link`, accessible `:focus-visible` violet rings
- **Reservations:** `.reservation-kpis`, `.reservation-toolbar`, `.reservation-dl`, `.payment-highlight`, `.reservation-action-error`
- **Polish & Accessibility:** `.sidebar-spark-btn`, `.assistant-seam-*`, `.confirm-modal-*`, `.showtime-filters`, `.seat-rows-container`, `.seat-row-label`, `.seat-pagination`

## 4. Mobile Fixes (Code Snippet)
```css
@media (max-width: 700px) {
  .hamburger, .mobile-search-toggle, .user-button, .mobile-close {
    min-width: 44px; min-height: 44px;
  }
  .toast { bottom: calc(82px + env(safe-area-inset-bottom)); }
}
```
- `.toast` bottom nav (height ~65px) එකට ඉහළින් පෙන්වීම නිසා mobile toast message කියවීමට හෝ close කිරීමට බාධා නොවේ.
- `.seat.reserved` diagonal stripe pattern එක color-blind users ලට reserved vs open වෙන් කර හඳුනාගැනීමට උපකාරී වේ.

## 5. Non-Obvious Decisions
- `index.css` හි මූලික layout වෙනස් නොකර අමතර/override styles `live-data.css` හි තබා ඇති බැවින් merge හා maintenance පහසුය.

## 6. Sample Effect
`<= 930px`: `.reservation-kpis` goes from 4 columns to 2 columns cleanly.

## 7. Run & Debug
- `320px` width හි Reservation details modal සහ Seat pagination bar check කරන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `.seat.reserved` හි `repeating-linear-gradient` rule එක කියවන්න.
- **Q1:** Touch targets `44px` කරන්නේ ඇයි? **A:** WCAG / Apple HIG mobile accessibility ප්‍රමිතිය අනුව ඇඟිල්ලෙන් පහසුවෙන් tap කිරීමටය.
- **Q2:** `env(safe-area-inset-bottom)` යනු කුමක්ද? **A:** Modern iPhone/Android gesture bar ප්‍රදේශය යට නොවී space තැබීමට භාවිතා කරන CSS function එකකි.
- **Q3:** `live-data.css` `index.css` ට පසුව import කරන්නේ ඇයි? **A:** CSS cascade නීතිය අනුව mobile overrides නිවැරදිව බලපැවැත්වීමට.
