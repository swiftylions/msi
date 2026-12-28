# Backend

Java 25, Spring Boot 4.2, Spring Security 7, Spring Data JPA (+ `JdbcClient` for queries), Flyway, PostgreSQL.
Code is in `backend/src/main/java/ir/msi/<module>`; tests in `backend/src/test`.

## Layers inside every module

```
<module>/
  web/             controllers: HTTP mapping, input validation, JSON records. No business logic.
  application/     services: use cases, transactions, authorization of the action
  domain/          entities and value objects; rules a single entity can enforce
  infrastructure/  repositories, file/video adapters, framework configuration
```

A controller calls `application`; `application` uses `domain` and `infrastructure`. Entities never leave the
module: controllers return small `record`s, so the JSON shape is explicit and an entity change cannot leak out.

## Modules and who may call whom

| Module | Owns |
|---|---|
| `identity` | accounts, sign in/up, profile, staff roles, suspension of accounts, `SecurityConfig` |
| `education` | courses, chapters, lessons, covers, video upload/playback (Arvan), watch progress, trash/archive/suspension, the category list (`Categories`, `CategoryAdmin`) |
| `marketplace` | publication and review (`CourseListing`), catalog (search, sorts, ranking), pricing, playlists and favorites, ratings and reviews (`RatingService`) |
| `entitlement` | who may watch what, the learning (player) endpoints, manual grants |
| `commerce` | orders and the purchase flow (`CheckoutService`), refunds, the finance desk and finance reports (`FinanceReportService`), refunds on course removal (`CourseSettlement`) |
| `paymentfinance` | gateway interface, payment attempts, ledger, wallet, top-ups, withdrawals, read-only report queries (`FinanceReports`) |
| `communication` | in-app notifications (`NotificationService`); other modules call `notify`, which joins the caller's transaction |

```mermaid
flowchart TD
  commerce --> paymentfinance
  commerce --> entitlement
  commerce --> marketplace
  commerce --> education
  commerce --> identity
  commerce --> communication
  entitlement --> marketplace
  entitlement --> education
  entitlement --> identity
  marketplace --> education
  marketplace --> identity
  marketplace --> communication
  education --> identity
  paymentfinance --> identity
```

Arrows point from the caller to the service it calls. The graph is acyclic and must stay so. When a lower
module needs something from a higher one, it declares an interface (a *port*) and the higher module implements it:

| Port (declared in) | Implemented in | Why |
|---|---|---|
| `education.CourseListingLifecyclePort` | `marketplace.MarketplaceCourseListingLifecycle` | education removes a course; marketplace must drop its listing, price, playlist items |
| `marketplace.PurchasedCoursesPort` | `entitlement.PurchasedCourses` | the "purchased" playlist reads entitlements |
| `marketplace.CourseStudentsPort` | `entitlement.CourseStudents` | ratings: who has access, and how many bought a course |
| `education.CourseSettlementPort` | `commerce.CourseSettlement` | deleting a course for good first pays every buyer back |
| `paymentfinance.PaymentGateway` | `MockSepGateway` / `SepGateway` | commerce does not care which bank |

## Security

All rules in `identity/infrastructure/SecurityConfig.java`:

- **Fail closed:** anything not listed there needs a session (`anyRequest().authenticated()`).
- Public: `/actuator/health`, register, login, the Saman callback, the public catalog, profiles, shared playlists, categories, site mode.
- `/api/admin/**` needs `ADMIN` or `OWNER`; finance (desk and reports), video settings, pricing writes, the category list, and permanent course delete need `OWNER`.
- **Session cookie + CSRF** (`XSRF-TOKEN` cookie, `X-XSRF-TOKEN` header). The bank callback is exempt because it is a form post from another site.
- Login throttle: 5 tries per 15 minutes (`LoginThrottle`, in memory).
- `ActiveAccountFilter` ends the session of a suspended account on its next request.
- Ownership is checked in the service, not in the URL. Most "not yours" answers are **404**, not 403, so that nothing leaks.
- Public JSON never contains a phone number.

## Video

`education.application.VideoHost` is the port; `ArvanVideoHost` (real) and `FakeArvanApi` (tests/dev) implement it.
Upload: the editor PUTs an MP4 to `/api/courses/{id}/lessons/{lessonId}/video`; the backend stores it in the
teacher's Arvan channel. Playback: `Playback(file, link, qualities[])`; the player asks `?as=json` and gets
`{hls, mp4:null, qualities:[]}` when the host has an HLS playlist (the normal case), so the page holds no ready-made
MP4 link. The player plays the playlist with hls.js (iPhone natively). On a network error it asks for a fresh signed link and
goes on from the same second; if that fails it shows «try again». `?as=mp4` answers `{mp4, qualities:[{height,url}]}`
only for a host without HLS (404 otherwise). Without `?as` the endpoint redirects to the best MP4 only for a host without HLS; with HLS it answers 404.
The link is signed and short-lived. This stops the one-click button of download managers such as IDM, **not** a
determined viewer (they can read the playlist, or use yt-dlp/ffmpeg, or record the screen); other mitigations are short
lifetimes and the IP lock (admin option on `/admin/video`). Real DRM would be the next step (not built).

## Payment gateway

`PaymentGateway` has `payInstantly(token)`, empty by default. `MockSepGateway` overrides it, so in dev a
top-up is credited at once (no bank page). With `msi.payment.gateway=sep` the user is redirected to the real bank.
Courses are bought only from the deposit wallet (`POST /api/courses/{id}/wallet-purchase`, synchronous).
The older bank-order flow (`/orders`, `/api/mock-gateway/**`) is still in the code and tested.

## API surface

**Live and always current:** run the backend and open `/swagger-ui.html` (Swagger UI) or `/v3/api-docs` (OpenAPI 3
JSON, import it into Postman or a client generator). Staff only: sign in as an ADMIN or OWNER on the site first
(on `localhost` the session cookie is shared by all ports, so signing in on :5173 is enough; with `npm run dev` the
paths also work on :5173). Reading endpoints work directly; POST, PUT and DELETE need the `X-XSRF-TOKEN` header
(copy the value of the `XSRF-TOKEN` cookie), because the API is CSRF protected. Turn it off completely with
`MSI_API_DOCS=false`. The tables below are the hand-written overview with auth levels and rules.

`{...}` is a path variable. Auth column: **P** public, **U** signed in, **A** ADMIN/OWNER, **O** OWNER only.
Ownership is always checked again in the service.

### identity
| Method and path | Auth | Purpose |
|---|---|---|
| POST `/api/auth/register`, `/api/auth/login`; POST `/api/auth/logout` | P / U | session |
| GET `/api/auth/me` | P | current account (also issues the CSRF cookie) |
| GET/PUT `/api/profile` | U | my profile (username is required to upload courses) |
| GET `/api/profiles/{username}` | P | public profile (age only if its owner chose to show it) |
| PUT/DELETE `/api/profile/avatar`, `/api/profile/header` | U | upload (JPEG/PNG, cropped and shrunk to <600 KB) or remove a picture |
| GET `/api/profiles/{username}/avatar`, `/header`, `/courses` | P | picture; teacher stats and published courses |
| GET/PUT/DELETE `/api/profiles/{username}/follow` | U | follow state; follow; unfollow (a follower gets `NEW_COURSE` when a course is approved) |
| GET `/api/collaborators/search?q=` | U | find people by id or name (min 2 chars, 8 results) |
| GET/PUT `/api/courses/{id}/collaborators` | U | owner: see / replace the split (max 4, locked after submit) |
| GET `/api/collaborations`, PUT/DELETE `/api/collaborations/{courseId}` | U | my invitations; accept; decline or leave (until locked) |
| GET `/api/catalog/{id}/collaborators` | P | names credited on a published course |
| POST `/api/reports` | U | report a profile (username), course or rating (id); once per person per target |
| GET/PUT `/api/admin/reports` | A | staff list (open or handled) and decide (RESOLVED/DISMISSED) |
| POST `/api/admin/profiles/{username}/clear` | A | staff: empty a profile that breaks the rules |
| GET `/api/admin/users`; POST `.../{id}/suspend`, `.../{id}/reactivate` | A | account suspension |

### education
| Method and path | Auth | Purpose |
|---|---|---|
| POST `/api/courses`; PUT `/api/courses/{id}`; DELETE `/api/courses/{id}` | U | create, edit, trash my course |
| PUT `/api/courses/{id}/cover` (jpeg/png) | U | cover |
| POST `/api/courses/{id}/archive`, `.../unarchive` | U | hide a published course |
| POST/PUT/DELETE `/api/courses/{id}/chapters[/{chapterId}]`, `/lessons[/{lessonId}]`, PUT `/outline` | U | structure |
| PUT `/api/courses/{id}/lessons/{lessonId}/video` (video/mp4) | U | upload |
| GET `/api/lessons/{lessonId}/video` | U | video for the editor and the review queue |
| GET `/api/my-courses/trash`; POST `.../{id}/restore`; DELETE `.../{id}` | U | personal trash |
| GET `/api/categories` | P | categories (groups with their names) |
| GET `/api/admin/categories`; POST `/api/admin/category-groups`; PUT/DELETE `/api/admin/category-groups/{id}`; POST `.../{id}/categories`; PUT/DELETE `/api/admin/categories/{id}` | O | edit the category list; deleting a used one only removes the tag from courses |
| GET `/api/admin/courses`; POST `/api/admin/courses/{id}/suspend` | A | manage |
| GET `/api/admin/suspensions`; POST `.../{id}/lift`, `.../{id}/request-changes` | A | suspended courses |
| DELETE `/api/admin/suspensions/{id}`, `/api/admin/courses/{id}` | O | permanent delete: buyers are paid back from the seller, access ends, video and cover are removed |
| GET/PUT `/api/admin/video-settings` | O | Arvan settings |

### marketplace
| Method and path | Auth | Purpose |
|---|---|---|
| GET `/api/catalog`, `/api/catalog/{id}`, `/{id}/cover`, `/{id}/lessons/{lessonId}/preview` | P | public catalog, previews only. `sort` is `NEWEST`, `OLDEST`, `TITLE`, `POPULAR`, `TOP_RATED`, `MOST_LOVED`, `PRICE_ASC`, `PRICE_DESC` (the last five are ranked in memory, 24 per page) |
| GET `/api/catalog/{id}/ratings` | P | reviews of a course, most helpful first; summary (average, count, students, favorites) |
| GET/PUT/DELETE `/api/my-ratings/{courseId}` | U | my rating; only someone with active access to a published course may rate |
| PUT/DELETE `/api/rating-votes/{ratingId}` | U | mark a review helpful (+1) or not (-1) |
| GET `/api/admin/ratings`; DELETE `/api/admin/ratings/{id}` | A | staff list and remove a rating (kept, hidden, with a reason) |
| GET `/api/my-courses`, `/api/my-courses/{id}`; POST `.../{id}/submit` | U | my courses, send for review |
| GET `/api/admin/reviews`; POST `.../{id}/approve`, `/request-changes`, `/reject` | A | review queue |
| GET `/api/pricing/quote`; GET/PUT `/api/courses/{id}/price`; GET/PUT `/api/admin/pricing` | U / O | pricing |
| `/api/my-playlists/**`, `/api/playlists/{id}`, `/api/profiles/{username}/playlists` | U / P | playlists and favorites (`/favorites/ids` feeds the hearts on cards) |

### entitlement
| Method and path | Auth | Purpose |
|---|---|---|
| GET `/api/learn` | U | my purchased courses |
| GET `/api/learn/{courseId}` | U | the course for someone who may watch it (404 otherwise) |
| GET `/api/learn/{courseId}/lessons/{lessonId}/video` | U | the video (full) |
| PUT `/api/learn/{courseId}/lessons/{lessonId}/progress` | U | save position or completion |
| GET/POST/DELETE `/api/admin/access` | A | manual grants |

### communication
| Method and path | Auth | Purpose |
|---|---|---|
| GET `/api/notifications`; GET `/api/notifications/unread-count` | U | my notifications, the bell badge |
| PUT `/api/notifications/read`; PUT `/api/notifications/{id}/read` | U | mark all or one as read |

Kinds: `PURCHASE_COMPLETED`, `SALE_MADE`, `COURSE_RATED`, `COURSE_APPROVED`, `COURSE_CHANGES_REQUESTED`, `COURSE_REJECTED`.

### commerce and paymentfinance
| Method and path | Auth | Purpose |
|---|---|---|
| POST `/api/courses/{id}/wallet-purchase` | U | buy from the deposit wallet (201) |
| POST `/api/courses/{id}/orders`; GET `/api/orders/{id}`; POST `.../{id}/check` | U | bank flow |
| POST `/api/payments/saman/callback` | P | bank return (form post) |
| GET `/api/wallet`; POST `/api/wallet/topups`; POST `/api/wallet/withdrawals` | U | wallet |
| `/api/admin/finance/**` (sales, refunds, review queue, payouts, limits) | O | finance desk |
| GET `/api/admin/finance/reports/{daily,liability,orders,refunds,withdrawals,ledger,sellers}` | O | read-only finance reports, summed from the ledger (see [../08-finance-panel.md](../08-finance-panel.md)) |
| `/api/mock-gateway/{token}`, `/pay`, `/cancel` | U | dev bank page |

## Testing

`mvn verify` runs unit and integration tests against a real PostgreSQL (`compose.yaml`, port 5433). Flow tests
(for example `CheckoutFlowTest`, `CourseRemovalFlowTest`) drive the controllers end to end with a fake video host
and the mock gateway. When you add behavior, add a flow test next to the existing ones.
