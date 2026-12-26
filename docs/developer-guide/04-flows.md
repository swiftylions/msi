# Flows

Sequence diagrams of the flows that cross modules. Names are the real classes and endpoints.

## Sign in and the menu

```mermaid
sequenceDiagram
  actor U as User
  participant SPA as React (features/auth)
  participant API as AuthController
  U->>SPA: phone + password
  SPA->>API: POST /api/auth/login (CSRF header)
  API->>API: LoginThrottle, password check, new session
  API-->>SPA: 200 + session cookie
  SPA->>SPA: dispatch "msi:auth-changed"
  SPA->>API: GET /api/auth/me
  API-->>SPA: phone, role
  Note over SPA: AppShell redraws the sidebar for the new role
```

## Publishing a course

```mermaid
stateDiagram-v2
  [*] --> Draft: create course
  Draft --> PENDING: submit (description, level, category, cover, 1+ lesson, all videos, profile)
  PENDING --> PUBLISHED: admin approves (may correct fields, recorded in course_correction)
  PENDING --> NEEDS_CHANGES: admin asks for changes
  NEEDS_CHANGES --> PENDING: teacher submits again
  PENDING --> REJECTED: admin rejects (final)
  PUBLISHED --> PUBLISHED: archive / suspend hide it without changing this state
```

A course in review or published is locked (`editable=false`). Public visibility = `PUBLISHED` and not in trash,
archived or suspended and the teacher account is active (`CatalogService.visible` **and** the search query).

## Buying a course from the wallet

```mermaid
sequenceDiagram
  actor B as Buyer
  participant UI as BuyButton / CoursePage
  participant CC as CheckoutController
  participant CS as CheckoutService
  participant W as WalletService
  participant E as entitlement (GrantService)
  B->>UI: Buy
  UI->>UI: wallet short? open TopupDialog first
  UI->>CC: POST /api/courses/{id}/wallet-purchase
  CC->>CS: buyWithWallet(buyer, course)
  CS->>CS: check course is for sale (published, visible, seller active), quote price
  CS->>W: spend(buyer, order, amount)  // negative wallet_entry, under the account lock
  CS->>E: grant(buyer, course, order)  // entitlement PURCHASE
  CS->>CS: seller_earning + ledger rows, same transaction
  CS-->>UI: 201
  UI->>UI: close dialog, toast, onBought() reloads /api/learn/{id}
  Note over UI: the course page now shows the player
```

Failure answers: 401 not signed in, 403 account cannot buy, 409 already owned, not for sale, or not enough balance.

## Top-up (mock bank, development)

```mermaid
sequenceDiagram
  participant UI as TopupDialog
  participant WC as WalletController
  participant T as TopupService
  participant G as MockSepGateway
  UI->>WC: POST /api/wallet/topups {amount}
  WC->>T: start(account, amount)
  T->>G: token, then payInstantly(token)
  G-->>T: reference
  T->>T: returned(attempt, "OK", ref) -> credit wallet (once, idempotency key)
  T-->>UI: {credited: true}
  UI->>UI: toast, reload wallet
```

With a real gateway `payInstantly` is empty: the response carries `paymentUrl`, the browser goes to the bank, the
bank posts to `/api/payments/saman/callback`, the server **verifies with the bank** and only then credits. The
callback alone proves nothing. A reply that never arrives is `UNRESOLVED` and can be re-checked.

## Watching and saving progress

```mermaid
sequenceDiagram
  actor S as Student
  participant CP as CoursePage + useProgress
  participant L as LearnController
  participant LS as LearningService
  participant V as VideoHost (Arvan)
  S->>CP: open /courses/{id}
  CP->>L: GET /api/learn/{id}
  L->>LS: accessible(account, course)?
  LS-->>CP: 200 (chapters, positions, resume lesson) or 404
  S->>CP: click a lesson
  CP->>L: GET /api/learn/{id}/lessons/{lesson}/video?as=json
  L->>V: signed links per quality
  L-->>CP: {mp4, qualities}
  loop every 15 s, on pause, on end
    CP->>L: PUT .../progress {positionSeconds, ended}
  end
```

Who may watch (`LearningService.accessible`): staff and the teacher (any course not in trash); everyone else needs an
active entitlement **and** `PUBLISHED` **and** not suspended. Archiving does not remove access. Otherwise 404.

## Deleting a course for good (owner)

`DELETE /api/admin/courses/{id}` -> `CourseLifecycleService.deleteForGood` -> `CourseSettlementPort` pays every buyer back
(the sale is taken from the seller, the money goes to the buyer's deposit wallet) and ends all access -> removes lessons'
videos from Arvan, then the rows; `CourseListingLifecyclePort` makes marketplace delete its listing, price and playlist items.

## Rating a course and being notified

```mermaid
sequenceDiagram
  participant B as Buyer
  participant R as RatingController / RatingService
  participant S as CourseStudentsPort (entitlement)
  participant N as NotificationService
  B->>R: PUT /api/my-ratings/{courseId} {rating 1..5, comment}
  R->>S: hasAccess(account, course)?
  S-->>R: yes (and the course is PUBLISHED, not suspended)
  R->>R: save or change (one row per account and course)
  R->>N: notify the course owner COURSE_RATED (first rating only)
  R-->>B: 204
```

Other readers can then mark the review helpful (`PUT /api/rating-votes/{ratingId}`). The "top rated" sort uses the lower
bound of the Wilson score of the stars, so a few 5-star votes do not beat many good ones; the text of a review is not
analysed. `NotificationService.notify` runs inside the caller's transaction, so a notification exists only if the
purchase, review decision or rating did.
