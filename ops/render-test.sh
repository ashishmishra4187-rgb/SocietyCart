#!/bin/bash
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
docker network create render-test
docker run -d --network render-test --name pg -e POSTGRES_PASSWORD=ci-only postgres:16-alpine
timeout 90 bash -c 'until docker exec pg pg_isready -h 127.0.0.1 -U postgres; do sleep 2; done'
docker run -d --memory=512m --network render-test --name site -p 127.0.0.1:10000:10000 \
  -e RENDER_EXTERNAL_HOSTNAME=localhost -e PORT=10000 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://pg/postgres -e SPRING_DATASOURCE_USERNAME=postgres -e SPRING_DATASOURCE_PASSWORD=ci-only -e OTP_GATEWAY_URL=https://gateway.invalid -e OTP_GATEWAY_TOKEN=ci-only render-test
curl -fsS --retry-all-errors --retry 40 --retry-delay 2 http://127.0.0.1:10000/ready || { docker logs site; exit 1; }
curl -fsS http://127.0.0.1:10000/ | grep -i '<html'
curl -fsS http://127.0.0.1:10000/api/auth/societies
