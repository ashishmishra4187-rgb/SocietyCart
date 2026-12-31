#!/bin/bash
set -eu
export SPRING_PROFILES_ACTIVE=prod SERVER_ADDRESS=127.0.0.1 SERVER_PORT=8080
export SERVER_FORWARD_HEADERS_STRATEGY=framework SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=4
export SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=0 SERVER_TOMCAT_THREADS_MAX=24
export SOCIETYCART_ALLOWED_ORIGINS="https://${RENDER_EXTERNAL_HOSTNAME:?missing Render hostname}"
java -Xmx220m -XX:ActiveProcessorCount=2 -XX:ReservedCodeCacheSize=48m -XX:+ExitOnOutOfMemoryError -jar /app.jar &
api=$!
caddy run --config /etc/caddy/Caddyfile --adapter caddyfile &
web=$!
trap 'kill "$api" "$web" 2>/dev/null || true' EXIT
trap 'exit 0' TERM INT
wait -n "$api" "$web"
