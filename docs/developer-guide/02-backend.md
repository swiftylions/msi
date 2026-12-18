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
| `education` | courses, chapters, lessons, covers, video upload/playback (Arvan), watch progress, trash/archive/suspension |
| `marketplace` | publication and review (`CourseListing`), catalog, pricing, playlists |
| `entitlement` | who may watch what, the learning (player) endpoints, manual grants |
| `commerce` | orders and the purchase flow (`CheckoutService`), refunds, the finance desk |
| `paymentfinance` | gateway interface, payment attempts, ledger, wallet, top-ups, withdrawals |
| `communication` | empty placeholder |

```mermaid
flowchart TD
  commerce --> paymentfinance
  commerce --> entitlement
  commerce --> marketplace
  commerce --> education
  commerce --> identity
  entitlement --> marketplace
  entitlement --> education
  entitlement --> identity
  marketplace --> education
  marketplace --> identity
  education --> identity
  paymentfinance --> identity
```

Arrows point from the caller to the service it calls. The graph is acyclic and must stay so. When a lower
module needs something from a higher one, it declares an interface (a *port*) and the higher module implements it:

| Port (declared in) | Implemented in | Why |
|---|---|---|
| `education.CourseListingLifecyclePort` | `marketplace.MarketplaceCourseListingLifecycle` | education removes a course; marketplace must drop its listing, price, playlist items |
| `marketplace.PurchasedCoursesPort` | `entitlement.PurchasedCourses` | the "purchased" playlist reads entitlements |
| `paymentfinance.PaymentGateway` | `MockSepGateway` / `SepGateway` | commerce does not care which bank |

## Security

All rules in `identity/infrastructure/SecurityConfig.java`:

- **Fail closed:** anything not listed there needs a session (`anyRequest().authenticated()`).
- Public: `/actuator/health`, register, login, the Saman callback, the public catalog, profiles, shared playlists, categories, site mode.
- `/api/admin/**` needs `ADMIN` or `OWNER`; finance, video settings, pricing writes, and permanent course delete need `OWNER`.
- **Session cookie + CSRF** (`XSRF-TOKEN` cookie, `X-XSRF-TOKEN` header). The bank callback is exempt because it is a form post from another site.
- Login throttle: 5 tries per 15 minutes (`LoginThrottle`, in memory).
- `ActiveAccountFilter` ends the session of a suspended account on its next request.
- Ownership is checked in the service, not in the URL. Most "not yours" answers are **404**, not 403, so that nothing leaks.
- Public JSON never contains a phone number.

## Video

`education.application.VideoHost` is the port; `ArvanVideoHost` (real) and `FakeArvanApi` (tests/dev) implement it.
Upload: the editor PUTs an MP4 to `/api/courses/{id}/lessons/{lessonId}/video`; the backend stores it in the
teacher's Arvan channel. Playback: `Playback(file, link, qualities[])`; the player asks `?as=json` and gets
`{mp4, qualities:[{height,url}]}`. The link is signed and short-lived. A signed link cannot prevent a download
by a determined viewer; real mitigations are short lifetimes and the IP lock (admin option on `/admin/video`).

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
| GET `/api/profiles/{username}` | P | public profile |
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
| GET `/api/categories` | P | categories |
| GET `/api/admin/courses`; POST `/api/admin/courses/{id}/suspend` | A | manage |
| GET `/api/admin/suspensions`; POST `.../{id}/lift`, `.../{id}/request-changes` | A | suspended courses |
| DELETE `/api/admin/suspensions/{id}`, `/api/admin/courses/{id}` | O | permanent delete (also removes the video from Arvan) |
| GET/PUT `/api/admin/video-settings` | O | Arvan settings |

### marketplace
| Method and path | Auth | Purpose |
|---|---|---|
| GET `/api/catalog`, `/api/catalog/{id}`, `/{id}/cover`, `/{id}/lessons/{lessonId}/preview` | P | public catalog, previews only |
| GET `/api/my-courses`, `/api/my-courses/{id}`; POST `.../{id}/submit` | U | my courses, send for review |
| GET `/api/admin/reviews`; POST `.../{id}/approve`, `/request-changes`, `/reject` | A | review queue |
| GET `/api/pricing/quote`; GET/PUT `/api/courses/{id}/price`; GET/PUT `/api/admin/pricing` | U / O | pricing |
| `/api/my-playlists/**`, `/api/playlists/{id}`, `/api/profiles/{username}/playlists` | U / P | playlists and favorites |

### entitlement
| Method and path | Auth | Purpose |
|---|---|---|
| GET `/api/learn` | U | my purchased courses |
| GET `/api/learn/{courseId}` | U | the course for someone who may watch it (404 otherwise) |
| GET `/api/learn/{courseId}/lessons/{lessonId}/video` | U | the video (full) |
| PUT `/api/learn/{courseId}/lessons/{lessonId}/progress` | U | save position or completion |
| GET/POST/DELETE `/api/admin/access` | A | manual grants |

### commerce and paymentfinance
| Method and path | Auth | Purpose |
|---|---|---|
| POST `/api/courses/{id}/wallet-purchase` | U | buy from the deposit wallet (201) |
| POST `/api/courses/{id}/orders`; GET `/api/orders/{id}`; POST `.../{id}/check` | U | bank flow |
| POST `/api/payments/saman/callback` | P | bank return (form post) |
| GET `/api/wallet`; POST `/api/wallet/topups`; POST `/api/wallet/withdrawals` | U | wallet |
| `/api/admin/finance/**` (sales, refunds, review queue, payouts, limits) | O | finance desk |
| `/api/mock-gateway/{token}`, `/pay`, `/cancel` | U | dev bank page |

## Testing

`mvn verify` runs unit and integration tests against a real PostgreSQL (`compose.yaml`, port 5433). Flow tests
(for example `CheckoutFlowTest`, `CourseRemovalFlowTest`) drive the controllers end to end with a fake video host
and the mock gateway. When you add behavior, add a flow test next to the existing ones.
