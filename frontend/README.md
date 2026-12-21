# THE B9 LOUNGE — Frontend

React 18 + TypeScript + Vite single-page app for THE B9 LOUNGE. It talks to the Spring Boot backend
exclusively through the Vite dev/preview proxy (`/api/v1` for REST, `/ws` for STOMP) so the browser
always uses **same-origin relative URLs** — no CORS setup, works behind preview proxies and in
production behind any reverse proxy.

## Stack

| Piece | Choice |
|---|---|
| Build | Vite 6, TypeScript 5.7 (`tsc -b && vite build`) |
| UI | Tailwind CSS 3 with custom `b9-*` theme tokens (`b9-bg`, `b9-surface`, `b9-gold`, `b9-ivory`, `b9-muted`, `b9-border`, …), lucide-react icons |
| Routing | React Router 6 (lazy-loaded pages, auth + permission guards) |
| Data | TanStack Query 5 (polling on live screens) + axios client with JWT auto-refresh |
| State | Zustand — `authStore` (persisted under `localStorage['b9_auth']`), `uiStore` (toasts) |
| Charts | Recharts (dashboard) |
| QR | `qrcode` npm package — QR images generated client-side (`toDataURL`) |

## Getting started

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173
```

The Vite dev server proxies `/api` and `/ws` to `VITE_BACKEND_URL` (default `http://127.0.0.1:8080`),
so start the backend first (`cd ../backend && ./gradlew bootRun`). The dev server binds `0.0.0.0` and
accepts any Host header (`allowedHosts: true`) so it works inside sandbox preview URLs too.

### Scripts

| Command | What it does |
|---|---|
| `npm run dev` | Vite dev server on `:5173` with HMR + `/api` and `/ws` proxy |
| `npm run build` | Type-check (`tsc -b`) and bundle to `dist/` |
| `npm run preview` | Serve the production bundle on `:4173` (also `0.0.0.0`, any host) |

### Environment

Copy `.env.example` to `.env.local` if you need to point at a different backend:

```
VITE_BACKEND_URL=http://127.0.0.1:8080
```

Only the Vite proxy (Node side) reads this — the browser code itself uses relative `/api/v1/...`
and `ws(s)://<current host>/ws` URLs.

## Signing in

Use any demo account from the backend seed — e.g. `owner / B9@Owner2025`, `manager / B9@Staff2025`,
`waiter1 / B9@Staff2025`, `kitchen1 / B9@Staff2025`, `bar1 / B9@Staff2025`, `cashier / B9@Staff2025`.
The sidebar only shows modules the signed-in role has permission for.

## Routes & pages

| Route | Page | Permission gate |
|---|---|---|
| `/login` | Login | — |
| `/` | Dashboard | `DASHBOARD_VIEW` |
| `/tables` | Floor & Tables | `FLOOR_VIEW` |
| `/orders` | Orders (list, detail drawer, `OrderBuilder` modal) | `ORDER_VIEW` or `ORDER_CREATE` |
| `/kitchen` | Kitchen Display System | `KITCHEN_VIEW` or `KITCHEN_MANAGE` |
| `/bar` | Bar Display (incl. age verification) | `BAR_VIEW` or `BAR_MANAGE` |
| `/billing` | Billing & Payments (invoices, splits, payments, refunds, discounts) | `BILLING_MANAGE` or `PAYMENT_MANAGE` |
| `/reservations` | Reservations & waitlist | `RESERVATION_VIEW` |
| `/customers` | Customers & CRM (loyalty, consent) | `CUSTOMER_VIEW` |
| `/feedback` | Guest feedback | `FEEDBACK_VIEW` |
| `/menu` | Menu (categories, items, variants, add-ons) | `MENU_VIEW` |
| `/qr-codes` | QR Codes (tokens, sessions, verification logs, poster) | `QR_MANAGE` |
| `/inventory` | Inventory, suppliers, purchase orders | `INVENTORY_VIEW` / `INVENTORY_MANAGE` / `PURCHASE_MANAGE` |
| `/staff` | Staff, roles, shifts, attendance | `USER_VIEW` / `STAFF_VIEW` / `SHIFT_MANAGE` |
| `/reports` | Reports with CSV / XLSX / PDF export | `REPORT_VIEW` or `ANALYTICS_VIEW` |
| `/cash-register` | Cash register & expenses | `CASH_REGISTER_MANAGE` or `EXPENSE_MANAGE` |
| `/audit` | Audit trail & login history | `AUDIT_VIEW` |
| `/order` (guest, no login) | QR guest ordering — `?t=<tokenId>` | public |
| `*` | NotFound | — |

### Guest QR ordering (`/order?t=<tokenId>`)

1. **Scan** — reads `tokenId` from the query string and calls `GET /qr/scan/{tokenId}` for a 30-second
   proof bundle (auto-refreshed).
2. **Verify** — browser geolocation is compared to the venue geofence; if location is denied or
   unavailable the guest can enter the **staff code** issued from the staff QR Codes screen (or provide
   a trusted Wi-Fi SSID when enabled). Coordinates are persisted with the stored session
   (`localStorage['b9_guest_session']`) and sent again with every `/qr/order` call as presence proof.
3. **Order** — browse the live menu (`GET /qr/menu`), customise variants/add-ons, place orders
   (`POST /qr/order`) and add more items to the open order; poll order status; request the bill.
4. Sessions expire after the configured TTL (default 120 min); re-scanning on the same device reuses
   and rotates the session token.

## Project layout

```
src/
├── main.tsx              React root (QueryClient, Router, Toaster)
├── App.tsx               Route table with lazy imports + RequireAuth permission guard
├── index.css             Tailwind layers + b9 design-system component classes
├── lib/
│   ├── api.ts            axios instance, JWT injector + single-flight refresh, ApiError,
│   │                     apiGet/apiPost/apiPut/apiPatch/apiDelete/downloadFile, StompClient,
│   │                     getDeviceFingerprint
│   └── format.ts         money, num, fmtDate/fmtDateTime/fmtTime, todayISO, dateISO, smartLabel
├── types/index.ts        TypeScript mirrors of backend DTOs
├── stores/
│   ├── authStore.ts      persisted {accessToken, refreshToken, user, permissions} + hasPermission/hasAny
│   └── uiStore.ts        toast queue
├── components/
│   ├── AppLayout.tsx     sidebar groups (filtered by permission), topbar, notifications drawer, PageHeader
│   ├── OrderBuilder.tsx  menu search + cart + variants/add-ons → POST /orders or /orders/{id}/items
│   ├── ui.tsx            Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, StatCard,
│   │                     Tabs, Textarea, Toggle
│   └── Toaster.tsx
└── pages/                one file per route listed above
```

### API client behaviour

* Base URL `/api/v1`; every request carries `Authorization: Bearer <accessToken>` and
  `X-Device-Fingerprint`.
* On `401` it performs a single-flight `POST /auth/refresh` with the rotating refresh token, stores the
  new session and retries once; if refresh fails the session is cleared and the app redirects to `/login`.
* Backend `{ success, message, data, errorCode }` envelopes are unwrapped to plain `data`; errors are
  thrown as `ApiError(message, code, status)` and shown via toasts (`getErrorMessage`).
* `downloadFile(url, params, fallbackName)` fetches binary exports as a blob and triggers a browser
  download (used by Reports → CSV/XLSX/PDF).
* `StompClient` connects to `ws(s)://<window.location.host>/ws` with raw STOMP frames, re-subscribes
  on reconnect and falls back silently to React Query polling if WebSockets are unavailable.

### Design system notes

* Theme tokens live in `tailwind.config.js` (`b9-gold` accent, `b9-goldSoft`, `b9-bg`, `b9-surface`,
  `b9-surface2`, `b9-border`, `b9-ivory`, `b9-muted`, `b9-success`, `b9-warning`, `b9-error`, …) and
  reusable component classes (`.b9-card`, `.b9-table`, `.b9-eyebrow`, `.b9-btn`, …) in `src/index.css`.
* Fonts: `Cormorant Garamond` (display) and `Inter` (UI) are loaded from Google Fonts in `index.html`
  with graceful system-font fallbacks — the app is fully functional offline/blocked-CDN.
* The QR `favicon.svg` lives in `public/`.

## Build & deploy

```bash
npm run build      # outputs dist/
npm run preview    # local preview on :4173
```

For production, serve `dist/` from any static host / Nginx and reverse-proxy `/api` and `/ws` to the
Spring Boot backend on the same origin (the same paths the Vite proxy uses in development).
