# THE B9 LOUNGE — Backend

Spring Boot 3.3.4 / Java 21 REST API + WebSocket server for THE B9 LOUNGE hospitality platform.
Serves everything under `/api/v1` (plus STOMP `/ws`, Swagger UI and Actuator).

## Requirements

* **JDK 21** (or a JRE 21 + a `javac`/ECJ compiler when running without a full JDK — see *Offline builds*).
* Gradle 8.7 (use the bundled wrapper `./gradlew`, or any local Gradle 8.x).
* Nothing else for local dev: the `dev` profile uses an embedded **H2 file database** with Flyway
  migrations. Production uses **MySQL 8+**.

## Run

```bash
cd backend

# Option A — run straight from source (dev profile by default)
./gradlew bootRun

# Option B — build the executable jar and run it
./gradlew bootJar
java -jar build/libs/b9-lounge-backend.jar --server.address=0.0.0.0 --server.port=8080
```

On first start Flyway creates the schema and seeds demo data (roles, 49 permissions, users, floors,
tables, menu, settings, sample customers). Data persists in `backend/data/b9lounge.mv.db` — delete the
`data/` folder to reset to a clean seed.

Useful URLs once running:

| URL | What |
|---|---|
| `http://localhost:8080/actuator/health` | Health check |
| `http://localhost:8080/swagger-ui.html` | Swagger UI |
| `http://localhost:8080/v3/api-docs` | OpenAPI 3 JSON |
| `ws://localhost:8080/ws` | STOMP WebSocket endpoint |

## Test

```bash
./gradlew test
```

Tests run against an in-memory H2 database (`src/test/resources/application-test.yml`, MySQL mode) and
exercise the real HTTP stack through MockMvc:

* `ContextSmokeTest` — context load + seed sanity.
* `QrSecurityFlowTest` (7 tests) — QR proof bundle, expiry, geofence/staff-code verification, session binding, device reuse rotation, order gating.
* `EndToEndWorkflowTest` (20 tests) — full lifecycle: login → floor → order → kitchen/bar → discounts → invoice → split → payment → refund → reservation → CRM/loyalty → inventory/PO → reports → settings → audit.

## Configuration

Everything is driven by environment variables with safe dev defaults — see the repo-root
[`.env.example`](../.env.example). Key properties (in `src/main/resources/application.yml`):

| Property (env var) | Default | Notes |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev` = H2 file DB, `prod` = MySQL 8+, `test` = in-memory H2 |
| `SERVER_PORT` | `8080` | |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | H2 file | Override for any external DB |
| `ALLOWED_ORIGINS` | localhost:5173/4173, 127.0.0.1, `https://*.e2b.app` | CORS + WebSocket origin **patterns** (comma-separated) |
| `JWT_SECRET` | dev base64 secret | **Must change in production** |
| `JWT_ACCESS_MINUTES` / `JWT_REFRESH_DAYS` | 30 / 7 | |
| `QR_SIGNING_SECRET` | dev base64 secret | HMAC key for QR proof bundles — **change in production** |
| `QR_TOKEN_TTL_SECONDS` | 1800 | QR code lifetime |
| `QR_SESSION_TTL_MINUTES` | 120 | Guest table-session lifetime |
| `QR_GEOFENCE_ENABLED` / `QR_LATITUDE` / `QR_LONGITUDE` / `QR_RADIUS_METERS` | `true`, 18.5362, 73.8939, 120 | Venue geofence for indoor verification |
| `QR_WIFI_ENABLED` / `QR_TRUSTED_SSIDS` | `false`, B9-Lounge-Guest, B9-Lounge-Staff | Optional Wi-Fi SSID proof |
| `QR_PIN_FALLBACK` | `true` | Allow 6-digit staff code |
| `PAYMENT_PROVIDER` | `MANUAL` | `MANUAL` or gateway (Razorpay keys) |
| `PAYMENT_ALLOW_SIMULATED` | `true` | Simulated gateway webhooks (dev only) |
| `RATE_LIMIT_ENABLED`, `RATE_LIMIT_AUTH`/`QR`/`API` | true, 20/30/300 per min | In-memory per-IP limiter |
| `MAIL_*` | localhost, auth off | Password-reset mail (no-op when disabled) |
| `APPLY_DEMO` | `true` | Re-apply missing demo seed on startup |

### Production profile (MySQL)

```bash
export SPRING_PROFILES_ACTIVE=prod
export MYSQL_HOST=localhost MYSQL_PORT=3306 MYSQL_DATABASE=b9lounge
export MYSQL_USER=b9lounge MYSQL_PASSWORD=…
export DB_POOL_SIZE=20
java -jar build/libs/b9-lounge-backend.jar
```

`application-prod.yml` connects with `mysql-connector-j` and `ddl-auto: validate` (Flyway owns the
schema). MySQL database prerequisites: `CREATE DATABASE b9lounge CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`

## Offline / sandbox builds

The build supports an offline/local Maven mirror and a separate compiler executable, which is how it
is built in restricted sandboxes:

```bash
./gradlew --offline --no-daemon \
  -Pb9LocalRepo=/path/to/maven/repo \
  -Pb9JavacExecutable=/path/to/javac-or-shim \
  test bootJar
```

* `b9LocalRepo` prepends a local Maven repository (plain `group/artifact/version` layout) to the
  plugin and dependency repositories.
* `b9JavacExecutable` (or env `B9_JAVAC_EXECUTABLE`) forks `JavaCompile` to that compiler. On a normal
  JDK 21 machine neither property is needed. Note: `-parameters` is always passed to the compiler
  (Spring 6.1+ needs parameter names for `@RequestParam`/`@PathVariable`).

## Source layout

```
src/main/java/com/b9lounge/
├── TheB9LoungeApplication.java
├── common/         ApiResponse<T>, PageResponse<T>, ApiException, GlobalExceptionHandler, Money helpers
├── config/         WebSocketConfig (STOMP broker → /ws), OpenApiConfig, DataSeeder, JacksonConfig
├── controller/     12 controllers, all mapped under /api/v1
│   ├── AuthController            login/refresh/logout/me/change-password/forgot/reset, login history
│   ├── FloorController           floors, sections, tables (PUT update), floor-plan, merge/unmerge
│   ├── OrderController           staff orders, items, kitchen/bar tickets, customer QR orders
│   ├── MenuController            categories, items, variants, add-ons, availability, public /qr/menu
│   ├── BillingController         invoices, splits, payments, refunds, discounts, cash register, expenses
│   ├── ReservationController     reservations, calendar, availability, deposits, waitlist
│   ├── CrmController             customers, consent, loyalty, feedback, public feedback
│   ├── InventoryController       items, adjust, movements, suppliers, purchase orders, GRN
│   ├── StaffController           users, roles, permissions, staff profiles, shifts, attendance
│   ├── SettingsController        settings, public config, tax categories
│   ├── ReportsController         sales/items/tax/payments/inventory/expenses/customers + exports
│   └── QrController              guest /qr/scan|verify|session|order and /admin/qr-codes|sessions|logs
├── entity/         63 JPA entities (explicit field initializers so Flyway defaults match Hibernate)
├── repository/     63 Spring Data repositories
├── security/       SecurityConfig (JWT stateless, public allow-list incl. /ws), JwtService,
│                   JwtAuthenticationFilter, RateLimitFilter, CurrentUser, Perms, AuthService
└── service/        OrderService, QrTokenService, QrVerificationService, BillingService, ReservationService,
                    ReportService, PdfWriter, NotificationService, Money, …
```

### Response envelope

```json
{
  "success": true,
  "message": "Order placed successfully",
  "data": { … },
  "errorCode": null,
  "timestamp": "2026-12-21T11:21:07.000Z"
}
```

* Paged endpoints: `data = { content: [...], page, size, totalElements, totalPages, first, last }`.
* Errors: `success=false`, HTTP status mapped from `ApiException` (400/401/403/404/409/422/429/500),
  with `errorCode` (e.g. `VALIDATION_ERROR`, `LOCATION_REQUIRED`, `SESSION_EXPIRED`, `ALREADY_SPLIT`,
  `MIN_POINTS`, `INVALID_ORDER_TYPE`) and a human-readable `message`.

### Security model

* **Stateless JWT** (`Authorization: Bearer …`). Access token 30 min, refresh token rotates and is
  stored as SHA-256 hash. Five failed logins lock the account.
* **Permission authorities**: each endpoint is annotated `@PreAuthorize("hasAuthority('PERM_X')")`.
  `OWNER` and `SUPER_ADMIN` roles hold all 49 permissions. Permission codes used by the API:
  `DASHBOARD_VIEW`, `FLOOR_VIEW/MANAGE`, `ORDER_VIEW/CREATE/MANAGE/CANCEL`, `KITCHEN_VIEW/MANAGE`,
  `BAR_VIEW/MANAGE/AGE_VERIFY`, `MENU_VIEW/MANAGE`, `BILLING_MANAGE`, `PAYMENT_MANAGE`,
  `DISCOUNT_APPLY`, `REFUND_MANAGE`, `CASH_REGISTER_MANAGE`, `EXPENSE_MANAGE`,
  `RESERVATION_VIEW/CREATE/MANAGE`, `CUSTOMER_VIEW/MANAGE`, `FEEDBACK_VIEW/MANAGE`,
  `LOYALTY_MANAGE`, `INVENTORY_VIEW/MANAGE`, `PURCHASE_MANAGE`, `SUPPLIER_VIEW/MANAGE`,
  `USER_VIEW/MANAGE`, `ROLE_MANAGE`, `STAFF_VIEW/MANAGE`, `SHIFT_MANAGE`, `QR_MANAGE`,
  `TABLE_SESSION_MANAGE`, `REPORT_VIEW`, `ANALYTICS_VIEW`, `SETTINGS_VIEW/MANAGE`,
  `AUDIT_VIEW`, `NOTIFICATION_VIEW`, `ORDER_COMP_APPROVE`, `POS_ACCESS`.
* **Public endpoints** (no JWT): `POST /auth/login|refresh|forgot-password|reset-password`,
  `POST /qr/verify`, `POST /qr/verify-pin`, `POST /qr/order/**`, `GET /qr/scan/**`,
  `GET /qr/menu/**`, `GET /qr/session/**`, `GET /public/**`, `POST /public/feedback`,
  `POST /payments/webhook/**`, and the STOMP handshake at `/ws`.
* **Rate limiting**: in-memory sliding window per client IP — 20/min on auth, 30/min on QR, 300/min
  on the rest (configurable, disable for load tests via `RATE_LIMIT_ENABLED=false`).

### QR ordering security flow

1. `GET /api/v1/qr/scan/{tokenId}` → `{ tokenId, window, proof, expiresAtEpochSeconds,
   orderingEnabled, restaurantName, tableLabel, requiresLocation, requiresWifi, allowStaffCode,
   sessionMinutes }`. `proof = base64url(HMAC-SHA256(qrSecret, tokenId + ":" + window))`, window
   changes every 30 s, previous window still accepted for clock skew.
2. `POST /api/v1/qr/verify` `{ tokenId, window, proof, latitude?, longitude?, wifiSsid?,
   staffCode?, deviceFingerprint }` → opens a `TableSession` bound to the device fingerprint and returns
   `{ sessionRef, tableId, tableNumber, tableName, expiresAt, verificationMethod, reused, sessionToken }`.
   Re-verifying from the same device reuses the session and returns a **rotated** session token.
3. `POST /api/v1/qr/order` `{ sessionToken, items[], guestCount, specialInstructions, clientRequestId,
   latitude?, longitude?, deviceFingerprint }` — requires a valid session **and** presence proof
   (coordinates inside the geofence, valid staff code, or trusted Wi-Fi) recorded on the session.
4. Every scan/verify attempt lands in `qr_verification_logs` (`/admin/qr-verification-logs`).

### WebSocket topics

STOMP endpoint `/ws` (no SockJS), simple broker on `/topic`, app prefix `/app`:

`/topic/notifications`, `/topic/notifications/{role}`, `/topic/notifications/user/{userId}`,
`/topic/kitchen`, `/topic/bar`, `/topic/tables`, `/topic/session/{sessionRef}`.

### Money calculations

`BigDecimal` throughout, 2-decimal HALF_UP. Each menu item maps to a tax category
(`GST_FOOD_5`, `GST_ALCOHOL_5`, `GST_LUXURY_18`, `GST_SERVICE_18`, `GST_EXEMPT_0`). Order/invoice totals
carry `subtotal`, `discountTotal`, `taxableAmount`, `cgstTotal`, `sgstTotal`, `serviceCharge`,
`roundOff`, `totalAmount`, `paidAmount`, `balanceDue`. Splits persist as child invoices
(`splitType` = `GUEST | ITEM | AMOUNT`).

## Seed data

Flyway `V2__seed_roles_permissions_and_demo_data.sql` creates:

* 11 roles (Super Admin, Owner, General Manager, Restaurant Manager, Receptionist, Cashier, Waiter,
  Kitchen Staff, Bar Staff, Inventory Manager, Accountant) with 49 permissions mapped per role.
* Demo users — `owner / B9@Owner2025`, `superadmin / B9@Admin2025`, and
  `manager`, `rmanager`, `reception`, `cashier`, `waiter1`, `waiter2`, `kitchen1`, `bar1`, `inventory`,
  `accountant` all with `B9@Staff2025`.
* 2 floors, 5 sections, 18 tables (dining, bar seats, VIP, private), QR codes for bar/table tokens
  (e.g. `B9T-B01-V1`), 32 menu items across 8 categories with variants and add-ons.
* 5 tax categories, 4 discount codes, ~50 restaurant settings (`restaurant.*`, `business.*`, `qr.*`,
  `loyalty.*`, `notification.*`, `alcohol.legal_drinking_age = 21`), 6 sample customers with loyalty
  accounts, suppliers and starting inventory.

## Troubleshooting

* **409 `DATA_CONFLICT` with a blank message** — usually a NOT NULL column without a Java initializer
  (the entity classes set explicit defaults; keep them when adding fields). Check the server log for
  the underlying `NULL not allowed` / `SQL Error`.
* **Spring binding error on `@RequestParam`/`@PathVariable`** — the compiler must receive `-parameters`
  (already configured in `build.gradle`; keep it when swapping in a shim compiler).
* **401 on the WebSocket handshake** — `/ws` must stay in the permit-all list in `SecurityConfig`, and
  the browser origin must match `ALLOWED_ORIGINS` patterns.
* **QR verify says "outside THE B9 LOUNGE"** — adjust `QR_LATITUDE`/`QR_LONGITUDE`/`QR_RADIUS_METERS`
  to your venue, use a staff code, or disable the geofence in dev (`QR_GEOFENCE_ENABLED=false`).
