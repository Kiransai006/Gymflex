#!/usr/bin/env bash
# Creates .env with random local-development secrets.
set -euo pipefail
cd "$(dirname "$0")/.."
[[ -e .env ]] && { echo ".env already exists; delete it first to regenerate."; exit 1; }
umask 077
rand() { openssl rand -hex 18; }
while IFS= read -r line; do
  case "$line" in
    *_PASSWORD=|INTERNAL_TOKEN=) echo "${line}$(rand)" ;;
    *) echo "$line" ;;
  esac
done < .env.example > .env
echo "Wrote .env. Log in with ADMIN_PASSWORD or DEMO_PASSWORD from that file."
