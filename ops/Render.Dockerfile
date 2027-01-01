FROM node:22-bookworm-slim AS client
WORKDIR /client
COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ .
RUN VITE_EMAIL_OTP=true npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /backend
COPY backend/pom.xml .
COPY backend/src src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -DskipTests

FROM caddy:2-alpine AS proxy
FROM eclipse-temurin:21-jre
COPY --from=proxy /usr/bin/caddy /usr/local/bin/caddy
COPY --from=client /client/dist /srv
COPY --from=backend /backend/target/*.jar /app.jar
COPY ops/Render.Caddyfile /etc/caddy/Caddyfile
COPY ops/render.sh /render.sh
ENV HOME=/tmp GOMEMLIMIT=40MiB
USER 10001:10001
EXPOSE 10000
ENTRYPOINT ["/bin/bash","/render.sh"]
