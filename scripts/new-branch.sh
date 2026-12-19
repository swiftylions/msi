#!/usr/bin/env bash
# Creates the next numbered work branch: <model>/<NN>-<task>, on top of the highest-numbered one.
# Usage: scripts/new-branch.sh <model> <task> [base-branch]
# The base is only needed when the owner rejected the latest work and names another one.
set -euo pipefail
cd "$(dirname "$0")/.."

fail() { echo "error: $*" >&2; exit 1; }

[ $# -ge 2 ] && [ $# -le 3 ] || fail "usage: scripts/new-branch.sh <model> <task> [base-branch]"
model=$1
task=$2
[[ $model =~ ^[A-Za-z][A-Za-z0-9]*$ ]] || fail "model must be one word, e.g. claude, gemini, deepseek"
[[ $task =~ ^[a-z0-9]+(-[a-z0-9]+)*$ ]] || fail "task must look like this: real-pricing"
[ -z "$(git status --porcelain --untracked-files=no)" ] || fail "commit or finish the current changes first"

# The refspec also covers clones made with --single-branch, which would otherwise miss newer branches.
git fetch --quiet origin '+refs/heads/*:refs/remotes/origin/*' || echo "warning: could not fetch, using what is already here" >&2

# "<number> <branch>" for every numbered branch, newest commit first. At most 3 digits, so dates do not count.
numbered=$(git for-each-ref --sort=-committerdate --format='%(refname)' refs/heads refs/remotes/origin |
  sed -E 's#^refs/(heads|remotes)/##' |
  sed -nE 's#^((origin/)?[^/]+/([0-9]{1,3})-.*)$#\3 \1#p')
[ -n "$numbered" ] || fail "no numbered branch found"

# Highest number; among equals the newest one (stable sort).
read -r last latest <<<"$(printf '%s\n' "$numbered" | sort -s -k1,1nr | sed -n 1p)"
base=${3:-$latest}
next=$(printf '%02d' $((10#$last + 1)))
branch="$model/$next-$task"

git switch --quiet --no-track -c "$branch" "$base"
git config core.hooksPath .githooks
echo "created $branch from $base"
