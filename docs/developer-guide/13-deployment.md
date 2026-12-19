# 13. Deployment (server and domain)

Status: **prepared, not yet run on a real server.** The Dockerfiles and `compose.prod.yaml` could not be built in the
assistant's workspace (no Maven repository access there), so the first build on the server is the first test. Expect to
fix small things. Payment on a server stays `none` (buying off) until the Saman contract exists.

## Decision (owner, 2026-12-19): one VPS to start, migrate step by step later
The database, backend and site all run on one VPS with `compose.prod.yaml`. Moving a service to its own host later (managed database, Liara, Arvan storage) only changes the environment variables, because the images stay the same. Both shapes:

| Option | Fit |
|---|---|
| **One VPS** with `compose.prod.yaml` (this repo) | Simplest; one machine runs database, backend and site. You do backups and updates. |
| **Liara PaaS + Liara DBaaS** (the cost model in the project) | Backend and frontend as two apps from the two Dockerfiles, database as a managed service. Less server work, more monthly cost. |

## What is in the repo
- `backend/Dockerfile`: builds the jar and runs it as a non-root user. It sets `SERVER_ADDRESS=0.0.0.0`, `COOKIE_SECURE=true`, `MSI_FORWARD_HEADERS=native`.
- `frontend/Dockerfile` + `frontend/nginx.conf`: builds the site, serves it, and passes `/api` to the backend (so browser and API share one origin; cookies and CSRF need that).
- `compose.prod.yaml`: PostgreSQL 17, backend, site on `127.0.0.1:8080`.
- `.env.prod` (never committed): the values below.

## Steps on a VPS
1. **Domain and DNS.** Buy the domain, add an `A` record (and `www`) to the server's IP.
2. **Server.** Linux with Docker and the compose plugin; open ports 22, 80, 443 only.
3. **Code.** `git clone` the repo and check out the release branch (never work on `main` on the server).
4. **Secrets.** Create `.env.prod`:
   ```
   DB_PASSWORD=<long random>
   MSI_PUBLIC_URL=https://your-domain.ir
   MSI_PAYMENT_GATEWAY=none
   MSI_BANK_DATA_KEY=<openssl rand -base64 32>   # keep a copy; losing it loses saved bank numbers
   MSI_VIDEO_STORAGE=arvan
   ARVAN_API_KEY=<machine-user key>
   MSI_API_DOCS=false
   ```
5. **Start.** `docker compose -f compose.prod.yaml --env-file .env.prod up -d --build`. Flyway creates the schema on first start. Check `curl http://127.0.0.1:8080/actuator/health`.
6. **HTTPS.** Put a proxy on the host in front of `127.0.0.1:8080` (Caddy gets a certificate by itself: `your-domain.ir { reverse_proxy 127.0.0.1:8080 }`; nginx with certbot works too). It must send `X-Forwarded-Proto`.
7. **First accounts.** Register, then give your phone the OWNER role directly in the database (there is no screen for it): `UPDATE identity.user_account SET staff_role = 'OWNER' WHERE phone = '...';`.
8. **Backups.** Daily `docker compose exec -T postgres pg_dump -U msi msi | gzip > backup-$(date +%F).sql.gz`, copied off the server. Test a restore once. Videos live on Arvan; `storage` volume holds only local files such as covers.
9. **Update.** `git pull && docker compose -f compose.prod.yaml --env-file .env.prod up -d --build`. A new Flyway migration runs on start; take a backup first.

## Before the first public visitor
- Arvan: real upload and playback tested (open item: new 720p uploads).
- `COOKIE_SECURE=true` (set by the image) and HTTPS working; log in over HTTPS.
- Swagger off (`MSI_API_DOCS=false`) or only reachable by staff.
- Licences and the payment contract are outside this repo (see `docs/06-mvp-checklist.md`).
