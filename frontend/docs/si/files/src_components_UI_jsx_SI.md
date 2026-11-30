# `frontend/src/components/UI.jsx` — Reusable Accessible UI Primitives

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/components/UI.jsx`
- **විසඳන ගැටලුව:** ව්‍යාපෘතිය පුරා නැවත භාවිතා වන `Badge`, `Poster`, `Modal`, `ConfirmModal`, `EmptyState`, `Spinner`, `Metric`, `ReservationRow` වැනි UI blocks එකම design & accessibility ප්‍රමිතියෙන් සපයයි.

## 2. Exports & Linked Files
- Exports: `Badge`, `Poster`, `Modal`, `ConfirmModal`, `EmptyState`, `Spinner`, `SectionTitle`, `ReservationStatus`, `ReservationRow`, `Metric`, `formatShowDate`.
- Linked: `api.js` (`money`, `niceDate`).

## 3. Components & Props
- `Poster({ movie, small, cacheBust })`: `[imgFailed, setImgFailed]` state මඟින් poster image නැති විට/load fail වූ විට CSS gradient card පෙන්වයි; `cacheBust` query parameter `?v=...` මඟින් browser image cache reset කරයි.
- `Modal({ title, subtitle, onClose, children })`: `dialogRef`, `onCloseRef`, `Escape` close, `Tab` focus trap, body scroll lock, focus restoration.
- `ConfirmModal({ title, subtitle, message, confirmLabel, danger, busy, error, onConfirm, onCancel })`: `window.confirm` වෙනුවට in-app modal.
- `ReservationRow({ r, onPay, onView, canPay, paying })`: `data-label` attributes මඟින් mobile card view සඳහා CSS හට labels සපයයි.

## 4. Accessibility Focus Trap Flow (`Modal`)
```jsx
if (event.shiftKey && document.activeElement === first) {
  event.preventDefault();
  last.focus();
} else if (!event.shiftKey && document.activeElement === last) {
  event.preventDefault();
  first.focus();
}
```
Modal open වූ විට `triggerElement` මතක තබා ගෙන close වන cleanup function එකේදී `triggerElement.focus()` මඟින් keyboard focus ආපසු ලබා දෙයි.

## 5. Non-Obvious Decisions
- `onCloseRef` භාවිතා කරන්නේ parent component render වන සෑම වාරයකම `Modal` `useEffect` නැවත attach වී focus reset වීම වැළැක්වීමටයි.
- `Poster` හි DOM `e.currentTarget.style.display = 'none'` වෙනුවට React state `imgFailed` භාවිතා කරයි.

## 6. Sample Input -> Render
`Badge({ status: 'PAID' })` -> `<span class="badge success">...Paid</span>`

## 7. Run & Debug
- `Add movie` modal එක open කර `Tab` කිහිප වරක් ඔබා focus dialog ඇතුළත රැඳේදැයි හා `Escape` වලින් වැසේදැයි බලන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `Badge` component එකේ `'CONFIRMED'` සඳහා යෙදෙන CSS class එක කුමක්ද (`info`)? (2) `ReservationRow` හි `data-label` tags පරීක්ෂා කරන්න.
- **Q1:** `Poster` හි `?v=${cacheBust}` එක් කළේ ඇයි? **A:** Poster replace කළ විට URL එක `/api/movies/1/poster` ලෙසම තිබෙන නිසා browser cache bypass කිරීමට.
- **Q2:** `ReservationRow` හි `'Mark paid'` button පෙනෙන්නේ කවදාද? **A:** `status === 'CONFIRMED' && canPay` විට පමණි.
- **Q3:** `ConfirmModal` `busy` true විට Close/Cancel disable කරන්නේ ඇයි? **A:** API call එක අතරතුර user dialog එක වසා දැමීම වැළැක්වීමට.
