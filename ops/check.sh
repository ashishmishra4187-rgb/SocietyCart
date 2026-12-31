#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
[ "${GITHUB_ACTIONS:-}" = true ] || exit 1
export RELEASE=ci SITE_HOST=localhost DB_PASSWORD=$(openssl rand -hex 24)
export OTP_GATEWAY_URL=https://gateway.invalid/send OTP_GATEWAY_TOKEN=test-only
export JWT_SECRET=$(openssl rand -hex 32)
dc() { docker compose -p societycart-ci -f production.yaml "$@"; }
dc up -d
trap 'dc down -v' EXIT
curl -kfsS --retry 35 --retry-all-errors --retry-delay 3 https://localhost/ready -o /tmp/ready || { dc logs --tail 40 api; exit 1; }
grep -Eq '^\[\]$' /tmp/ready
curl -kfsS https://localhost/ | grep -qi '<html'
curl -kfsS https://localhost/api/auth/societies >/dev/null
touch production.env
COMPOSE_PROJECT_NAME=societycart-ci sh backup.sh
dc exec -T db createdb -U societycart restore_check
dc exec -T db pg_restore -U societycart -d restore_check --exit-on-error < "$(ls -t backups/*.dump | head -1)"
dc exec -T db psql -U societycart -d restore_check -v ON_ERROR_STOP=1 -c 'SELECT count(*) FROM societies'
seq 100 | xargs -P 10 -I@ curl -kfSs https://localhost/api/auth/societies -o /dev/null
