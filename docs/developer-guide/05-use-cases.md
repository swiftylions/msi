# Use cases

Actors: **Visitor** (not signed in), **User** (every signed-in account; buys and teaches), **Admin**, **Owner**
(site owner; everything an admin can do plus money and permanent deletion).

```mermaid
flowchart LR
  V([Visitor]) --> a1(Browse catalog) & a2(Watch a preview lesson) & a3(Register / sign in)
  U([User]) --> b1(Top up wallet) & b2(Buy a course) & b3(Watch an owned course) & b4(Save to playlist / favorites)
  U --> c1(Create a course) & c2(Upload lesson videos) & c3(Submit for review) & c4(Archive / trash a course)
  A([Admin]) --> d1(Review queue) & d2(Suspend a course or account) & d3(Grant access by hand)
  O([Owner]) --> e1(Finance desk: refunds, payouts) & e2(Pricing and commission) & e3(Video settings) & e4(Delete any course for good)
  O --> e5(Finance reports) & e6(Edit course categories)
  U --> b5(Rate and review a bought course) & b6(See notifications)
  A --> d4(Remove a rating)
```

| Use case | Who | Screen | Endpoint(s) | Main rules |
|---|---|---|---|---|
| Register / sign in | Visitor | `/account` | `POST /api/auth/register`, `/login` | phone + password; 5 tries per 15 min |
| Set username | User | `/account/profile` | `PUT /api/profile` | needed before uploading a course |
| Browse and search | Visitor | `/` | `GET /api/catalog` | only published, visible courses |
| Preview a lesson | Visitor | `/courses/:id` | `GET /api/catalog/{id}/lessons/{l}/preview` | only lessons marked preview |
| Top up | User | `/account/wallet` or buy dialog | `POST /api/wallet/topups` | up to the configured maximum |
| Buy | User | `/courses/:id` | `POST /api/courses/{id}/wallet-purchase` | from deposit wallet; one purchase per course |
| Watch | User with access | `/courses/:id` | `GET /api/learn/{id}...` | see access rule in [04-flows.md](04-flows.md) |
| Playlists, favorites | User | `/account/playlists` | `/api/my-playlists/**` | favorites and purchased are private by default |
| Create and edit a course | User | `/account/courses/uploaded/:id` | `/api/courses/**` | locked while in review or published |
| Upload a video | User | same editor | `PUT .../lessons/{l}/video` | MP4 to the teacher's Arvan channel |
| Submit for review | User | editor | `POST /api/my-courses/{id}/submit` | completeness checks (see flows) |
| Archive | User | `/account/courses/uploaded` | `POST /api/courses/{id}/archive` | published courses only; buyers keep access |
| Trash and restore | User | `/account/courses/trash` | `/api/my-courses/trash/**` | never-published courses; auto purge after 30 days |
| Review | Admin | `/admin/reviews` | `/api/admin/reviews/**` | an admin cannot review their own course; the owner can |
| Suspend course | Admin | `/admin/courses`, `/admin/suspensions` | `/api/admin/courses/{id}/suspend`... | an admin cannot suspend their own course |
| Suspend account | Admin | `/admin/users` | `/api/admin/users/{id}/suspend` | ends the session on the next request |
| Grant access | Admin | `/admin/access` | `/api/admin/access` | entitlement `ADMIN_GRANT` |
| Refund, payouts, limits | Owner | `/admin/finance` | `/api/admin/finance/**` | refund = whole order, in one transaction |
| Pricing | Owner | `/admin/accounting` | `/api/admin/pricing` | percentages in basis points |
| Delete any course for good | Owner | `/admin/courses` (one or many) | `DELETE /api/admin/courses/{id}` | buyers are paid back from the seller, access ends, videos removed from Arvan |
| Rate and review | User with access | `/courses/:id` | `PUT /api/my-ratings/{id}`, `PUT /api/rating-votes/{id}` | one rating per course; helpful thumbs on reviews |
| Remove a rating | Admin | `/admin/ratings` | `DELETE /api/admin/ratings/{id}` | hidden, not erased; a reason is kept |
| Notifications | User | `/account/notifications` | `/api/notifications/**` | purchase, sale, rating, review result |
| Finance reports | Owner | `/admin/finance/reports` | `/api/admin/finance/reports/**` | read-only, from the ledger; CSV per table |
| Edit categories | Owner | `/admin/categories` | `/api/admin/categories/**`, `/api/admin/category-groups/**` | delete only removes the tag from courses |
| Arvan settings | Owner | `/admin/video` | `/api/admin/video-settings` | IP lock option |

Staff roles are set by hand in the database for now (`identity.user_account`, see `StaffRole`).
