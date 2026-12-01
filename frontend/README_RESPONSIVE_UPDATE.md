> **මෙම කොටස පරණ implementation එක විස්තර කරයි. වර්තමාන implementation සඳහා මෙහි සඳහන් updated workflow documentation බලන්න:**
> [docs/README.md](../docs/README.md) · [docs/workflows/README.md](../docs/workflows/README.md) · [frontend/README.md](./README.md)

---

# Cine Cinema — White UI, Responsive Upgrade (Lesson 2.3)

This is an **overlay/update for the React + Vite frontend from the previous lesson**.
It keeps the white/violet visual style and all existing routes. It does not
modify the Cinema Spring Boot backend or the shared Kafka/gRPC contracts.

## Install on Ubuntu (from the cinema-side repository)

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
cp -a frontend frontend-before-responsive-backup
unzip -o ~/Downloads/Cine_Cinema_White_UI_Responsive_Update.zip -d frontend
cd frontend
npm install react-router@^7 lucide-react
npm run dev
```

The ZIP paths begin with `src/`, so unzip **into `frontend/`**, not into its parent.
Do not extract over work you want to keep without inspecting the differences.

## What's updated

- **All pages** support narrow phones (320/360/375/390/430px), tablets (768px),
  laptop screens (1024px), and desktop widths (1440px+).
- Hamburger drawer for all six pages on tablet/phone; four key links in a
  touch-friendly bottom navigation bar on phones.
- Mobile search expands below the header instead of crowding the title.
- Showtime, reservation, and dashboard booking tables become **labeled cards**
  under 700px rather than overflowing as seven tiny columns.
- Seat preview stays **read-only** and is horizontally scrollable *inside its panel*
  for large `seatsPerRow`, rather than scrolling the entire page.
- Scrollable modals, Escape-to-close, focus wrapping, body scroll lock,
  visible keyboard focus, reduced-motion preference, safe-area padding.
- Meaningful comments explain decisions in Layout, App, UI, page components,
  API layer, and the responsive CSS overrides.
- Live mode gets a **Refresh** button. Profile page no longer presents dummy
  address/email as real account data in live mode.

## Test every page

Open Firefox/Chrome developer tools -> **Responsive Design Mode**.
Test viewport widths **320, 375, 390, 430, 768, 1024, 1440px**.

| Page | Mobile checks |
|---|---|
| Login | No horizontal overflow, email/password visible, button tappable |
| Dashboard | Hero, metrics (two columns), screening list, reservation cards |
| Movies | One card per row on narrow phones; edit modal scrollable |
| Showtimes | Screening rows become labeled cards; modal inputs fit |
| Seats | Swipe grid horizontally; reserved seats visible; never editable |
| Reservations | Filter tabs scroll; booking cards show customer, seats, status, pay button |
| Profile | Connection cards fit; no fake profile presented in live mode |
| Shared layout | Hamburger drawer, search expand/collapse, bottom links, logout |

**Real API wiring:** The backend Postman collection has not been supplied to this
conversation. This package does **not** claim that profile, poster or live showtime
writes are wired. Movie REST calls and login remain as in the previous starter.
Check `src/lib/api.js` against `postman/Cine_Cinema_Complete_API_Tests.postman_collection.json`
before enabling missing operations. Live errors must be reported; do not silently
replace real data with the demo array.

**Server:** `npm run dev` starts React; Spring Boot must run separately on `:8082`.
Use the Vite `/api` proxy from `vite.config.js` for local development.
