#!/usr/bin/env bash
# Runs ON THE SERVER. Takes the release branch (default: main) from GitHub and deploys it.
#   deploy/deploy.sh             deploy what is new on origin/main
#   deploy/deploy.sh --dry-run   only show what would happen
#   deploy/deploy.sh --force     rebuild even if nothing is new
# From your own computer use scripts/deploy-remote.sh (it runs this over ssh).
#
# Order: lock -> fetch -> database backup -> update code -> build and start -> health check.
# If the health check fails the previous commit is started again.
# A rollback restores the CODE only: Flyway migrations are forward-only, so the database stays as the new
# version left it. The backup taken in step 3 is the way back for the data (see docs/developer-guide/13-deployment.md).
set -euo pipefail
cd "$(dirname "$0")/.."

BRANCH=${DEPLOY_BRANCH:-main}
ENV_FILE=${ENV_FILE:-.env.prod}
HEALTH_URL=${HEALTH_URL:-http://127.0.0.1:8080/actuator/health}
HEALTH_WAIT=${HEALTH_WAIT:-180}
DEPLOY_LOG=${DEPLOY_LOG:-$HOME/msi-deploy.log}
MIGRATIONS=backend/src/main/resources/db/migration

dry=0
force=0
for a in "$@"; do
  case $a in
    --dry-run) dry=1 ;;
    --force) force=1 ;;
    *) echo "unknown option: $a (use --dry-run or --force)" >&2; exit 2 ;;
  esac
done

log() { printf '[deploy %s] %s\n' "$(date +%H:%M:%S)" "$*"; }
die() { log "ERROR: $*" >&2; exit 1; }
compose() { docker compose -f compose.prod.yaml --env-file "$ENV_FILE" "$@"; }
running() { [ -n "$(compose ps --status running -q backend 2>/dev/null)" ]; }
healthy() {
  local waited=0 body
  while [ "$waited" -lt "$HEALTH_WAIT" ]; do
    body=$(curl -fsS --max-time 5 "$HEALTH_URL" 2>/dev/null || true)
    if grep -q '"status":"UP"' <<<"$body"; then return 0; fi
    sleep 3; waited=$((waited + 3))
  done
  return 1
}

# 1. Only one deploy at a time.
exec 9>"${TMPDIR:-/tmp}/msi-deploy.lock"
flock -n 9 || die "another deploy is already running"

[ -f "$ENV_FILE" ] || die "$ENV_FILE is missing (create it from deploy/env.prod.example)"
if ! git diff --quiet || ! git diff --cached --quiet; then die "the server's clone has local changes; the server must not be edited by hand"; fi

# 2. What is new.
git fetch --quiet origin "+refs/heads/$BRANCH:refs/remotes/origin/$BRANCH" || die "cannot reach GitHub (deploy key? network?)"
prev=$(git rev-parse HEAD)
new=$(git rev-parse "origin/$BRANCH")
if [ "$prev" = "$new" ] && [ "$force" = 0 ] && running; then
  log "already running $(git rev-parse --short HEAD) = origin/$BRANCH. Nothing to do."
  exit 0
fi
log "current $(git rev-parse --short "$prev") -> new $(git rev-parse --short "$new") (origin/$BRANCH)"
git --no-pager log --oneline -20 "$prev..$new" | sed 's/^/    /' || true
if [ "$prev" != "$new" ]; then
  migs=$(git diff --name-only "$prev" "$new" -- "$MIGRATIONS" | sed 's#.*/##')
  [ -z "$migs" ] || log "NEW DATABASE MIGRATIONS (run on start, cannot be undone by rollback): $(echo "$migs" | tr '\n' ' ')"
fi
if [ "$dry" = 1 ]; then log "dry run: stopping here."; exit 0; fi

# 3. Backup before anything changes (skipped on the very first deploy, when no database exists yet).
backup=""
if running; then
  backup=$(deploy/backup.sh) || die "backup failed; nothing was changed"
  log "backup: $backup"
else
  log "no running database yet: skipping backup"
fi

# 4. Update the code to exactly what is on GitHub.
git checkout -q "$BRANCH" 2>/dev/null || git checkout -q -B "$BRANCH" "origin/$BRANCH"
git reset -q --hard "origin/$BRANCH"

rollback() {
  if [ "$prev" = "$new" ]; then die "failed, and there is no earlier version to go back to"; fi
  log "ROLLING BACK to $(git rev-parse --short "$prev")"
  git reset -q --hard "$prev"
  compose up -d --build --remove-orphans || true
  if healthy; then
    log "rolled back; the old version is running again."
    [ -z "$backup" ] || log "if a new migration already changed the database, restore with: $backup"
  else
    log "ROLLBACK ALSO FAILED. The site is down. Read: docker compose -f compose.prod.yaml logs --tail 100" >&2
  fi
  echo "$(date -Is) FAILED $new (rolled back to $prev)" >> "$DEPLOY_LOG"
  exit 1
}

# 5. Build and start; 6. wait until the backend answers.
log "building and starting (the first build takes a few minutes)..."
compose up -d --build --remove-orphans || rollback
log "waiting for the backend (up to ${HEALTH_WAIT}s)..."
healthy || { compose logs --tail 40 backend || true; rollback; }

docker image prune -f >/dev/null 2>&1 || true
echo "$(date -Is) OK $new" >> "$DEPLOY_LOG"
log "DONE: $(git rev-parse --short HEAD) is live."
