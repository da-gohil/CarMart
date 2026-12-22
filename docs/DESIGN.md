# CarMart: Design

Status: agreed through a grilling session on 2026-12-21. Inputs: the course proposal (INFO 6250), [REFERENCE_ANALYSIS.md](REFERENCE_ANALYSIS.md) and the build brief.

## 1. Goals

CarMart is the website of a **single used-car retailer** in the US. It follows the reference site's browse → filter → detail → enquire flow.

| Role | Can do |
|---|---|
| **Guest** | Browse, search, filter, sort; view car details; compare up to 3 cars; use the monthly payment calculator; send an inquiry (name, email, phone, message) |
| **Customer** (registered) | Everything a guest can do, plus: save cars to a **Dream List**, save searches, see their own inquiries and the agent replies |
| **Sales agent** | Claim inquiries from a shared queue, reply (the customer is emailed), move each inquiry NEW → CONTACTED → SOLD / CLOSED; create and edit listings (these go to moderation); see their own sales and commission |
| **Admin** | Approve, reject or remove listings; create listings (published straight away); see and reassign all inquiries; manage users, roles and each agent's commission rate; see inventory stats |

Agreed decisions:
- **Market**: US: USD, miles, US states.
- **Commission**: a flat rate per agent, set by an admin (default 2%). When an agent marks an inquiry SOLD at a final price, a `sale` row records the price, the rate at that moment, and `amount = price × rate`.
- **Auth**: an HttpOnly session cookie, with the session stored in Redis (Spring Session). CSRF uses the cookie-to-header pattern that Angular supports natively.
- **Inquiries**: a shared queue that agents claim; admins can reassign. Guests can enquire, rate-limited per IP.
- **Email**: plain SMTP. In Docker it goes to **Mailpit**, a local inbox at `:8025`; no third-party service.
- **Sold cars** are hidden from search, but their detail URL still loads with a "Sold" badge. Reserved cars stay listed with a badge.
- **Listing lifecycle**: an agent's listing starts PENDING, and an admin approves it (PUBLISHED) or rejects it (REJECTED, with a reason). An admin can remove a listing (REMOVED), or mark it RESERVED or SOLD; selling through an inquiry also sets SOLD.
- **Extras in the MVP**: a monthly payment calculator (in the browser), comparing 2–3 cars, saved searches, and admin inventory stats.

## 2. Non-goals

These are out of scope, not deferred work: payments and online reservation deposits; financing applications; private sellers or multiple dealers; real-time chat (inquiry replies go by email and appear in the customer's account, but customers cannot reply in-app); WhatsApp or phone integrations; OAuth/social login; password reset; multiple showrooms; watches, plates and the other non-car verticals; i18n.

## 3. Architecture

```mermaid
flowchart LR
  B[Browser<br/>Angular SPA] -->|HTTPS| N[nginx<br/>static SPA + reverse proxy]
  N -->|/api/*| A[Spring Boot API<br/>Java 21]
  N -->|/media/*| M[(SeaweedFS S3<br/>photos bucket)]
  A -->|JPA / Flyway| P[(PostgreSQL<br/>source of truth)]
  A -->|index + query| E[(Elasticsearch<br/>listings index)]
  A -->|sessions, cache,<br/>rate limits| R[(Redis)]
  A -->|S3 API| M
  A -->|SMTP| S[Mailpit / SMTP]
  P -. outbox poller .-> A
```

- **One Spring Boot application**, layered `controller → service → repository`, with packages by feature: `listing`, `search`, `media`, `inquiry`, `sale`, `user`/`auth`, `favorite`, `admin`, `common`. A single deployable is enough for one retailer; microservices would add network failure modes for no gain.
- The **nginx** frontend container serves the built SPA and proxies `/api` and `/media`, so the browser sees one origin (no CORS in production; CORS is configured only for the `ng serve` dev origin).
- **Maven** rather than Gradle: declarative, it is the Spring Initializr default, it offers reproducible builds without a wrapper daemon, and `actions/setup-java` caches it with one line. The build has no custom logic that would benefit from Gradle's scripting.
- **Elasticsearch** rather than OpenSearch: Spring Boot auto-configures the official `ElasticsearchClient`, and Testcontainers `@ServiceConnection` supports it with no glue code. Both are free to self-host; switching later would mean replacing only the `search` package.

## 4. Data model (PostgreSQL, Flyway)

```mermaid
erDiagram
  users ||--o{ listings : "created_by"
  users ||--o{ favorites : has
  users ||--o{ saved_searches : has
  users ||--o{ inquiries : "customer (optional)"
  users ||--o{ inquiries : "assigned agent"
  listings ||--o{ listing_photos : has
  listings ||--o{ favorites : in
  listings ||--o{ inquiries : about
  inquiries ||--o{ inquiry_replies : has
  listings ||--o| sales : "sold as"
  inquiries ||--o| sales : "closed by"
  users ||--o{ sales : "agent"
```

| Table | Key columns |
|---|---|
| `users` | id, email (unique, lower-cased), password_hash (BCrypt), full_name, phone, role `CUSTOMER\|AGENT\|ADMIN`, commission_rate `numeric(5,4)` (agents), enabled, created_at |
| `listings` | id, vin (unique), make, model, trim, body_type, fuel, transmission, drivetrain, year, mileage, price (whole USD, nullable = "Call for price"), condition `USED\|CERTIFIED\|NEW`, exterior_color, interior_color, engine, horsepower, mpg_city, mpg_hwy, seats, owners, accident_free, state, city, description, features `text[]`, status `PENDING\|PUBLISHED\|RESERVED\|SOLD\|REJECTED\|REMOVED`, rejection_reason, created_by, published_at, created_at, updated_at, version |
| `listing_photos` | id, listing_id, position, thumb_key, large_key |
| `favorites` | (user_id, listing_id) PK, created_at |
| `saved_searches` | id, user_id, name, query (URL query string), created_at |
| `inquiries` | id, listing_id, customer_id (nullable), name, email, phone, message, status `NEW\|CONTACTED\|SOLD\|CLOSED`, agent_id (nullable), created_at, updated_at |
| `inquiry_replies` | id, inquiry_id, author_id, body, created_at |
| `sales` | id, listing_id (unique), inquiry_id, agent_id, sale_price, commission_rate, commission_amount, sold_at |
| `search_outbox` | id, listing_id, created_at |

Indexes: `listings(status, published_at)`, `listings(make, model)`, `listings(price)`, `listings(year)`, `listings(mileage)`; `inquiries(status, agent_id)`; `sales(agent_id, sold_at)`. Browsing reads from Elasticsearch, so the Postgres filter indexes serve the admin and agent tables and the reindex job.

## 5. API outline (`/api`, JSON, RFC 7807 errors, OpenAPI at `/api/docs`)

Every list endpoint is paginated (`page`, `size` ≤ 50) and returns `{content, page, size, totalElements, totalPages}`.

| Method & path | Who | Purpose |
|---|---|---|
| `GET /listings` | public | Search: `q, make[], model[], bodyType[], fuel[], transmission[], drivetrain[], condition[], state, priceMin/Max, yearMin/Max, mileageMax, sort=relevance\|newest\|price_asc\|price_desc\|mileage_asc\|year_desc, page, size`. Returns cards and **facets** (counts per make, body type, fuel, transmission, drivetrain, condition) |
| `GET /listings/{id}` | public | Detail (cached). PUBLISHED, RESERVED and SOLD are visible to everyone; other statuses only to staff |
| `GET /listings/{id}/similar` | public | Up to 4: same body type, close in price, excluding this car |
| `GET /listings/compare?ids=1,2,3` | public | Detail DTOs for comparing |
| `POST /listings/{id}/inquiries` | public (rate-limited) | Create an inquiry; emails the customer and the staff |
| `POST /auth/register`, `POST /auth/login`, `POST /auth/logout`, `GET /auth/me` | public / auth | Session auth (rate-limited) |
| `GET/PUT/DELETE /me/favorites[/{listingId}]` | customer | Dream List |
| `GET/POST/DELETE /me/saved-searches[/{id}]` | customer | Saved searches |
| `GET /me/inquiries` | customer | The customer's inquiries with replies |
| `POST /staff/listings`, `PUT /staff/listings/{id}`, `GET /staff/listings?mine=` | agent, admin | Create and edit listings (an agent's edit sends the listing back to PENDING) |
| `POST /staff/listings/{id}/photos` (multipart), `DELETE /staff/listings/{id}/photos/{photoId}` | agent, admin | Photos (JPEG or PNG, ≤ 10 MB, max 20) |
| `GET /staff/inquiries?status=&scope=mine\|unassigned\|all` | agent, admin | Inquiry queue |
| `POST /staff/inquiries/{id}/claim`, `POST …/replies`, `POST …/status`, `POST …/sell {salePrice}` | agent (assignee), admin | Work an inquiry; `sell` creates the sale and commission and marks the listing SOLD |
| `GET /staff/sales/mine` | agent | Sales and commission totals |
| `GET /admin/listings?status=PENDING`, `POST /admin/listings/{id}/approve\|reject\|remove\|status` | admin | Moderation |
| `POST /admin/inquiries/{id}/assign {agentId}` | admin | Reassign |
| `GET /admin/users`, `PUT /admin/users/{id} {role, commissionRate, enabled}` | admin | Users and roles |
| `GET /admin/stats` | admin | Counts by status, brand and body type; sales count and revenue; commission per agent; average days to sell |
| `GET /actuator/health`, `/actuator/prometheus` | ops | Health and metrics |

## 6. Search and indexing

- The **`listings` index** holds one document per listing in status PUBLISHED or RESERVED; SOLD and other statuses are deleted from it. Fields: `title` (text, from make + model + trim), `description` (text), keyword fields for each facet, and numeric `price`, `year`, `mileage`, `publishedAt`. The card payload (thumbnail key, city, state, status) is stored in the document, so a results page needs no Postgres call.
- **Query**: a `bool` query with `multi_match` on `title^3, make^2, model^2, trim, bodyType, description` (operator `and`, fuzziness `AUTO`), and filters for each facet and range. **Facets** are `terms` aggregations under a post-filter: each facet's counts ignore that facet's own selection, so you can still pick a second make after choosing one.
- **Keeping it in sync** uses a **transactional outbox**. Every service method that changes a listing (or its photos) inserts a `search_outbox(listing_id)` row **in the same transaction**. A `@Scheduled` poller runs every second: it locks a batch with `FOR UPDATE SKIP LOCKED`, reloads each listing from Postgres, indexes or deletes it according to its status, and deletes the outbox rows. Because the poller reloads current state, retries and duplicate rows are safe. If Elasticsearch is down, rows build up and drain once it recovers; nothing is lost. At startup, if the index is missing, it is created with explicit mappings and every listing is queued.
- Search is eventually consistent: a change shows in results about a second after commit. The detail page reads Postgres (through the cache), so it is always current.

## 7. Caching and rate limiting (Redis)

- **Detail DTOs**: `@Cacheable("listing")` with a 10-minute TTL, evicted (`@CacheEvict`) by every write to that listing, its photos or its status. Similar listings: cached for 5 minutes, not evicted (they are only suggestions).
- **Sessions**: Spring Session in Redis, 7-day idle timeout.
- **Rate limits**: a fixed-window `INCR` + `EXPIRE` counter per (IP, route), in a servlet filter. Inquiries: 5 per 10 minutes. Login: 10 per minute. Register: 5 per hour. Over the limit, the API answers `429` with `Retry-After` and a problem-details body. If Redis is unreachable, the filter **fails open**, so a Redis outage does not take the site down.
- **Not cached**: search results. Elasticsearch already answers them in milliseconds, and caching would need invalidation across every filter combination.

## 8. Media

Uploads are JPEG or PNG, validated by magic bytes (not just the extension) and decoded with ImageIO; anything that does not decode as an image is rejected. Two JPEG renditions are stored: **thumb** (640 px wide, for cards) and **large** (1600 px wide, for the gallery). They go to the S3 bucket `listing-photos` under `listings/{id}/{uuid}-{size}.jpg`. The bucket allows public **read** only, and nginx serves it at `/media/`. EXIF metadata is dropped because the image is re-encoded. Seed photos are placeholder images the seeder generates itself (a car silhouette drawn in the listing's colour, plus an interior view), not photos taken from anywhere.

## 9. Security

BCrypt password hashing (strength 10). Role checks with `@PreAuthorize`, plus ownership checks in services (only the assigned agent can reply to an inquiry). Session fixation protection, CSRF cookie and header, `SameSite=Lax`. Bean Validation on every request DTO, and free text is stripped of HTML (jsoup `Safelist.none()`) before storage. Every query is parameterized (JPA, or the Elasticsearch client's typed builders), never built from strings. Secrets come only from `.env`; the repository holds only `.env.example`. Containers run as non-root users.

## 10. Observability

Actuator `health` (with readiness groups covering the database, Redis and Elasticsearch), `info` and `prometheus`. JSON logs through Spring Boot's built-in structured logging (`logging.structured.format.console=ecs`). A request-id filter adds `X-Request-Id` to the logging MDC.

## 11. Frontend

Angular 22 with standalone components, signals, strict TypeScript, and lazy-loaded routes: `/` and `/cars` (browse), `/cars/:id`, `/compare`, `/login`, `/register`, `/account/**`, `/staff/**`, `/admin/**`. Role guards protect the private routes. Every filter, the sort and the page number live in the URL query string, so a search can be shared or saved. The design is mobile first: the filter drawer becomes a sidebar at ≥ 1024 px. Every data view has a loading, an empty and an error state. Accessibility: semantic landmarks, labelled form controls, alt text built from the car's title, visible focus rings, a keyboard-operable gallery, and a drawer that traps focus and closes on Esc. Prices use USD grouping, with "Call for price" when no price is set.

## 12. Testing

- **Unit tests** (JUnit 5 + Mockito): commission maths, listing state transitions, building the search query, the rate limiter, the image service.
- **Integration tests** (Testcontainers: Postgres, Elasticsearch, Redis, SeaweedFS): a create → approve → searchable flow through the outbox, facets, the session login and CSRF flow, inquiry → sell → commission.
- **Angular component tests**: the listing card, the filter panel ↔ URL sync, the payment calculator.
- **Playwright end-to-end** against the composed stack: browse → filter → detail → send an inquiry.
- **CI** (GitHub Actions): backend `mvn verify`, frontend lint, test and build, then `docker compose up` and Playwright.

## 13. Alternatives considered

| Decision | Chosen | Rejected because |
|---|---|---|
| Search sync | Transactional outbox + poller | Indexing after commit (`@TransactionalEventListener`) loses updates on a crash or an Elasticsearch outage. Debezium CDC needs Kafka and Connect, heavy for one table |
| Search engine | Elasticsearch 8 | OpenSearch: works equally well but has no Spring Boot auto-config. Postgres FTS: weaker facets and relevance; the brief asks for a search engine |
| Auth | Redis-backed session | JWT: stored in the browser (exposed to XSS) and hard to revoke |
| Build | Maven | Gradle: more flexible than this build needs |
| Rate limiting | Redis INCR counter | Bucket4j: an extra dependency for about 20 lines of code. In-memory limits: break with more than one instance |
| Image variants | Created on upload | On the fly (imgproxy): one more service to run. Two fixed sizes cover cards and the gallery |
| Pagination | Numbered pages, page number in the URL | "Load more" or infinite scroll (the reference): the position is lost on reload or share, and the footer is hard to reach by keyboard |
| Object storage | SeaweedFS (S3 API) | MinIO, as the brief suggested: its images are no longer published (Docker Hub repository removed, quay.io requires auth as of 2026-12). The `bitnamilegacy` image is unmaintained. The app speaks plain S3 (AWS SDK v2, path-style), so any S3-compatible store, including AWS S3, is a config change |
| Topology | Modular monolith | Microservices: no team or scale reason for them |
