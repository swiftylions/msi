#!/usr/bin/env bash
# Tests deploy/deploy.sh with a fake GitHub (a local bare repo) and fake `docker` and `curl`. No server, no network.
#   deploy/test-deploy.sh
# It checks the logic: first deploy, new commit, up-to-date, health failure with rollback, dry run.
# It does NOT test real Docker, real builds or real GitHub.
set -euo pipefail
src=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d)
trap 'rm -rf "$t"' EXIT
export HOME="$t/home" TMPDIR="$t" STATE="$t/state" PATH="$t/bin:$PATH"
mkdir -p "$HOME" "$STATE" "$t/bin"

cat > "$t/bin/docker" <<'EOF'
#!/usr/bin/env bash
echo "docker $*" >> "$STATE/calls"
case " $* " in
  *" ps "*)   [ -f "$STATE/running" ] && echo fakecontainer ;;
  *" up "*)   touch "$STATE/running" ;;
  *" exec "*) echo "-- fake dump" ;;
  *" logs "*) echo "fake log line" ;;
esac
exit 0
EOF
cat > "$t/bin/curl" <<'EOF'
#!/usr/bin/env bash
# healthy unless the commit being served has BREAK in its message
if git log -1 --format=%s | grep -q BREAK; then exit 22; fi
echo '{"status":"UP"}'
EOF
chmod +x "$t/bin/docker" "$t/bin/curl"

# fake GitHub + server clone
git init -q --bare -b main "$t/origin.git"
git clone -q "$t/origin.git" "$t/work" 2>/dev/null
cd "$t/work"
git config user.email t@t; git config user.name t
mkdir -p deploy backend/src/main/resources/db/migration
cp "$src/deploy/deploy.sh" "$src/deploy/backup.sh" deploy/
touch compose.prod.yaml
git add -A; git commit -qm "v1"; git push -q origin main
git clone -q "$t/origin.git" "$t/server"
cd "$t/server"
git config user.email t@t; git config user.name t
echo "DB_PASSWORD=x" > .env.prod          # untracked, like the real one
export HEALTH_WAIT=3

fail() { echo "FAIL: $*"; exit 1; }
ok() { echo "ok: $*"; }
push() { (cd "$t/work" && echo "$1" > "f-$1" && git add -A && git commit -qm "$2" && git push -q origin main); }
head_msg() { git log -1 --format=%s; }

# 1. first deploy: nothing running, clone already at origin/main -> must still start (not "nothing to do")
out=$(deploy/deploy.sh 2>&1) || fail "first deploy: $out"
grep -q "skipping backup" <<<"$out" || fail "first deploy should skip backup"
[ -f "$STATE/running" ] || fail "first deploy did not start services"
ok "first deploy starts services, skips backup"

# 2. nothing new -> no rebuild
: > "$STATE/calls"
out=$(deploy/deploy.sh 2>&1) || fail "up-to-date run failed"
grep -q "Nothing to do" <<<"$out" || fail "should say nothing to do"
grep -q " up " "$STATE/calls" && fail "must not rebuild when nothing is new"
ok "up to date: no rebuild"

# 3. new commit -> backup, update, up
push a "v2"
mkdir -p "$t/work/backend/src/main/resources/db/migration"; (cd "$t/work" && echo "select 1;" > backend/src/main/resources/db/migration/V99__x.sql && git add -A && git commit -qm "v3 migration" && git push -q origin main)
out=$(deploy/deploy.sh 2>&1) || fail "new commit deploy: $out"
grep -q "NEW DATABASE MIGRATIONS.*V99__x.sql" <<<"$out" || fail "migration warning missing"
ls "$HOME"/msi-backups/msi-*.sql.gz >/dev/null 2>&1 || fail "no backup file"
[ "$(head_msg)" = "v3 migration" ] || fail "code not updated"
grep -q " OK " "$HOME/msi-deploy.log" || fail "log line missing"
ok "new commit: migration warning, backup, code updated"

# 4. dry run changes nothing
push b "v4"
before=$(git rev-parse HEAD)
deploy/deploy.sh --dry-run >/dev/null 2>&1 || fail "dry run failed"
[ "$(git rev-parse HEAD)" = "$before" ] || fail "dry run moved HEAD"
ok "dry run changes nothing"

# 5. broken release -> rollback to the previous commit, exit code 1
push c "v5 BREAK"
set +e; out=$(deploy/deploy.sh 2>&1); code=$?; set -e
[ "$code" = 1 ] || fail "broken release should exit 1 (got $code)"
[ "$(git rev-parse HEAD)" = "$before" ] || fail "did not roll back (HEAD is $(head_msg))"
grep -q "rolled back; the old version is running again" <<<"$out" || fail "rollback message missing: $out"
grep -q " FAILED " "$HOME/msi-deploy.log" || fail "failure not logged"
ok "broken release: rolled back to previous commit, exit 1"

# 6. local edits on the server are refused
echo x >> deploy/deploy.sh
set +e; out=$(deploy/deploy.sh 2>&1); code=$?; set -e
git checkout -q -- deploy/deploy.sh
if [ "$code" != 1 ] || ! grep -q "local changes" <<<"$out"; then fail "should refuse a dirty clone"; fi
ok "dirty server clone refused"

echo "ALL PASSED"
