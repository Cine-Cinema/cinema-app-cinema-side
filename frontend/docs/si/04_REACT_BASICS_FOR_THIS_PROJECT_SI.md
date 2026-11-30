# 04 — මෙම ව්‍යාපෘතිය හරහා React මූලිකාංග (React Basics for This Project)

වෙනම සරල "Counter" උදාහරණ වෙනුවට, අපගේ **Cine Cinema** සැබෑ කේතය තුළ ඇති සංකල්ප භාවිතයෙන් React ඉගෙන ගනිමු.

---

## 1. JSX (JavaScript XML)

JSX යනු JavaScript කේතය ඇතුළත HTML වැනි UI syntax ලිවීමට ඉඩ දෙන ක්‍රමයකි.
- HTML හි `class` වෙනුවට **`className`** භාවිතා කරයි.
- `{...}` වරහන් තුළ JavaScript expressions (variables, ternary checks, `.map()`) ලියයි.

**සැබෑ උදාහරණය (`src/components/UI.jsx`):**
```jsx
export function Badge({ status, children }) {
  const key = String(status || children || 'neutral').toLowerCase();
  const klass = key === 'paid' || key === 'active' ? 'success' : 'neutral';
  return (
    <span className={`badge ${klass}`}>
      <span className="badge-dot" aria-hidden="true" />
      {children || status}
    </span>
  );
}
```
> **කුඩා අභ්‍යාසය:** `UI.jsx` හි `Badge` component එකේ `'pending'` status එක සඳහා `'info'` class එක එක් වන්නේ කෙසේදැයි සිතා බලන්න.

---

## 2. Components සහ Props

- **Component** යනු UI කොටසක් return කරන JavaScript function එකකි (`Dashboard`, `Movies`, `Modal`, `Poster`).
- **Props** යනු Parent component එක (`App.jsx`) විසින් Child component එකකට (`Movies.jsx`) යවන read-only input values හා callback functions වේ.

**සැබෑ උදාහරණය (`src/App.jsx` -> `src/pages/Movies.jsx`):**
```jsx
<Movies
  movies={movies}
  mode={mode}
  query={query}
  onSave={saveMovie}
/>
```
මෙහි `movies` යනු data array එකකි; `onSave` යනු Movies පිටුව form එක submit කළ විට `App.jsx` හි `saveMovie()` function එක ක්‍රියාත්මක කරන callback prop එකකි.

---

## 3. `useState` — වෙනස් වන UI දත්ත ගබඩා කිරීම

පරිශීලකයෙකු typing කරන විට, modal එකක් open/close කරන විට, හෝ loading state පෙන්වීමට `useState` භාවිතා කරයි. State වෙනස් වූ විට React එම කොටස ස්වයංක්‍රීයව නැවත render කරයි.

**සැබෑ උදාහරණය (`src/pages/Login.jsx`):**
```jsx
const [email, setEmail] = useState('');
const [working, setWorking] = useState(false);
```
- `working` `true` වූ විට Sign-in බොත්තම `disabled={working}` වී `"Signing in…"` ලෙස පෙන්වයි — double click වැළැක්වීම සඳහා!

---

## 4. `useEffect` — අතුරු ක්‍රියා (Side Effects & Lifecycle)

Browser DOM එක සමඟ ගනුදෙනු කිරීම, API data fetch කිරීම, event listeners දැමීම, හෝ object URLs පිරිසිදු කිරීම සඳහා `useEffect` භාවිතා වේ.

**සැබෑ උදාහරණය (`src/pages/Movies.jsx` — Poster Preview URL cleanup):**
```jsx
useEffect(() => {
  if (!posterFile) {
    setPosterPreviewUrl('');
    return undefined;
  }
  const url = URL.createObjectURL(posterFile);
  setPosterPreviewUrl(url);
  return () => URL.revokeObjectURL(url);
}, [posterFile]);
```
- Dependency array `[posterFile]` වෙනස් වන සෑම විටම නව preview URL එකක් සාදන අතර, cleanup function (`return () => URL.revokeObjectURL(url)`) මඟින් පැරණි memory නිදහස් කරයි!

---

## 5. `useMemo` — අනවශ්‍ය ගණනය කිරීම් වැළැක්වීම

විශාල list එකක් filter හෝ sort කිරීමට `useMemo` භාවිතා කරන්නේ, ඊට අදාළ dependencies වෙනස් වූ විට පමණක් නැවත ගණනය කිරීමටය.

**සැබෑ උදාහරණය (`src/pages/Reservations.jsx`):**
```jsx
const filtered = useMemo(() => reservations.filter(...).sort(...),
  [reservations, filter, selectedShowtime, query, sort]);
```

---

## 6. Forms, Event Handlers සහ `async/await` + `fetch`

Form එකක් submit කරන විට browser එක page refresh කිරීම නැවැත්වීමට `event.preventDefault()` යොදයි. API call එකක් අසාර්ථක විය හැකි බැවින් සෑම විටම `try / catch / finally` භාවිතා කරයි.

**සැබෑ උදාහරණය (`src/pages/Showtimes.jsx`):**
```jsx
async function save(event) {
  event.preventDefault();
  setFormError('');
  ...
  setBusy(true);
  try {
    await onSave(form, editing);
    setModal(false);
  } catch (error) {
    setFormError(error.message || 'Unable to save showtime.');
    notice(error.message, 'error');
  } finally {
    setBusy(false);
  }
}
```
- `finally` block එක නිසා API error එකක් ආවත් `busy` නැවත `false` වී බොත්තම unlock වේ, සහ form inputs නැති නොවී රැඳේ!

---

## 7. Routing (`react-router`)

`BrowserRouter`, `Routes`, `Route`, `NavLink`, `useNavigate`, `useSearchParams`:
- `<NavLink to="/movies">` active class එක ස්වයංක්‍රීයව දෙයි.
- `useSearchParams()` මඟින් `/seats?showtime=6` හෝ `/movies?new=1` වැනි URL query parameters කියවයි.

---

## 8. CSS Grid & Media Queries

අපගේ `src/index.css` හි Tailwind නොමැතිව සෘජු CSS Grid හා `@media` queries භාවිතා කරයි:
- Desktop: `.movie-grid` තීරු 4 (`repeat(4, minmax(0, 1fr))`)
- Tablet (`<= 1200px`): තීරු 3
- Mobile (`<= 700px`): තීරු 2, සහ tables -> `.responsive-table` මඟින් labeled mobile cards බවට හැරේ
- Small phone (`<= 430px`): තීරු 1 (`1fr`)

> **අවසාන කුඩා අභ්‍යාසය:** `src/pages/Movies.jsx` හි `filtered` filter logic එක පරීක්ෂා කර, movie එකේ `id` අංකයෙන්ද search කළ හැකි වන පරිදි filter string එක වෙනස් කරන ආකාරය සිතා බලන්න (`${movie.id} ${movie.title} ...`).
