> **මෙම කොටස පරණ implementation එක විස්තර කරයි. වර්තමාන implementation සඳහා මෙහි සඳහන් updated workflow documentation බලන්න:**
> [docs/README.md](../docs/README.md) · [docs/workflows/13_RESERVATION_PAYMENT_SI.md](../docs/workflows/13_RESERVATION_PAYMENT_SI.md) · [docs/workflows/14_RESERVATION_CANCELLATION_SI.md](../docs/workflows/14_RESERVATION_CANCELLATION_SI.md) · [frontend/README.md](./README.md)
> *(සටහන: `GET /api/reservations`, `PUT /api/reservations/{id}/paid`, `POST /cancel`, `GET /archive` දැන් ක්‍රියාත්මක වන අතර `.env.local` override නොමැතිවම default active වේ; Preview mode ඉවත් කර ඇත.)*

---

# 🎬 Cine Cinema — Lesson 2.6: Reservation Management UI

## What's new

This is the complete Cinema-side Vite/React frontend based on your working **Lesson 2.5** white-theme UI. It preserves all seven pages and existing API mapping and adds:

- Elegant reservation overview stats (all, confirmed, paid, rejected).
- Search by customer, reservation UUID, movie and showtime using existing global header search.
- Filter by status and showtime; sort by newest, amount, name.
- Desktop table converts to **mobile booking cards** at <=700px.
- Read-only booking detail dialog, including rejected reason and assigned seats **only if supplied**.
- Export filtered reservations to CSV (keep exports secure; they contain personal customer information).
- Confirm-payment modal; no browser-only PAID update in live mode.
- A safe backend API switch: live reservation list/payment remains OFF until verified.
- Detailed comments in new/edited components and CSS.

## Installation (Ubuntu / IntelliJ)

From your Cinema side repository root:

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
cp -a frontend frontend-backup-before-2-6
unzip -o ~/Downloads/Cine_Cinema_Frontend_2_6_Reservations.zip -d .
cd frontend
npm install
npm run dev
```

Extract **from the cinema-app-cinema-side root** because the ZIP contains `frontend/`. Your backend remains on 8082, React normally on 5173. No changes to Kafka, gRPC, or PostgreSQL.

### Preview first

Open http://localhost:5173/reservations in your browser **before signing in**. In *Preview mode*, booking counts, status filters, detail dialog and mark-paid confirmation operate on clearly marked example data. They will not affect the real database.

### Live mode (safe by default)

Manager login and existing live movie, showtime, seat, and profile APIs remain wired as before. The uploaded Postman collection confirms **POST /api/dev/reservations** (development-only), but does NOT include manager REST endpoints for **GET reservation list** or **mark reservation as paid**. Never call the developer reservation endpoint from the manager UI: it would create bookings instead of listing them.

The new frontend will not invent list data, accept payment based on a UI button, or display samples in live mode.

#### Once you have VERIFIED/IMPLEMENTED manager endpoints

Add these values to `frontend/.env.local` **only after matching the real routes** (the examples below are a *proposed* REST contract, not verified existing endpoints):

```dotenv
# ONLY after your backend implements and authenticates these paths:
VITE_RESERVATIONS_LIST_PATH=/api/reservations
VITE_RESERVATION_PAID_PATH_TEMPLATE=/api/reservations/{id}/paid
VITE_RESERVATION_PAID_METHOD=PUT
```

Restart Vite after changing `.env.local`. The frontend validates that paths begin with `/api/` and sends the manager JWT with the request. It uses no direct browser connections to Kafka/PostgreSQL/gRPC.

See `BACKEND_RESERVATION_REST_HANDOFF.md` for requirements for the actual Spring controller, service, and DTO. We **did not create a blind backend patch** because the current Reservation entity/repository/controller code is not attached. Sending that code is the safe path to implement this without duplicating or breaking working Kafka processing.

## Test on phone-sized viewports

Firefox → Ctrl+Shift+M. Test 320, 375, 390, 430, 768, 1024, and 1440 pixels. Check sidebar drawer, mobile bottom navigation, reservation status tabs, selects, modal dialogs, disabled backend actions, scrollable seat maps, and loading/error states. On phones the reservation table turns into cards; no horizontal page scroll should be required.

## Testing status

JSX source syntax was checked in the creation environment with TypeScript's parser. A full `npm install` / browser-to-Spring-Boot test cannot be asserted until you run it on your machine and the optional reservation backend APIs are available. All other existing UI files were preserved from Lesson 2.5.
