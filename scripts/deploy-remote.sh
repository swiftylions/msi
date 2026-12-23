#!/usr/bin/env bash
# ONE COMMAND from your own terminal: the server takes `main` from GitHub and deploys it.
#   scripts/deploy-remote.sh             deploy
#   scripts/deploy-remote.sh --dry-run   show what would be deployed, change nothing
#   scripts/deploy-remote.sh --force     rebuild even if nothing is new
# Which server: set DEPLOY_HOST=deploy@SERVER_IP, or write it once into the file .deploy-host (not committed).
# The server folder defaults to /opt/msi (DEPLOY_DIR to change). The real work is in deploy/deploy.sh.
set -euo pipefail
cd "$(dirname "$0")/.."

host=${DEPLOY_HOST:-}
[ -n "$host" ] || { [ -f .deploy-host ] && host=$(head -n1 .deploy-host); }
[ -n "$host" ] || { echo "error: set DEPLOY_HOST=deploy@SERVER_IP or write it into .deploy-host" >&2; exit 1; }
dir=${DEPLOY_DIR:-/opt/msi}

args=""
for a in "$@"; do args+=" $(printf '%q' "$a")"; done
exec ssh -t -o ServerAliveInterval=30 "$host" "cd $(printf '%q' "$dir") && ./deploy/deploy.sh$args"
