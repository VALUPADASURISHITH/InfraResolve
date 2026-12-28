# InfraResolve Production Configuration Guide (Phase 12A)

This guide documents how to configure InfraResolve for production deployment using Spring Boot's `prod` profile (`backend/src/main/resources/application-prod.properties`).

---

## 1. Environment Variables

| Variable | Required in Prod | Dev Default | Prod Default / Requirement | Purpose |
|---|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Yes | _(default)_ | `prod` | Activates `application-prod.properties` |
| `PORT` | No | `8080` | `8080` | Embedded Tomcat HTTP listen port |
| `DB_URL` | **Yes** | `jdbc:postgresql://localhost:5432/infraresolve` | _(none — fails if unset)_ | PostgreSQL JDBC URL |
| `DB_USERNAME` | **Yes** | `postgres` | _(none — fails if unset)_ | Dedicated PostgreSQL role |
| `DB_PASSWORD` | **Yes** | _(required env)_ | _(none — fails if unset)_ | PostgreSQL password |
| `SESSION_COOKIE_SECURE` | No | `false` | `true` | Marks `JSESSIONID` as `Secure` (HTTPS only) |
| `FORWARD_HEADERS_STRATEGY` | Behind proxy | _(unset)_ | `none` (`framework` behind trusted proxy) | Controls `X-Forwarded-*` header handling |
| `UPLOAD_DIR` | **Yes** | `uploads` | _(none — fails if unset)_ | Persistent local directory for complaint photos |
| `ADMIN_BOOTSTRAP_ENABLED` | No | `false` | `false` | Enables one-time initial admin creation |
| `ADMIN_NAME` | If bootstrap=true | _(empty)_ | _(empty)_ | Initial admin full name (max 100 chars) |
| `ADMIN_EMAIL` | If bootstrap=true | _(empty)_ | _(empty)_ | Initial admin email (lowercase, max 254 chars) |
| `ADMIN_PASSWORD` | If bootstrap=true | _(empty)_ | _(empty)_ | Initial admin password (8 chars to 72 UTF-8 bytes) |
| `ESCALATION_ENABLED` | No | `true` | `true` | Enables 48-hour automatic escalation scheduler |
| `ESCALATION_INTERVAL_MS` | No | `300000` | `300000` | Scheduler polling delay in ms (`>= 100`) |

### Development vs. Test vs. Production
- **Development (`application.properties`):** Targets `localhost:5432/infraresolve`, `SESSION_COOKIE_SECURE=false` (local HTTP), `UPLOAD_DIR=uploads`.
- **Test (`application-test.properties`):** Targets `infraresolve_test`, Hikari max pool size `3`, `app.admin-bootstrap.enabled=false`, `app.escalation.enabled=false`, `@TempDir` uploads.
- **Production (`application-prod.properties`):** Requires explicit `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `UPLOAD_DIR`; defaults `SESSION_COOKIE_SECURE=true` and `FORWARD_HEADERS_STRATEGY=none`.

---

## 2. Fresh Production PostgreSQL Initialization

Do **not** migrate local development records or photos into production. Initialize a fresh PostgreSQL 18 database:

1. Create a dedicated database and least-privilege user:
   ```sql
   CREATE USER infraresolve_app WITH PASSWORD '<strong-unique-password>';
   CREATE DATABASE infraresolve OWNER infraresolve_app;
   ```
2. Apply the complete schema (`schema.sql` already includes `evidence_photo_path` from Phase 9 — do **not** run `phase-09-historical-evidence.sql` on a fresh database):
   ```bash
   psql -h <db-host> -U infraresolve_app -d infraresolve -v ON_ERROR_STOP=1 -f backend/src/main/resources/db/schema.sql
   ```
3. Load initial reference data (`5` departments, `10` categories):
   ```bash
   psql -h <db-host> -U infraresolve_app -d infraresolve -v ON_ERROR_STOP=1 -f backend/src/main/resources/db/seed.sql
   ```
4. Verify the six tables (`departments`, `users`, `categories`, `complaints`, `complaint_votes`, `complaint_history`) exist and start Spring Boot with `spring.jpa.hibernate.ddl-auto=validate`.

---

## 3. One-Time Administrator Bootstrap

1. On first startup only, set `ADMIN_BOOTSTRAP_ENABLED=true`, `ADMIN_NAME`, `ADMIN_EMAIL`, and a unique `ADMIN_PASSWORD`.
2. Verify the `ADMIN` account logs in successfully.
3. Immediately set `ADMIN_BOOTSTRAP_ENABLED=false` and unset `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, then restart the backend.

---

## 4. HTTPS, Trusted Reverse Proxy & Rate Limiting (`AUD-01`, `AUD-03`)

- Terminate TLS (HTTPS) at a trusted reverse proxy (e.g., Nginx) on the **same origin** serving `frontend/dist` and proxying `/api/**` to `http://127.0.0.1:8080`.
- Keep backend port `8080` bound to localhost/private network, not directly exposed to the public internet.
- Set `FORWARD_HEADERS_STRATEGY=framework` **only** when the reverse proxy strips/overwrites client-supplied `X-Forwarded-*` headers (`X-Forwarded-Proto`, `X-Forwarded-For`, `X-Forwarded-Host`).
- **Campus Wi-Fi / Shared-IP Rate Limiting Template (Nginx — not active until live deployment in Phase 12D):**
  ```nginx
  limit_req_zone $binary_remote_addr zone=auth_login:10m rate=10r/m;
  limit_req_zone $binary_remote_addr zone=auth_register:10m rate=5r/m;

  location = /api/auth/login {
      limit_req zone=auth_login burst=10 nodelay;
      limit_req_status 429;
      proxy_pass http://127.0.0.1:8080;
      proxy_set_header Host $host;
      proxy_set_header X-Forwarded-Proto https;
      proxy_set_header X-Forwarded-For $remote_addr;
  }

  location = /api/auth/register {
      limit_req zone=auth_register burst=5 nodelay;
      limit_req_status 429;
      proxy_pass http://127.0.0.1:8080;
      proxy_set_header Host $host;
      proxy_set_header X-Forwarded-Proto https;
      proxy_set_header X-Forwarded-For $remote_addr;
  }
  ```
  - Burst allowances (`burst=10` for login, `burst=5` for registration) accommodate shared campus NAT/Wi-Fi IPs while throttling automated brute-force bursts.
  - `apiClient.js` already surfaces HTTP `429` JSON `message` or fallback `"Request failed with status 429"` in `LoginPage` and `RegisterPage`.

---

## 5. Persistent Local Photo Storage & Backups (`AUD-06`)

- Configure `UPLOAD_DIR` to a persistent host path or mounted volume (e.g., `/var/lib/infraresolve/uploads`) writable only by the application service user; never use `/tmp` or paths inside the JAR.
- All before-photos (`complaints/before`), after-photos (`complaints/after`), and historical evidence remain private and are streamed only through authorized `/api/complaints/**` endpoints.
- **Backups & Restore:** Back up PostgreSQL (`pg_dump -Fc`) and `UPLOAD_DIR` (`rsync`/`tar`) together on a regular schedule so database `before_photo_path` / `after_photo_path` / `evidence_photo_path` references stay consistent with files on disk.
- **Disk Monitoring & Orphaned Files:** Monitor disk utilization on `UPLOAD_DIR`; unexpected process crashes between file write and DB commit can leave rare unreferenced files, which should be reviewed manually before any cleanup.

---

## 6. Scheduler & Packaging Notes (`AUD-05`)

- Keep `ESCALATION_ENABLED=true` and `ESCALATION_INTERVAL_MS=300000` on a single continuously running backend instance so 48-hour escalations trigger on time.
- In Phase 12B, package the backend with `.\mvnw.cmd clean package` and inspect the JAR (`jar tf`) to confirm `spring-boot-devtools` is excluded (`AUD-05`).
