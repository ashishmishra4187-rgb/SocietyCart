# Free demo hosting

Use a Render Free web service and a separate Neon Free PostgreSQL database per repository. Confirm free plans and no billable overages before publishing. Never use real emergency or customer records. Render terminates TLS. Caddy serves the SPA, API and WebSocket on one origin. No persistent files are stored in the container.

Create a Blueprint using the root render.yaml. Supply the direct Neon JDBC URL (jdbc:postgresql://HOST/DB?sslmode=require), username and password separately in the Render dashboard. Never paste credentials into GitHub. Check /ready and the sign-in page after startup. The service sleeps when idle. The two apps share a workspace quota. Deploy updates manually after CI passes.

Supply a private HTTPS sandbox OTP receiver with bearer authentication, using synthetic test numbers only. No fixed or publicly logged OTPs. Use ops/onboard.sql on Neon to add your test society. Remove ADMIN_SIGNUP_CODE after enrolling the admin. Supplier dispatch stays blocked without an authorized gateway. Sessions expire when the service restarts.
