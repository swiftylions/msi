# Frontend

React 19, TypeScript, Vite 8, Tailwind CSS 4, react-router 8, Vitest + Testing Library, lucide-react icons,
GSAP (lazy, reveal animations only), `vite-plugin-pwa`. Source in `frontend/src`.

## Layout

```
src/
  App.tsx          routes (lazy where heavy)
  main.tsx         entry
  index.css        Tailwind + design tokens (colors, .link pill, brand glow); dark theme
  shared/          cross-feature pieces: AppShell (sidebar), Modal, VideoPlayer, api, useLoad,
                   i18n (tr(fa, en)), theme, toast, InstallPrompt (PWA), useReveal
  features/<name>/ one folder per feature: screens, small components, types, tests
```

Rules: put a screen in `features/<name>`; share only what two features really use (`shared/`). Brand colors come
from tokens in `index.css`, never raw hex in components. Layout uses grid/flex.

## Routes (`App.tsx`)

| Path | Screen | Feature |
|---|---|---|
| `/` | Catalog | catalog |
| `/courses/:id` | CoursePage: info, curriculum, **the player** (owners watch here), buy | catalog |
| `/learn/:id` | redirects to `/courses/:id` (old links) | |
| `/account` | account home, sign in/up | auth |
| `/account/profile` | ProfileForm (set the username here) | profile |
| `/account/courses/purchased`, `/uploaded`, `/uploaded/:id`, `/trash` | my learning, my teaching, editor, trash | learn, courses |
| `/account/playlists`, `/account/playlists/:id`, `/playlists/:id` | playlists (own and shared) | playlists |
| `/account/wallet` | wallet and top-up | wallet |
| `/account/notifications` | notification list (the bell in the menu shows the unread count) | notifications |
| `/checkout/orders/:id` | bank order status | checkout |
| `/admin`, `/admin/reviews`, `/admin/courses` (owner: delete for good, one or many), `/admin/ratings`, `/admin/users`, `/admin/suspensions`, `/admin/access`, `/admin/accounting`, `/admin/finance`, `/admin/finance/reports`, `/admin/categories`, `/admin/video` | admin pages (the last four are owner only) | admin, review, pricing, wallet, finance |
| `/:username` | public profile | profile |

The sidebar (`shared/AppShell.tsx`) builds its groups from a list; admin sub-groups come from
`features/admin/adminMenu.ts`. Group headings only open and close; leaves are the links.

Reviews and stars live in `catalog/Stars.tsx` and `catalog/Ratings.tsx`; the heart on a course card is
`playlists/HeartButton.tsx` (`useFavorites`). Charts for the finance reports are drawn by `shared/charts.tsx`
(small SVG, no chart library); months and years are Persian, computed in `finance/series.ts` from the daily rows.

## Talking to the backend

- **Reading:** `useLoad<T>(url)` returns `{status, data, url, reload}`; `status` is the HTTP status (0 if the request failed), so the
  screen can tell 200 from 404 (not mine) from 401. Call `reload()` after a change that affects it.
- **Writing:** `send('POST'|'PUT'|'DELETE', url, body)` from `shared/api.ts`. It adds the CSRF header, fetching a
  token first if there is none. Uploads that need progress use `csrfHeader()`.
- **Auth state:** `features/auth/api.ts` dispatches the `msi:auth-changed` event after login, register and
  logout; `AppShell` refetches `/api/auth/me` on that event and on route change, so the menu refreshes.
- There is no global store (no Redux): state is local to screens plus `useLoad`. Moving to RTK Query is a
  possible later step (`docs/03-PLAN.md`).

## The course page and the player

`catalog/CoursePage.tsx` loads `/api/catalog/{id}` (public data), `/api/my-courses/{id}` (am I the teacher?) and
`/api/learn/{id}` (may I watch?). From these:

- **may watch** (bought, teacher, staff): every lesson in `Curriculum` is a play button; the video comes from
  `/api/learn/{id}/lessons/{lessonId}/video`; `learn/useProgress.ts` resumes the position, saves every 15 s and on
  end, and counts finished lessons.
- **may not:** only lessons marked *preview* are buttons (`/api/catalog/{id}/lessons/{lessonId}/preview`); other lessons
  are plain titles with a lock icon and **no link to any file**. The public catalog JSON has no video address at all.
- `shared/VideoPlayer.tsx`: native `<video>` with a quality menu from `{qualities}`; on an error it falls back to a
  lower quality. The quality menu is hidden while the video itself is in native full screen.

`checkout/BuyButton.tsx` checks the wallet; if short it opens `wallet/TopupDialog.tsx` (modal), then a confirm
modal, then `POST /api/courses/{id}/wallet-purchase`; on success it calls `onBought` so the page reloads access.

## Internationalization and theme

`tr('فارسی', 'English')` returns the active language; Persian is the default and RTL. Light and dark follow
`shared/theme.tsx`. Strings are inline for now; a JSON-per-language rework is queued.

## PWA

`vite.config.ts` registers the service worker (auto update). `/api` and `/actuator` are never served from cache
(`NetworkOnly`). The icons in `public/icons` are placeholders. `shared/InstallPrompt.tsx` offers installation.

## Tests

`npm test` (Vitest, jsdom). Tests sit next to the code (`*.test.tsx`). Mock `fetch` with `vi.stubGlobal`; see
`checkout/checkout.test.tsx` for the pattern (including the CSRF cookie).
