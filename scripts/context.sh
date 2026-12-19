#!/usr/bin/env bash
# Bundles the project memory (and optionally code) into context.txt, for a model that cannot read files.
# Only files tracked by git are included, so local secrets such as .env stay out.
set -euo pipefail
cd "$(dirname "$0")/.."
out=context.txt

add() { printf '\n===== %s =====\n' "$1"; cat "$1"; }

{
  for f in AGENTS.md docs/*.md GLOSSARY.md docs/adr/*.md; do add "$f"; done
  printf '\n===== git =====\n'
  git branch --show-current
  git log --oneline -15
  printf '\n===== files =====\n'
  git ls-files
  if [ "$#" -gt 0 ]; then
    [ "$1" = "--all" ] && set -- backend frontend compose.yaml .github
    git ls-files -- "$@" | grep -vE 'package-lock\.json$|\.(png|jpg|ico|woff2?)$' | while IFS= read -r f; do add "$f"; done
  fi
} > "$out"

echo "$out: $(wc -c < "$out" | tr -d ' ') bytes"
