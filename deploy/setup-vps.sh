#!/usr/bin/env bash
# ONE-TIME preparation of a fresh server. Run as root on Ubuntu 24.04 (the repo is private and not cloned yet, so copy this
# file over first):
#   scp deploy/setup-vps.sh root@SERVER_IP:
#   ssh root@SERVER_IP 'DOMAIN=example.ir bash setup-vps.sh'
# Safe to run again: every step checks first. The first run stops after printing a deploy key; add it to GitHub, then run again.
# Optional: REGISTRY_MIRROR=https://... (a Docker Hub mirror, for servers where Docker Hub is blocked), REPO=git@github.com:OWNER/REPO.git
set -euo pipefail

DOMAIN=${DOMAIN:?set DOMAIN, e.g. DOMAIN=example.ir}
REPO=${REPO:-git@github.com:swiftylions/msi.git}
APP_DIR=${APP_DIR:-/opt/msi}
APP_USER=deploy

say() { printf '\n== %s\n' "$*"; }
[ "$(id -u)" = 0 ] || { echo "run as root" >&2; exit 1; }
# shellcheck disable=SC1091
. /etc/os-release
[ "${ID:-}" = ubuntu ] || { echo "this script is written for Ubuntu 24.04 (found ${PRETTY_NAME:-unknown})" >&2; exit 1; }

say "1. Packages (git, docker, compose, caddy, firewall)"
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get install -y -qq git curl ufw ca-certificates docker.io docker-compose-v2 caddy util-linux >/dev/null
systemctl enable --now docker >/dev/null

if [ -n "${REGISTRY_MIRROR:-}" ] && [ ! -f /etc/docker/daemon.json ]; then
  say "1b. Docker Hub mirror: $REGISTRY_MIRROR"
  printf '{ "registry-mirrors": ["%s"] }\n' "$REGISTRY_MIRROR" > /etc/docker/daemon.json
  systemctl restart docker
fi

say "2. Firewall: only 22, 80, 443"
ufw allow OpenSSH >/dev/null
ufw allow 80/tcp >/dev/null
ufw allow 443/tcp >/dev/null
ufw --force enable >/dev/null

say "3. User '$APP_USER' (can run docker, can ssh in with your key)"
id "$APP_USER" >/dev/null 2>&1 || useradd --create-home --shell /bin/bash "$APP_USER"
usermod -aG docker "$APP_USER"
home=$(getent passwd "$APP_USER" | cut -d: -f6)
install -d -m 700 -o "$APP_USER" -g "$APP_USER" "$home/.ssh"
if [ -f /root/.ssh/authorized_keys ] && [ ! -f "$home/.ssh/authorized_keys" ]; then
  install -m 600 -o "$APP_USER" -g "$APP_USER" /root/.ssh/authorized_keys "$home/.ssh/authorized_keys"
fi
install -d -o "$APP_USER" -g "$APP_USER" "$APP_DIR"

say "4. Read-only key so this server can pull the private repo"
key="$home/.ssh/msi_deploy_key"
if [ ! -f "$key" ]; then
  sudo -u "$APP_USER" ssh-keygen -q -t ed25519 -N '' -C "msi-deploy@$DOMAIN" -f "$key"
fi
if ! grep -q 'msi_deploy_key' "$home/.ssh/config" 2>/dev/null; then
  printf 'Host github.com\n  IdentityFile %s\n  IdentitiesOnly yes\n' "$key" >> "$home/.ssh/config"
  chown "$APP_USER:$APP_USER" "$home/.ssh/config"; chmod 600 "$home/.ssh/config"
fi
if ! grep -q '^github.com' "$home/.ssh/known_hosts" 2>/dev/null; then
  ssh-keyscan -t ed25519 github.com >> "$home/.ssh/known_hosts" 2>/dev/null
  chown "$APP_USER:$APP_USER" "$home/.ssh/known_hosts"
  echo "GitHub host key taken on first contact. Compare with https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/githubs-ssh-key-fingerprints :"
  ssh-keygen -lf "$home/.ssh/known_hosts" | grep github.com || true
fi

if ! sudo -u "$APP_USER" git ls-remote "$REPO" HEAD >/dev/null 2>&1; then
  echo
  echo "STOP HERE. Add this public key on GitHub: repository > Settings > Deploy keys > Add (leave 'Allow write access' OFF):"
  echo
  cat "$key.pub"
  echo
  echo "Then run this script again (same command)."
  exit 0
fi

say "5. Code (branch main) in $APP_DIR"
if [ ! -d "$APP_DIR/.git" ]; then
  sudo -u "$APP_USER" git clone --branch main "$REPO" "$APP_DIR"
fi

say "6. Secrets file $APP_DIR/.env.prod"
env_file="$APP_DIR/.env.prod"
if [ ! -f "$env_file" ]; then
  sed -e "s#^DB_PASSWORD=.*#DB_PASSWORD=$(openssl rand -hex 24)#" \
      -e "s#^MSI_PUBLIC_URL=.*#MSI_PUBLIC_URL=https://$DOMAIN#" \
      -e "s#^MSI_BANK_DATA_KEY=.*#MSI_BANK_DATA_KEY=$(openssl rand -base64 32)#" \
      "$APP_DIR/deploy/env.prod.example" > "$env_file"
  chown "$APP_USER:$APP_USER" "$env_file"; chmod 600 "$env_file"
  echo "Created. COPY MSI_BANK_DATA_KEY somewhere safe off this server: losing it loses saved bank numbers."
  echo "Still empty: ARVAN_API_KEY, SMSIR_API_KEY, SMSIR_LINE_NUMBER. Fill them with: nano $env_file"
else
  echo "exists, not touched"
fi

say "7. HTTPS (Caddy gets and renews the certificate by itself; the DNS A record for $DOMAIN must already point here)"
sed "s#__DOMAIN__#$DOMAIN#g" "$APP_DIR/deploy/Caddyfile.example" > /etc/caddy/Caddyfile
systemctl reload caddy || systemctl restart caddy

say "8. Daily database backup at 03:30"
printf '30 3 * * * %s cd %s && ./deploy/backup.sh >> %s/msi-backup.log 2>&1\n' "$APP_USER" "$APP_DIR" "$home" > /etc/cron.d/msi-backup
chmod 644 /etc/cron.d/msi-backup

say "READY. Next:"
echo "  1) fill ARVAN_API_KEY, SMSIR_API_KEY and SMSIR_LINE_NUMBER in $env_file"
echo "  2) first deploy:  ssh $APP_USER@SERVER_IP '$APP_DIR/deploy/deploy.sh'"
echo "  3) from now on, from your own computer:  scripts/deploy-remote.sh"
echo "  4) give your phone the OWNER role once (docs/developer-guide/13-deployment.md, step 'First accounts')"
