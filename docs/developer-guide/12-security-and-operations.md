# Security model, configuration and operations

## Trust boundaries

```mermaid
flowchart LR
  internet(["Internet"]) -->|"untrusted input"| web["web layer: validation, CSRF, session"]
  web -->|"authenticated account id"| app["application layer: ownership and visibility checks"]
  app --> db[("PostgreSQL: CHECK, UNIQUE, append-only triggers")]
  app -->|"API key (server only)"| arvan["Arvan"]
  bank["Bank"] -->|"callback = a hint only"| web
```

Defense in depth: the controller validates input, the service decides who may do the action, and the schema refuses
impossible data even if a service is wrong.

## Rules

| Area | Rule | Where |
|---|---|---|
| Authorization | everything not whitelisted needs a session; admin and owner paths by role | `SecurityConfig` |
| Ownership | checked per resource in the service; refusal is usually 404 | services in `application` |
| CSRF | cookie + header for every state-changing request; only the bank callback is exempt | `SecurityConfig`, `shared/api.ts` |
| Passwords | hashed (`password_hash`); sign-in limited to 5 tries per 15 minutes per key | `LoginThrottle` |
| Sessions | server-side, 7 days; a suspended account is cut at its next request | `ActiveAccountFilter` |
| Phone numbers | stored as `+98...`, never in public JSON | `PhoneNumber`, record types |
| Files | paths are built from UUIDs, never from user input | `FileStorage` |
| Videos | no address in public JSON; signed links expire (`msi.video.link-lifetime`); optional IP lock | `Playback`, `/admin/video` |
| Money | `BIGINT` Rial, append-only ledger, idempotency keys, balances summed from rows | `paymentfinance` |
| Payment truth | only a server-side verify with the bank counts, never the callback | `CheckoutService.returned` |
| Bank numbers | encrypted with `msi.payout.data-key` (empty = withdrawals off) | `WalletService` |
| Owner-only areas | finance desk and reports, video settings, pricing writes, category list, permanent course delete | `SecurityConfig` (`hasRole("OWNER")`) |
| API description | `/v3/api-docs` and `/swagger-ui.html` need ADMIN or OWNER | `SecurityConfig`, `ApiDocsFlowTest` |
| Secrets | never in git; API keys in `.env` / environment only | `.gitignore`, `.githooks/pre-push` |

A client that tampers with the UI gains nothing: hiding a button is never the control, the backend refuses the call.

## Configuration (`backend/src/main/resources/application.yaml`)

| Environment variable | Property | Default | Meaning |
|---|---|---|---|
| `MSI_PAYMENT_GATEWAY` | `msi.payment.gateway` | `none` | `none` buying off, `mock` pretend bank (never on a public site), `sep` Saman |
| `MSI_PUBLIC_URL` | `msi.payment.public-url` | `http://localhost:5173` | where the bank sends buyers back |
| `SEP_BASE_URL`, `SEP_TERMINAL_ID` | `msi.payment.sep.*` | Saman URL, empty | real gateway |
| `MSI_EARNINGS_HOLD` | `msi.earnings.hold` | `24h` | seller share withdrawable after this |
| `MSI_BANK_DATA_KEY` | `msi.payout.data-key` | empty | encrypts bank numbers; losing it loses them |
| `MSI_VIDEO_STORAGE` | `msi.video.storage` | `arvan` | `arvan`, `local` (dev only), `arvan-mock` (tests) |
| `MSI_VIDEO_LINK_LIFETIME` | `msi.video.link-lifetime` | `2h` | must outlast one viewing |
| `ARVAN_API_KEY`, `ARVAN_BASE_URL` | `msi.arvan.*` | empty | server-side only |
| `MSI_TOPUP_MAX_RIAL` | `msi.topup.max-rial` | `100000000` | largest single wallet charge |
| `MSI_ORDER_EXPIRY` | `msi.checkout.order-expiry` | `30m` | bank order lifetime |
| `MSI_STORAGE_DIR`, `MSI_MAX_VIDEO_SIZE` | `msi.storage.*` | `./storage`, `2GB` | local files (back up with the database) |
| (no variable) | `msi.course-trash.purge-cron` | `0 0 * * * *` | how often expired trash courses are purged (hourly) |
| (no variable) | `msi.earnings.suspended-check` | `1m` | how often held sales of a suspended seller are refunded |
| `MSI_API_DOCS` | `springdoc.*.enabled` | `true` | OpenAPI JSON and Swagger UI (staff only either way); `false` removes them |
| `MSI_FORWARD_HEADERS` | `server.forward-headers-strategy` | `none` | set `native` behind a proxy |
| `SERVER_ADDRESS` | `server.address` | `127.0.0.1` | bind address |
| (no variable) | `msi.progress.completed-percent` | `90` | watched percent that counts as finished |
| (no variable) | `msi.playlists.max-per-user`, `max-courses` | `50`, `200` | playlist limits |

## Operations

- **Start order:** PostgreSQL, then the backend (Flyway migrates on start), then the proxy.
- **Backups:** the database and `MSI_STORAGE_DIR` together. Videos live at Arvan, not on disk.
- **Health:** `GET /actuator/health` (public).
- **Rollback:** migrations only move forward. To undo a change, add a new migration. Code rolls back with `git revert`.
- **Incidents about money:** do not edit rows. Ledger tables reject updates; correct with a reversing entry
  through the finance desk (`/admin/finance`).
- **Test videos and spam:** the owner can delete any course for good, one by one or selected in a list at `/admin/courses` (buyers are
  paid back from the seller, the videos are removed from Arvan), so test data never fills the storage.
- **Reports** at `/admin/finance/reports` only read; they are summed from the ledger, so they cannot disagree with the books.

## Testing strategy

| Layer | Tool | What it covers |
|---|---|---|
| Backend flow tests | JUnit + Spring + real PostgreSQL | whole use cases through the controllers, with a fake video host and the mock gateway |
| Backend unit tests | JUnit | value objects and entity rules |
| Frontend | Vitest + Testing Library | screens, hooks, helpers; `fetch` is stubbed |
| CI | GitHub Actions | both of the above on every push; a branch is reported only when green |
| Manual before a release | browser | buy, play, full screen, upload to real Arvan, phone install (PWA) |

## Documentation upkeep

| Document | Updated when |
|---|---|
| `docs/01-STATUS.md` | every branch, in the same commit |
| `docs/04-DECISIONS.md`, `docs/adr/` | the owner decides something |
| [07](07-data-dictionary.md), [08](08-er-diagrams.md) | after a migration: `scripts/gen_db_docs.py` |
| [09](09-domain-model.md) | after an entity change: `scripts/gen_domain_docs.py` |
| the rest of this guide | when a module, route, flow or rule changes |
