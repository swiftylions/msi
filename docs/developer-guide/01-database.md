# Database

PostgreSQL. One **schema per module**; no foreign keys between schemas. A column that points at another
module's row (for example `owner_account_id`) is a plain `UUID`, checked by application code.
Hibernate runs with `ddl-auto: validate`: the migrations are the single source of truth. Migrations live in
`backend/src/main/resources/db/migration` as `V<n>__<name>.sql` (currently V1 to V23; the next is **V24**).

## Schemas and tables

| Schema (module) | Tables |
|---|---|
| `identity` | `user_account`, `user_profile`, `account_event` |
| `education` | `course`, `course_topic`, `course_event`, `chapter`, `lesson`, `lesson_progress`, `video_channel`, `video_setting` |
| `marketplace` | `course_listing`, `course_correction`, `course_price`, `price_setting`, `playlist`, `playlist_item` |
| `entitlement` | `entitlement` |
| `commerce` | `purchase_order` |
| `payment_finance` | `payment_attempt`, `ledger_entry`, `seller_earning`, `wallet_entry`, `wallet_topup`, `bank_account`, `withdrawal`, `withdrawal_limit` |

Columns beyond those shown below: open the migration that created the table (see the table's first CREATE).

## Relations

Solid lines are real foreign keys, which exist only inside one schema: `chapter`/`lesson`/`course_topic` to
`course`, `lesson` to `chapter`, `user_profile`/`account_event` to `user_account`, `playlist_item` to `playlist`,
`course_correction` to `course_listing`. Dashed lines and every `account_id`/`course_id`/`order_id` column that
crosses a schema are **logical** references: a plain UUID, never joined in SQL, checked by application code.

```mermaid
erDiagram
  USER_ACCOUNT ||--o| USER_PROFILE : "has"
  COURSE ||--o{ CHAPTER : "has"
  COURSE ||--o{ LESSON : "has"
  CHAPTER ||--o{ LESSON : "groups"
  COURSE ||--o{ COURSE_EVENT : "audit"
  COURSE ||..o{ LESSON_PROGRESS : "watched (logical)"
  PLAYLIST ||--o{ PLAYLIST_ITEM : "contains"
  PURCHASE_ORDER ||..o{ PAYMENT_ATTEMPT : "paid by (logical)"
  PURCHASE_ORDER ||..o{ LEDGER_ENTRY : "books (logical)"
  USER_ACCOUNT { uuid id PK }
  COURSE { uuid id PK
           uuid owner_account_id "logical: identity"
           string title
           bool editable }
  LESSON { uuid id PK
           uuid course_id
           string video_key
           int position }
  COURSE_LISTING { uuid course_id PK "logical: education"
                   string status "PENDING PUBLISHED NEEDS_CHANGES REJECTED" }
  ENTITLEMENT { uuid id PK
                uuid account_id "logical"
                uuid course_id "logical"
                string source_type "PURCHASE ADMIN_GRANT" }
  PURCHASE_ORDER { uuid id PK
                   uuid buyer_account_id
                   uuid seller_account_id
                   uuid course_id
                   int adjustment_bps
                   int commission_bps }
  PAYMENT_ATTEMPT { uuid id PK
                    uuid order_id
                    string token
                    string ref_num }
  LEDGER_ENTRY { uuid id PK
                 uuid order_id
                 bigint amount_rial
                 string idempotency_key }
```

(Playlists and playlist items, plus the wallet tables, follow the same rule: `account_id` and `course_id` are
logical references.)

## Ideas worth knowing before touching the tables

- **A course has two independent axes.** Publication lives in `marketplace.course_listing` (no row = draft).
  Hidden-ness lives on `education.course` as three timestamps: trash (`deleted_at`), archive (`archived_at`),
  suspension (`suspended_at`). Lifting one restores the course exactly. See `docs/02-ARCHITECTURE.md`.
- **Balances are never stored.** They are summed from `seller_earning`, `withdrawal` and `wallet_entry`.
  `ledger_entry` and `wallet_entry` are append-only (a trigger rejects `UPDATE`/`DELETE`).
- **Idempotency keys** (`idempotency_key UNIQUE`) make a repeated payment event or click a no-op.
- **A purchase order keeps a snapshot** of the price, adjustment and commission at the time of purchase, so
  later price settings never change history.
- **Bank details** (`iban_enc`, `holder_enc`) are stored encrypted; only the last 4 digits are readable.
- **Progress** is one row per account and lesson; the course percentage is computed, not stored.

## Changing the schema

1. Add `V24__<what>.sql` (next number). Never edit an existing file: Flyway checksums fail.
2. Put the table in the right module's schema (`CREATE TABLE education.x ...`). A new module needs its schema created in a migration first (see V1).
3. Update the entity in `<module>/domain` so `validate` passes. Add a repository in `infrastructure`.
4. Add the constraint in SQL (`CHECK`, `UNIQUE`, `NOT NULL`), not only in Java. Rules that must hold belong in the schema.
5. Test with `mvn verify` (the database must be running).
