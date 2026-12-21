# THE B9 LOUNGE — Premium Hospitality Management System

A complete restaurant / lounge management platform for **THE B9 LOUNGE**, Koregaon Park, Pune.
It covers the whole service lifecycle — floor plan & table sessions, QR-based guest ordering,
waiter-assisted & bar orders, kitchen/bar displays, GST billing with splits & refunds, cash register
and expenses, reservations & waitlist, CRM with loyalty, inventory & purchase orders, staff/roles/shifts,
reports/exports, audit trail and settings.

| Layer | Stack |
|---|---|
| **Backend** | Java 21 · Spring Boot 3.3.4 · Spring Security (JWT) · Spring Data JPA/Hibernate · Flyway · H2 (dev) / MySQL 8+ (prod) · WebSocket/STOMP · springdoc OpenAPI · Apache POI |
| **Frontend** | React 18 · TypeScript 5.7 · Vite 6 · Tailwind CSS 3 (custom `b9-*` theme) · TanStack Query 5 · Zustand · React Router 6 · Recharts · lucide-react · `qrcode` |

```
.
├── backend/                    Spring Boot API (port 8080)
│   ├── src/main/java/com/b9lounge/
│   │   ├── common/             ApiResponse envelope, PageResponse, ApiException, global handler
│   │   ├── config/             WebSocket, OpenAPI, Jackson, scheduling, demo seeder
│   │   ├── controller/         Auth, Floor, Order, Menu, Billing, Reservation, CRM, Inventory, Staff, Settings, Reports, QR
│   │   ├── entity/ + repository/   63 JPA entities & repositories
│   │   ├── security/           JWT issue/validate, current-user resolver, rate limiting, permission constants
│   │   └── service/            Order, QrVerification, QrToken, Billing, Reservation, Report, PdfWriter, Money…
│   └── src/main/resources/
│       ├── application.yml / -dev.yml / -prod.yml
│       └── db/migration/       V1__initial_schema.sql, V2__seed_roles_permissions_and_demo_data.sql
├── frontend/                   React SPA (port 5173)
│   └── src/
│       ├── pages/              18 pages — Login, Dashboard, Floor & Tables, Orders, Order Scan (guest QR), Kitchen,
│       │                       Bar, Billing, Reservations, Customers, Feedback, Menu, Inventory, Staff, Reports,
│       │                       QR Codes, Cash Register, Audit, NotFound
│       ├── components/         AppLayout shell, OrderBuilder, UI kit, Toaster
│       ├── stores/             authStore (persisted JWT session), uiStore (toasts)
│       ├── lib/                api client (JWT refresh, STOMP client), formatters
│       └── types/              shared API types
├── .env.example                every backend/frontend env var with safe dev defaults
└── .gitignore
```

---

## Quick start

Prerequisites: **Java 21**, **Node 20+** (npm), and Gradle (the wrapper is bundled; an offline/local
repo works too — see `backend/README.md`).

### 1. Backend (API on `:8080`)

```bash
cd backend
./gradlew bootRun
# or build a jar:
./gradlew bootJar
java -jar build/libs/b9-lounge-backend.jar --server.address=0.0.0.0 --server.port=8080
```

The `dev` profile boots with a **file-based H2 database** (`backend/data/b9lounge`, MySQL compatibility
mode) and **Flyway** auto-migrates the schema and demo seed data — no external DB required.

### 2. Frontend (SPA on `:5173`)

```bash
cd frontend
npm install
npm run dev          # http://localhost:5173  (Vite proxies /api and /ws → 127.0.0.1:8080)
```

The browser only ever calls the Vite origin; `vite.config.ts` proxies `/api` and `/ws` to the backend
(`VITE_BACKEND_URL`, default `http://127.0.0.1:8080`). That keeps previews, sandboxes and production
same-origin with no CORS surprises.

### 3. Sign in

| Username | Password | Role |
|---|---|---|
| `owner` | `B9@Owner2025` | Owner (full access) |
| `superadmin` | `B9@Admin2025` | Super Admin |
| `manager` / `rmanager` | `B9@Staff2025` | General Manager / Restaurant Manager |
| `reception` | `B9@Staff2025` | Receptionist |
| `cashier` | `B9@Staff2025` | Cashier |
| `waiter1` / `waiter2` | `B9@Staff2025` | Waiter |
| `kitchen1` | `B9@Staff2025` | Kitchen Staff |
| `bar1` | `B9@Staff2025` | Bar Staff |
| `inventory` | `B9@Staff2025` | Inventory Manager |
| `accountant` | `B9@Staff2025` | Accountant |

> Demo credentials are created by Flyway seed `V2`. Change them (and `JWT_SECRET`, `QR_SIGNING_SECRET`)
> before any real deployment.

### 4. Guest QR ordering (no staff login)

1. As owner/manager open **QR Codes** → pick a table → **Show QR / Poster**.
2. The QR points at `http://<host>/order?t=<tokenId>` (e.g. `?t=B9T-B01-V1`).
3. Open that URL (phone or same machine). The guest flow asks for **indoor verification**:
   GPS geofence around the venue (`QR_LATITUDE/LONGITUDE/RADIUS_METERS`), or a **6-digit staff code**
   issued from the QR Codes screen, or a trusted Wi-Fi SSID when enabled.
4. Once verified, the guest browses the live menu, places orders, tracks kitchen/bar status and can
   request the bill. Every scan/verify attempt is recorded under **QR Codes → Verification logs**.

In sandbox/preview environments geolocation is usually unavailable — use **"Verify with staff code"**
(the owner can generate a table code from QR Codes → table → *Staff code*).

---

## Feature tour

| Area | What it does |
|---|---|
| **Dashboard** | Role-aware KPIs (gross/paid/net sales, avg ticket, discounts, taxes, refunds, expenses, gross-profit estimate), payment mix, sales trend, best sellers, station split, live operations, inventory & CRM counters, QR security stats. |
| **Floor & Tables** | Floors → sections → tables with live occupancy, open orders, active QR session, today's reservations; table CRUD, layout positions, merge/unmerge. |
| **Orders** | Create waiter-assisted / walk-in / bar / manager orders with a searchable menu builder (variants, add-ons, notes), accept, status transitions, item-level quantity/status/complimentary, cancel, transfer, merge, split, request bill, discount codes & manual discounts. |
| **Kitchen / Bar displays** | Live ticket boards per station with item-level start/ready/complete, priority, age timers, age-verification for alcohol on the bar screen; auto-refresh via polling + STOMP `/topic/kitchen`, `/topic/bar`. |
| **Billing & Payments** | Generate GST invoice from an order, view invoice detail (items, payments, tax breakup), split by **GUEST / ITEM / AMOUNT**, record payments (cash/UPI/card/etc.), verify pending online payments, refunds workflow, discount code manager. |
| **QR Codes** | Table QR token registry (generate/rotate/revoke/status), printable poster, live table sessions (close with reason), verification logs, staff-code issue. |
| **Reservations** | Booking create/assign table/status/deposit, day & calendar views, availability slot lookup, waitlist with estimated wait, seat/status actions. |
| **Customers & CRM** | Guest profiles, visit history, recent orders, loyalty account & tier, points redeem, marketing consent (marketing/WhatsApp/email/SMS), feedback responses. |
| **Feedback** | Ratings & complaints with filters, status workflow (open/in-review/resolved/dismissed), internal notes. |
| **Menu** | Categories (food/bar, station, alcoholic flag), items with price, tax category, food type, allergens, recommendation flags, variants, add-on links, availability toggle, add-on manager. |
| **Inventory & Suppliers** | Stock items with reorder levels, adjustments (wastage / in / out), movement ledger, suppliers, purchase orders with approval status. |
| **Staff & Shifts** | Users (create, reset password, lock/unlock, activate), roles & permission matrix, shift scheduling with assignments, check-in/check-out and attendance register. |
| **Cash Register & Expenses** | Open/close register with float & variance, cash in/out movements, approval, daily expenses by category. |
| **Reports** | Sales, item, tax, payment, inventory, expense & customer reports with date range; export to **CSV, XLSX, PDF**. |
| **Audit & Logins** | Immutable action trail (who/what/when/IP) and login attempt history with success/failure reasons. |
| **Settings** | Restaurant profile, business/invoice/GST fields, QR rules (geofence, Wi-Fi, staff code, session TTL), loyalty/operations and tax categories. |

---

## Architecture notes

### API envelope & conventions

Every response is wrapped:

```json
{ "success": true, "message": "OK", "data": { … }, "errorCode": null, "timestamp": "2026-12-21T11:20:00Z" }
```

Paged lists return `{ content, page, size, totalElements, totalPages, first, last }`.
All endpoints are under `/api/v1`. Errors carry an `errorCode` (e.g. `VALIDATION_ERROR`,
`SESSION_EXPIRED`, `LOCATION_REQUIRED`, `ALREADY_SPLIT`) and a human-readable `message`.

### Auth

* JWT **access token** (30 min) + **rotating refresh token** (7 days, SHA-256 hashed in DB).
* 5 failed logins lock the account; `POST /users/{id}/unlock` clears it.
* Login returns `{ accessToken, refreshToken, expiresInSeconds, user, permissions[] }`; the frontend
  persists this in `localStorage['b9_auth']` and silently refreshes on 401.
* Authorisation is permission-based (`PERM_*` authority constants). Owners/Super Admins hold all
  permissions. The frontend mirrors checks with `hasPermission('CODE')`.

### QR security model

* Each table has an opaque **token id** (e.g. `B9T-B01-V1`) — no DB ids in the QR.
* `GET /qr/scan/{tokenId}` returns a **30-second proof bundle** (`window`, HMAC proof) plus venue config
  (ordering enabled, table label, whether location/Wi-Fi/staff code are required).
* `POST /qr/verify` checks proof freshness, geofence / Wi-Fi / staff code / device fingerprint and
  opens (or reuses) a **table session** tied to the device; a device that re-verifies reuses its session
  and receives a rotated session token.
* Orders (`POST /qr/order`) require a valid session token **and** presence proof (coordinates or
  staff code inside the session window).
* Admin endpoints: `/admin/qr-codes*`, `/admin/tables/{id}/staff-code`, `/admin/table-sessions*`,
  `/admin/qr-verification-logs`.

### Realtime

STOMP over native WebSocket at `/ws` (proxied by Vite). Topics: `/topic/notifications`,
`/topic/notifications/{role}`, `/topic/notifications/user/{userId}`, `/topic/kitchen`, `/topic/bar`,
`/topic/tables`, `/topic/session/{sessionRef}`. Screens also poll with TanStack Query so the UI stays
fresh even if the socket is unavailable.

### Money & tax

All monetary values use `BigDecimal` with 2-dp rounding. Line tax is computed from the item's tax
category (`GST_FOOD_5`, `GST_ALCOHOL_5`, `GST_LUXURY_18`, `GST_SERVICE_18`, `GST_EXEMPT_0`), split into
CGST/SGST, with optional service charge and round-off. Invoices, splits, payments and refunds are
persisted and linked back to orders.

### Database & migrations

* **Flyway** owns the schema: `V1__initial_schema.sql` (tables, indexes, constraints) and
  `V2__seed_roles_permissions_and_demo_data.sql` (roles, 49 permissions, users, floors/sections/tables,
  menu with 32 items, taxes, settings, sample customers/loyalty, demo QR codes).
* **Dev**: H2 file DB (`MODE=MySQL`) — zero setup.
* **Prod**: MySQL 8+ via `SPRING_PROFILES_ACTIVE=prod` (`application-prod.yml`).

### Testing

```bash
cd backend
./gradlew test
```

Three test classes (28 tests) run against an in-memory H2 database:

* `ContextSmokeTest` — application context + seed sanity.
* `QrSecurityFlowTest` (7) — QR token proof, expiry, geofence/staff-code verification, session reuse/rotation, order gating.
* `EndToEndWorkflowTest` (20) — login → floor → order → kitchen/bar → discount → invoice → split → payment → refund → reservation → CRM → inventory → PO → reports → settings → audit.

---

## Configuration

All environment variables are documented in [`.env.example`](.env.example). The most important:

| Variable | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev` (H2) or `prod` (MySQL) |
| `SERVER_PORT` | `8080` | Backend port |
| `ALLOWED_ORIGINS` | localhost origins | CORS + WebSocket origin patterns (comma-separated) |
| `JWT_SECRET` | dev value | Base64 256-bit+ JWT signing key — **change in prod** |
| `QR_SIGNING_SECRET` | dev value | Base64 HMAC secret for QR proofs — **change in prod** |
| `QR_GEOFENCE_ENABLED/LATITUDE/LONGITUDE/RADIUS_METERS` | on, Pune venue coords, 120 m | Indoor verification geofence |
| `QR_PIN_FALLBACK` | `true` | Allow staff-code verification |
| `RATE_LIMIT_ENABLED` / `RATE_LIMIT_AUTH|QR|API` | on, 20/30/300 per min | Per-IP rate limits |
| `VITE_BACKEND_URL` (frontend) | `http://127.0.0.1:8080` | Vite proxy target |

Production checklist: set `SPRING_PROFILES_ACTIVE=prod` + `MYSQL_*`, rotate `JWT_SECRET` and
`QR_SIGNING_SECRET`, set `ALLOWED_ORIGINS` and `FRONTEND_URL` to your real domain, disable
`PAYMENT_ALLOW_SIMULATED`, configure `MAIL_*`, and change every demo password.

---

## API documentation

With the backend running:

* Swagger UI — <http://localhost:8080/swagger-ui.html>
* OpenAPI JSON — <http://localhost:8080/v3/api-docs>
* Health — <http://localhost:8080/actuator/health>

---

## Known limitations / design notes

* QR images are generated **client-side** with the `qrcode` npm package (no server-side QR library).
* PDF report exports use a small built-in `PdfWriter` (no external PDF dependency); Excel uses Apache POI.
* Payment gateway integration ships as a `MANUAL` provider plus a verified/simulated webhook flow;
  plug in a real provider (e.g. Razorpay) by configuring `PAYMENT_PROVIDER` and the `RAZORPAY_*` keys.
* Maps/reverse-geocoding are not used — GPS is compared against a configured venue geofence only.
