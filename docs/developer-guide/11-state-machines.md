# State machines

Every status field in the model and its legal transitions, taken from the entity methods
(`backend/src/main/java/ir/msi/*/domain`).

## Course publication (`marketplace.course_listing.status`)

```mermaid
stateDiagram-v2
  [*] --> PENDING: submit
  PENDING --> PUBLISHED: approve
  PENDING --> NEEDS_CHANGES: request changes
  PENDING --> REJECTED: reject (final)
  NEEDS_CHANGES --> PENDING: submit again
  PUBLISHED --> [*]
```

No row means draft. A course in `PENDING` or `PUBLISHED` is locked (`education.course.editable = false`).

## Course visibility (three independent timestamps on `education.course`)

```mermaid
stateDiagram-v2
  direction LR
  state "Visible" as V
  state "In trash (deleted_at)" as T
  state "Archived (archived_at)" as A
  state "Suspended (suspended_at)" as S
  [*] --> V
  V --> T: trash (never published only)
  T --> V: restore
  T --> [*]: purge after 30 days
  V --> A: archive (published only)
  A --> V: unarchive
  V --> S: suspend (admin or owner)
  A --> S: suspend
  S --> V: lift suspension
  S --> [*]: delete for good (owner)
  V --> [*]: delete for good (owner)
```

The three flags are independent: lifting one never changes another. The events are recorded in `education.course_event`
(`TRASHED, RESTORED, ARCHIVED, UNARCHIVED, SUSPENDED, SUSPENSION_LIFTED, SENT_BACK, PURGED`).

## Purchase order (`commerce.purchase_order.status`)

```mermaid
stateDiagram-v2
  [*] --> PENDING_PAYMENT: order created (price snapshot)
  PENDING_PAYMENT --> PAID: payment verified / wallet purchase
  PENDING_PAYMENT --> LATE_PAYMENT_REVIEW: payment arrived late or doubled
  PAID --> REFUNDED: owner refunds the whole order
  PENDING_PAYMENT --> EXPIRED: declared, not set by current code
  PENDING_PAYMENT --> CANCELLED: declared, not set by current code
```

## Payment attempt (`payment_finance.payment_attempt.state`)

```mermaid
stateDiagram-v2
  [*] --> INITIATED
  INITIATED --> REDIRECTED: token received, buyer sent to the bank
  INITIATED --> INITIATION_FAILED: bank refused the token request
  REDIRECTED --> AWAITING_VERIFICATION: bank posted the buyer back
  REDIRECTED --> FAILED: bank said the payment failed
  AWAITING_VERIFICATION --> VERIFIED: server-side verify OK
  AWAITING_VERIFICATION --> FAILED: verify refused
  AWAITING_VERIFICATION --> UNRESOLVED: no answer from the bank (re-check button)
  UNRESOLVED --> VERIFIED: re-check OK
```

Two more columns qualify a verified attempt: `amount_check` (`NOT_CHECKED, MATCH, MISMATCH`) and `disposition`
(`NONE, UNDECIDED, LATE_REVIEW, APPLIED, DUPLICATE, REJECTED, RETURNED`). A mismatch, a duplicate or a late payment
goes to the owner's review queue and is either applied or returned to the buyer's wallet. In development the mock
gateway completes a top-up in one step (`payInstantly`).

## Withdrawal (`payment_finance.withdrawal.status`)

```mermaid
stateDiagram-v2
  [*] --> REQUESTED: seller asks (idempotent per request_id)
  REQUESTED --> PAID: owner pays and records the reference
  REQUESTED --> REJECTED: owner rejects, or a sale was refunded
```

## Account (`identity.user_account.status`)

```mermaid
stateDiagram-v2
  [*] --> ACTIVE
  ACTIVE --> SUSPENDED: admin suspends (session ends next request)
  SUSPENDED --> ACTIVE: admin reactivates
```

## Ledger

`payment_finance.ledger_entry.type`: `SALE_RECEIPT, PLATFORM_FEE, SELLER_OBLIGATION, REFUND_REVERSAL, PAYOUT,
RECEIPT_REVERSAL, FEE_REVERSAL, OBLIGATION_REVERSAL`. Rows are only ever **added** (a database trigger rejects
`UPDATE` and `DELETE`); a refund adds reversal rows, it never edits the sale. Same for `wallet_entry`.

## Rating and notification (no status column)

- `marketplace.course_rating`: active while `removed_at IS NULL`; staff set `removed_at`, `removed_by`, `remove_reason`
  (the row stays). The owner of the rating may delete or change it while it is active.
- `communication.notification`: unread while `read_at IS NULL`; reading sets `read_at`. Nothing deletes a notification.
