#!/usr/bin/env bash
# Runs ON THE SERVER. Dumps the database to a gzip file and prints its path. Keeps the newest BACKUP_KEEP files.
# Used by deploy/deploy.sh before every deploy and by cron once a day (set up by deploy/setup-vps.sh).
# The backup stays on the same server until you copy it somewhere else: that part is still open (see docs/developer-guide/13-deployment.md).
set -euo pipefail
cd "$(dirname "$0")/.."

DIR=${BACKUP_DIR:-$HOME/msi-backups}
KEEP=${BACKUP_KEEP:-14}
ENV_FILE=${ENV_FILE:-.env.prod}
mkdir -p "$DIR"
chmod 700 "$DIR"

file="$DIR/msi-$(date +%F-%H%M%S).sql.gz"
if ! docker compose -f compose.prod.yaml --env-file "$ENV_FILE" exec -T postgres pg_dump -U msi msi | gzip > "$file.tmp"; then
  rm -f "$file.tmp"
  echo "pg_dump failed" >&2
  exit 1
fi
gzip -t "$file.tmp" && [ -s "$file.tmp" ] || { rm -f "$file.tmp"; echo "backup file is empty or broken" >&2; exit 1; }
mv "$file.tmp" "$file"

# shellcheck disable=SC2012
ls -1t "$DIR"/msi-*.sql.gz | tail -n +"$((KEEP + 1))" | xargs -r rm --
echo "$file"
