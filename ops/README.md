# SocietyCart production runbook

Use a dedicated Linux server with Docker Engine and Docker Compose v2, a DNS name pointing to it and inbound TCP ports 80 and 443. Each project's Caddy instance owns these ports. For one shared server use a shared reverse proxy instead. Only the web container publishes ports. Caddy obtains HTTPS certificates and forwards /api and /ws to Spring. The frontend uses relative paths, so leave VITE_API_BASE_URL and VITE_WS_URL unset for this build.

1. Create /opt/societycart owned by the deploy user. Copy production.env.example to /opt/societycart/production.env on the host, set permissions to 600 and fill it in. SITE_HOST is a bare domain without scheme or path. Use independent random secrets. Keep DB_PASSWORD stable after initialization. Store backups of secrets separately.
2. Set OTP_GATEWAY_URL to a trusted HTTPS gateway and OTP_GATEWAY_TOKEN to its bearer token. It must accept POST JSON with to (the registered phone) and message fields and return 2xx only on acceptance. Configure country normalization and any required message templates at the gateway. Use a temporary ADMIN_SIGNUP_CODE for onboarding. Remove it after enrollment and recreate the API. Use one API instance because OTP and session state are local.
3. Configure a GitHub production environment restricted to main. Set SITE_HOST as an environment variable and DEPLOY_HOST (user@host), DEPLOY_KEY (dedicated SSH private key) and DEPLOY_KNOWN_HOSTS (independently verified SSH host key entry) as secrets. The SSH account needs Docker access. Protect this environment with reviewer approval.
4. Wait for all checks on main. In Actions run Production checks and release from main with publish enabled. The workflow smoke-tests a disposable stack before publishing. Confirm HTTPS, login, a WebSocket update and one complete synthetic workflow before accepting traffic. Scheduled checks do not send live OTPs.
5. Install the following daily job in the deploy user's crontab. Monitor its exit status and copy backups to encrypted off-host storage. Local dumps expire after 14 days. The release does not install cron or configure an external storage account.

    15 2 * * * /bin/sh /opt/societycart/backup.sh

Before upgrades run the backup manually. Test a restore into an empty, isolated database with the same extensions using pg_restore --exit-on-error --no-owner -d restore_check < snapshot.dump. Compare critical totals and test sign-in without sending real messages. Never restore over a running database. For rollback use the previous compatible production.yaml with RELEASE set to its commit SHA and run docker compose --env-file production.env -f production.yaml up -d --no-build. Check schema compatibility first. Retain previous images until recovery has been tested.

## First society

Production starts without demo records. Use psql -f ops/onboard.sql from a trusted workstation connected to the database. Verify the contact before granting any shopkeeper role. Run shopkeeper.sql with psql after verifying the resident and their society. Check exactly one row changed and ask them to sign in again. Existing databases retain their historical records. Use a fresh database for production.

## Supplier contract

Dispatch is blocked until SUPPLIER_URL and SUPPLIER_TOKEN are configured. Use an authorized HTTPS receiver accepting bearer-authenticated JSON with poolId, societyId, address, productId, unit, quantity, unitPrice and purchaseOrderNumber. It must deduplicate by the pool UUID in Idempotency-Key and return 200 or 201 on confirmed acceptance including replays. On timeout, reconcile by this same ID before retrying. A remote acceptance and local database commit cannot be atomic. Test with a sandbox supplier before launch.
