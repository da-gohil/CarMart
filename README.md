# CarMart

CarMart is a website for a single used-car retailer. Shoppers browse and filter the inventory, compare cars, estimate a monthly payment and send an inquiry. Sales agents work those inquiries through to a sale and track their commission. Admins moderate listings, manage users and see inventory stats.

Built for INFO 6250 (Web Development Tools and Methods). The browse → filter → detail flow follows the information architecture of a real pre-owned car dealer site; see [docs/REFERENCE_ANALYSIS.md](docs/REFERENCE_ANALYSIS.md). All branding, copy, data and photos here are original or generated.

| Browse with faceted filters | Listing detail |
|---|---|
| ![Browse page](docs/screenshots/browse.png) | ![Detail page](docs/screenshots/detail.png) |

## Quick start

You need Docker with Compose v2.

```bash
cp .env.example .env && docker compose up --build
```

Once every container reports healthy (a few minutes on the first build):

| What | URL |
|---|---|
| Website | http://localhost:8081 |
| API docs (Swagger UI) | http://localhost:8081/api/docs/ui |
| Email inbox (Mailpit) | http://localhost:8025 |

The first start seeds 48 demo listings with generated photos, plus these accounts. All of them use the password `DEMO_PASSWORD` from `.env` (`Demo!2345` in `.env.example`):

| Email | Role |
|---|---|
| `customer@carmart.local` | Customer |
| `agent@carmart.local` | Sales agent (2% commission) |
| `agent2@carmart.local` | Sales agent (2.5% commission) |
| `admin@carmart.local` | Admin |

Seeding is idempotent: users are keyed by email and listings by VIN. To start over from empty, run `docker compose down -v`.

## Features

**Guests and customers**
- Browse with full-text search, which tolerates typos ("zephir" finds "Zephyr").
- Faceted filters: make, model, body type, fuel, transmission, drivetrain and condition, each with live counts. Also ranges for price, year and mileage, and a state filter.
- Six sort orders and numbered pages.
- Every filter, the sort and the page number live in the URL, so searches can be shared and the Back button works.
- Detail page: gallery (keyboard-operable), key specs, features, description, similar cars and a monthly payment calculator.
- Compare up to 3 cars side by side.
- Send an inquiry, with or without an account. The customer gets a confirmation email and staff get a notification email.
- With an account: **Dream list** (favorites), **saved searches**, and **my inquiries**, showing agent replies.

**Sales agents**
- A shared inquiry queue: claim an inquiry, reply (the customer is emailed), mark it contacted or closed.
- Mark an inquiry **sold** at a final price. This records the sale with the agent's commission rate, marks the car SOLD, removes it from search and closes the other open inquiries on that car.
- **My sales**, with revenue and commission totals.
- Create and edit listings and upload photos. An agent's listing and edits go to moderation before they are public.

**Admins**
- Moderation queue: approve a listing (checked against the version you reviewed), reject it with a reason, remove it, or mark it reserved or available.
- Users: change roles, set an agent's commission rate, disable an account. A disabled account's sessions are revoked immediately.
- See and reassign every inquiry.
- Inventory stats: counts by status, make and body type; sales and revenue; commission per agent; average days to sell.

## Architecture

```mermaid
flowchart LR
  B[Browser<br/>Angular SPA] -->|HTTP| N[nginx<br/>SPA + reverse proxy]
  N -->|/api/*| A[Spring Boot API<br/>Java 21]
  N -->|/media/* read-only| S3[(SeaweedFS<br/>S3 photos bucket)]
  A -->|JPA + Flyway| P[(PostgreSQL<br/>source of truth)]
  A -->|index + query| E[(Elasticsearch<br/>listings index)]
  A -->|sessions, cache,<br/>rate limits| R[(Redis)]
  A -->|S3 API| S3
  A -->|SMTP| M[Mailpit]
```

- **PostgreSQL** is the source of truth. Every change to a listing writes a row to a `search_outbox` table in the same transaction. A scheduled indexer drains that table into **Elasticsearch** (using `FOR UPDATE SKIP LOCKED`), which serves browse, search and facets. If Elasticsearch is down, updates wait in the outbox instead of being lost. Search is eventually consistent; changes appear about a second after commit.
- **Redis** holds the login sessions (Spring Session; the cookie is HttpOnly with CSRF protection), the cached listing detail pages (evicted on every write) and the per-IP rate limits for login, register and inquiries. Cache and rate-limit errors fail open, so a Redis outage doesn't take the site down.
- **Photos** are re-encoded on upload into a 640 px thumbnail and a 1600 px gallery image, then stored in an S3 bucket that nginx serves read-only at `/media/`.
- **Emails** are sent asynchronously after commit, so a mail failure never fails a request.

The full design is in [docs/DESIGN.md](docs/DESIGN.md): data model, API outline, indexing, caching and security, plus the alternatives considered.

## Tech stack and why

| Layer | Choice | Why |
|---|---|---|
| API | Java 21, Spring Boot 3.5, **Maven** | Required stack. Maven: declarative, the Spring Initializr default, and simple to cache in CI; the build needs no custom logic. |
| Web | Angular 22: standalone components, signals, strict TypeScript, lazy routes | Required stack. |
| Database | PostgreSQL 17 + Flyway | Relational data with constraints, and versioned migrations. |
| Search | Elasticsearch 8.18 | Relevance, fuzzy matching and facet counts. Spring Boot auto-configures its client, and Testcontainers supports it. |
| Cache, sessions, limits | Redis 7 | One store for three short-lived kinds of data. Sessions can be revoked, unlike JWTs. |
| Object storage | SeaweedFS (S3 API) | MinIO images are no longer pullable as of December 2026. The app talks plain S3, so AWS S3 or any compatible store is a config change. |
| Email | SMTP → Mailpit | Free and local; no third-party account. |

## Project layout

```
backend/    Spring Boot API: one package per feature (listing, search, inquiry, sale, auth, favorite, admin, stats, media, seed)
frontend/   Angular app: pages/ per area (browse, detail, compare, account, staff, admin), shared/, core/; e2e/ for Playwright
docs/       Reference analysis, design document, screenshots
docker-compose.yml, .env.example, .github/workflows/ci.yml
```

## Tests

```bash
cd backend  && mvn verify                       # JUnit + Mockito unit tests, Testcontainers integration tests (needs Docker)
cd frontend && npx ng test --watch=false        # Angular component and unit tests (Vitest)
cd frontend && npx playwright test              # e2e against the running stack (E2E_BASE_URL, default http://localhost:8081)
```

The integration tests run against real PostgreSQL, Elasticsearch, Redis and SeaweedFS containers. They cover search and facets, auth with CSRF, the listing moderation lifecycle, photo upload, the inquiry → claim → sell → commission flow, favorites, saved searches and session revocation.

GitHub Actions runs the backend and frontend suites on every push, then starts the full stack with Docker Compose and runs the Playwright tests against it.

## Operations

- Health: `/actuator/health/readiness` (checks the database, Redis and Elasticsearch; the backend container's health check uses it). Metrics: `/actuator/prometheus` (not exposed through nginx).
- Logs are structured JSON (ECS), and every response carries an `X-Request-Id`.
- Containers are multi-stage builds and run as non-root users. Data lives in the named volumes `pgdata`, `esdata`, `redisdata` and `objdata`.

## Known limitations

- **No TLS.** nginx serves plain HTTP. In production, terminate TLS in front of it and set `COOKIE_SECURE=true`.
- **Trusted proxy only.** The rate limiter keys on the client IP that nginx forwards, so never expose the backend port directly.
- **Default secrets.** `.env.example` holds placeholder values; change all of them before any non-local use. Elasticsearch runs single-node without security, reachable only on the internal Compose network.
- **Missing account features.** There is no password reset or email verification. Guest inquiry emails go to an address nobody verified, which is why the confirmation email never repeats what the guest typed.
- **Replies are one-way.** Customers read agent replies in their account and by email, but cannot reply in-app.
- **Photos.** Uploads must be JPEG or PNG (no WebP or HEIC), and photos can't be reordered.
- **Cache staleness.** Search results lag writes by about a second. "Similar cars" suggestions are cached for 5 minutes and are not evicted on writes.
- **Saved-search cap.** The 50-saved-searches limit can be overshot by simultaneous requests (marked `shortcut:` in the code).
- **Seeding with several instances.** Starting several backend instances against an empty database at the same moment can make one instance's seeder fail on a duplicate VIN. Restarting that instance resolves it.
- **Demo data.** Vehicle data and photos are generated placeholders.

## License

MIT; see [LICENSE](LICENSE).
