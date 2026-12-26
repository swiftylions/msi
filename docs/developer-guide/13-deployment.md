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

## One-command deploy (owner decision, 2026-12-23: the server follows `main`)
From your own terminal: **`scripts/deploy-remote.sh`**. It connects to the server over ssh and runs `deploy/deploy.sh` there, which:
1. takes a lock (one deploy at a time) and refuses to run if the server's clone was edited by hand;
2. fetches `origin/main` and prints the new commits, and a warning if there are new database migrations;
3. backs up the database (`deploy/backup.sh`, gzip in `~/msi-backups`, newest 14 kept);
4. resets the clone to `origin/main`, then `docker compose up -d --build`;
5. waits until `/actuator/health` says `UP` (up to 180 s);
6. if it never does, starts the previous commit again and exits with an error.

Options: `--dry-run` (show what would happen), `--force` (rebuild even if nothing is new). The server address comes from `DEPLOY_HOST=deploy@SERVER_IP` or from a file `.deploy-host` (ignored by git).

**Rollback restores the code only.** Flyway migrations only go forward, so after a failed deploy that already ran a migration the old code may not work with the new schema. The script then prints the backup file; restoring it is a manual step (`gunzip -c FILE | docker compose -f compose.prod.yaml --env-file .env.prod exec -T postgres psql -U msi msi`, on an empty database). Test a restore once before the real launch.

**One-time server setup:** `deploy/setup-vps.sh` (Ubuntu 24.04, as root; usage at the top of the file). It installs Docker, Caddy (HTTPS) and the firewall (22, 80, 443), creates the `deploy` user, creates a read-only deploy key for the private repo (you add it on GitHub, then run the script again), clones the repo, writes `.env.prod` with generated secrets, and sets up the daily backup. It stops and tells you what to do at each point that needs you.

**What was tested and what was not.** Tested here with a fake GitHub and fake `docker`/`curl` (`deploy/test-deploy.sh`): first deploy, nothing new, new commit with migration warning and backup, dry run, broken release with rollback, refusal on a dirty clone; `shellcheck` is clean; `compose.prod.yaml` passes `docker compose config`. **Not tested:** a real Docker build, a real server, `setup-vps.sh`, real GitHub access, real HTTPS. Expect small fixes on the first real run.

**Not built yet (needs the owner):** copying backups off the server (a backup on the same disk does not survive losing the server); where to deploy from when `main` is a release only (today every push to `main` is deployed only when you run the command, never automatically).

## Choosing the server (open: provider, location, domain)
- Needs: Ubuntu 24.04, a public IPv4, ssh access with your key, a domain whose `A` record points to it. The server builds the images itself (Maven and Vite), so memory matters: 4 GB RAM is a rough guess, not a measurement. Measure on the first deploy.
- **Docker Hub may be blocked from Iranian servers** (pulls fail with 403; one source from 2024, not verified for 2026). If the server is in Iran, `postgres`, `maven`, `eclipse-temurin`, `node` and `nginx` images must come through a mirror: run `REGISTRY_MIRROR=https://<mirror> bash setup-vps.sh`. Mirrors named in public guides (Liara, Arvan, focker.ir, others) were not tested by us; Maven Central and npm access from Iran is also unverified. Test with `docker pull postgres:17` and `mvn` on the server before anything else.
- Location also touches the licences and payment-gateway rules; that is a question for the lawyer, not decided here.

## What is in the repo
- `backend/Dockerfile`: builds the jar and runs it as a non-root user. It sets `SERVER_ADDRESS=0.0.0.0`, `COOKIE_SECURE=true`, `MSI_FORWARD_HEADERS=native`.
- `frontend/Dockerfile` + `frontend/nginx.conf`: builds the site, serves it, and passes `/api` to the backend (so browser and API share one origin; cookies and CSRF need that).
- `compose.prod.yaml`: PostgreSQL 17, backend, site on `127.0.0.1:8080`.
- `.env.prod` (never committed): the values below.

## Steps on a VPS
1. **Domain and DNS.** Buy the domain, add an `A` record (and `www`) to the server's IP.
2. **Server.** Linux with Docker and the compose plugin; open ports 22, 80, 443 only.
3. **Code.** `deploy/setup-vps.sh` clones the repo into `/opt/msi` (branch `main`). Nothing is ever edited on the server; `deploy/deploy.sh` refuses to run if the clone has local changes.
4. **Secrets.** Create `.env.prod`:
   ```
   DB_PASSWORD=<long random>
   MSI_PUBLIC_URL=https://your-domain.ir
   MSI_PAYMENT_GATEWAY=none
   MSI_BANK_DATA_KEY=<openssl rand -base64 32>   # keep a copy; losing it loses saved bank numbers
   MSI_VIDEO_STORAGE=arvan
   ARVAN_API_KEY=<machine-user key>
   MSI_SMS_PROVIDER=smsir
   SMSIR_API_KEY=<SMS.ir API key>
   SMSIR_TEMPLATE_ID=<approved Verify template ID>
   MSI_API_DOCS=false
   ```
5. **Start.** `docker compose -f compose.prod.yaml --env-file .env.prod up -d --build`. Flyway creates the schema on first start. Check `curl http://127.0.0.1:8080/actuator/health`.
6. **HTTPS.** Put a proxy on the host in front of `127.0.0.1:8080` (Caddy gets a certificate by itself: `your-domain.ir { reverse_proxy 127.0.0.1:8080 }`; nginx with certbot works too). It must send `X-Forwarded-Proto`.
7. **First accounts.** Register, then give your phone the OWNER role directly in the database (there is no screen for it): `UPDATE identity.user_account SET staff_role = 'OWNER' WHERE phone = '...';`.
8. **Backups.** Daily `docker compose exec -T postgres pg_dump -U msi msi | gzip > backup-$(date +%F).sql.gz`, copied off the server. Test a restore once. Videos live on Arvan; `storage` volume holds only local files such as covers.
9. **Update.** From your computer: `scripts/deploy-remote.sh` (see "One-command deploy" below). A new Flyway migration runs on start; the script takes a backup first.

## SMS.ir verification

For production OTP, create and get approval for the verification template in the SMS.ir panel. The Verify endpoint uses that provider-managed template; its text cannot be changed through MSI's SMS text editor. Use SMS.ir's system placeholders `#OTP#`, `#PHONE#` and `#DATE#`. MSI sends the `OTP` parameter; SMS.ir supplies `PHONE` and `DATE`. The website URL field in the panel is not a Verify parameter. Set `SMSIR_API_KEY` and the approved numeric `SMSIR_TEMPLATE_ID` in `.env.prod`. Verify uses service lines, so `SMSIR_LINE_NUMBER` is not required. The branch sends `POST /v1/send/verify` and passes the five-digit code plus the host from `MSI_PUBLIC_URL`.

## Before the first public visitor
- Arvan: real upload and playback tested (open item: new 720p uploads).
- `COOKIE_SECURE=true` (set by the image) and HTTPS working; log in over HTTPS.
- Swagger off (`MSI_API_DOCS=false`) or only reachable by staff.
- Licences and the payment contract are outside this repo (see `docs/06-mvp-checklist.md`).
