# MSI developer guide

For a developer who has never seen this repository. English on purpose: it is developer-to-developer
documentation. Product decisions live in `docs/04-DECISIONS.md` (Persian); this guide explains **how the code
is put together and how to change it**.

## Reading order

| # | File | Read it to learn |
|---|---|---|
| 1 | this file | how to run everything, the rules of the repo |
| 2 | [01-database.md](01-database.md) | schemas, tables, relations, migration rules |
| 3 | [02-backend.md](02-backend.md) | modules, layers, who may call whom, security, the API surface |
| 4 | [03-frontend.md](03-frontend.md) | folder layout, routing, data loading, auth, where each screen lives |
| 5 | [04-flows.md](04-flows.md) | sequence diagrams of the important flows (sign in, buy, play, publish, top-up) |
| 6 | [05-use-cases.md](05-use-cases.md) | who can do what, and which screen and endpoint does it |
| 7 | [06-recipes.md](06-recipes.md) | step-by-step: add a column, an endpoint, a screen, a module |
| 8 | [07-data-dictionary.md](07-data-dictionary.md), [08-er-diagrams.md](08-er-diagrams.md) | every column, constraint and index; ER diagrams per schema (generated) |
| 9 | [09-domain-model.md](09-domain-model.md) | entities, enums, value objects as class diagrams (generated) |
| 10 | [10-architecture.md](10-architecture.md) | C4 views: context, containers, components, deployment |
| 11 | [11-state-machines.md](11-state-machines.md) | every status field and its legal transitions |
| 12 | [12-security-and-operations.md](12-security-and-operations.md) | security rules, all configuration, operations, testing, doc upkeep |
| 13 | [13-deployment.md](13-deployment.md) | Docker images, production compose, domain, HTTPS, backups |
| 14 | [14-sms.md](14-sms.md) | SMS code at registration, sms.ir Verify, limits, settings |

Diagrams are Mermaid; GitHub renders them. Product background: `docs/05-PRODUCT.md`, `GLOSSARY.md`.
Current state of each branch: `docs/01-STATUS.md`. Closed decisions: `docs/04-DECISIONS.md`, `docs/adr/`.

## What the system is

A marketplace for music and audio courses. Every user can buy and teach. A course is reviewed before it is
published. Only someone with access sees the full videos. Money moves in Rial (`BIGINT`), shown in Toman.

```mermaid
flowchart LR
  Browser["React SPA (PWA)"] -- "/api/** JSON, session cookie + CSRF" --> API["Spring Boot modular monolith"]
  API --> PG[("PostgreSQL<br/>one schema per module")]
  API -- "upload / playback links" --> Arvan["ArvanCloud VOD (MP4)"]
  API -- "payment token / verify" --> Bank["Saman gateway<br/>(mock in dev)"]
```

One deployable backend, one database, one SPA. No Redis, queue or microservice (rule in `AGENTS.md`).

## Run it

Needs JDK 25, Maven 3.9+, Node 22, Docker.

```bash
docker compose up -d                 # PostgreSQL on host port 5433
cd backend && mvn spring-boot:run    # API on :8080, Flyway migrates on start
cd frontend && npm ci && npm run dev # http://localhost:5173, proxies /api to :8080
```

Checks: `cd backend && mvn verify` (needs the database), `cd frontend && npm test && npm run build`.
CI (`.github/workflows/ci.yml`) runs both on every push.

Configuration is environment based (`msi.*` properties). Important switches:
`msi.payment.gateway` = `none` | `mock` | `sep`; Arvan video settings come from the admin screen
`/admin/video` and `.env` (never committed). The dev data is disposable.

## Rules that shape every change

1. Module `ir.msi.<module>` owns its schema. **No SQL across modules, no foreign keys across schemas.**
   Call the other module's `application` service instead.
2. Controllers do HTTP and input validation only. Logic in `application`/`domain`. Persistence behind repositories.
3. Every schema change is a **new** Flyway migration (`V<next>__name.sql`). Never edit an applied one.
4. Money is `BIGINT` Rial, column suffix `_rial`. Percentages are basis points (`_bps`). No `FLOAT`/`DOUBLE`.
   Never hard-code a price, percentage, VAT or commission; they come from `marketplace.price_setting`.
5. IDs are UUIDv7. File paths are built from IDs, never from phone, username or uploaded file names.
6. Authorization is enforced in the backend and fails closed (see [02-backend.md](02-backend.md#security)).
7. Frontend is feature-based (`src/features/<name>`); brand colors come from tokens in `src/index.css`.
8. Branch workflow and what may touch `main`: `AGENTS.md`. Tests must run before you push.

## Where to look first when something is wrong

| Symptom | Start at |
|---|---|
| a 404 for something that exists | ownership/visibility check in the service (many answers are deliberately 404) |
| a 403 / 401 | `identity/infrastructure/SecurityConfig.java` |
| a value looks stale in the UI | `useLoad` / `reload()` in [03-frontend.md](03-frontend.md) |
| schema validation fails at start | an entity no longer matches its migration (`ddl-auto: validate`) |
| a money amount is off | `paymentfinance` ledger rows; balances are summed, never stored |
