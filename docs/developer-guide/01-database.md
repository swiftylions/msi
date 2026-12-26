# Database

PostgreSQL. One **schema per module**; no foreign keys between schemas. A column that points at another
module's row (for example `owner_account_id`) is a plain `UUID`, checked by application code.
Hibernate runs with `ddl-auto: validate`: the migrations are the single source of truth. Migrations live in
`backend/src/main/resources/db/migration` as `V<n>__<name>.sql` (currently V1 to V27; the next is **V28**).

## Schemas and tables

| Schema (module) | Tables |
|---|---|
| `identity` | `user_account`, `user_profile`, `profile_link`, `profile_follow`, `account_event` |
| `education` | `course`, `course_topic`, `course_event`, `chapter`, `lesson`, `lesson_progress`, `video_channel`, `video_setting`, `category_group`, `category` |
| `marketplace` | `course_listing`, `course_correction`, `course_price`, `price_setting`, `playlist`, `playlist_item`, `course_collaborator`, `course_rating`, `rating_vote` |
| `entitlement` | `entitlement` |
| `commerce` | `purchase_order` |
| `payment_finance` | `payment_attempt`, `ledger_entry`, `seller_earning`, `wallet_entry`, `wallet_topup`, `bank_account`, `withdrawal`, `withdrawal_limit` |
| `communication` | `notification`, `report` |

Columns beyond those shown below: open the migration that created the table (see the table's first CREATE).

## Relations and columns

Everything below is **generated from the real migrated database**, so it cannot drift from the migrations:

- [08-er-diagrams.md](08-er-diagrams.md): ER diagram of every schema with all columns, plus an overview of all 32 tables.
- [07-data-dictionary.md](07-data-dictionary.md): every column (type, null, default, key), constraints, indexes, triggers.
- [09-domain-model.md](09-domain-model.md): the Java entities, enums and value objects as class diagrams.

Real foreign keys exist only inside one schema (10 in all: `chapter`, `lesson`, `course_topic` to `course`; `lesson` to
`chapter`; `category` to `category_group`; `user_profile`, `profile_follow` and `account_event` to `user_account`; `profile_link` to `user_profile`; `playlist_item` to `playlist`;
`course_correction` to `course_listing`; `rating_vote` to `course_rating`). Every `account_id`, `course_id`, `order_id`... that crosses a schema is a **logical reference**:
a plain UUID, never joined in SQL, checked in application code. They appear as dashed lines in the diagrams.

Regenerate after a migration: start the database, let Flyway migrate it (run the backend once), then
`PGHOST=localhost PGPORT=5433 PGUSER=msi PGPASSWORD=msi_local PGDATABASE=msi scripts/gen_db_docs.py`.
Without Java you can apply the `V*.sql` files in order to any empty PostgreSQL with `psql` and point the script at it.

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
- **A course keeps its categories by name** (`education.course_topic.name`, no foreign key), so renaming a category
  also updates the courses, and deleting one only removes that tag; the courses stay. The category list itself
  (`category_group`, `category`) is edited by the owner at `/admin/categories`; the first list is seeded by V27.
- **A rating is soft-removed** by staff (`removed_at`, `removed_by`, `remove_reason`); one per account and course.
  Helpful votes (`rating_vote`, +1 or -1) are deleted with their rating (`ON DELETE CASCADE`).
- **Notifications** are plain rows per account (`read_at`); there is no email or SMS yet.
- **A SMALLINT column is a Java `short`:** Hibernate `validate` rejects `int` (it broke start-up once).

## Changing the schema

1. Add `V28__<what>.sql` (next number). Never edit an existing file: Flyway checksums fail.
2. Put the table in the right module's schema (`CREATE TABLE education.x ...`). A new module needs its schema created in a migration first (see V1).
3. Update the entity in `<module>/domain` so `validate` passes. Add a repository in `infrastructure`.
4. Add the constraint in SQL (`CHECK`, `UNIQUE`, `NOT NULL`), not only in Java. Rules that must hold belong in the schema.
5. Test with `mvn verify` (the database must be running).
