# InfraResolve Production Build & Packaging Guide (Phase 12B)

This guide documents how to build and verify the single executable Spring Boot JAR containing both the React production frontend and the Spring Boot REST API.

---

## 1. Prerequisites

- **Java:** JDK 25 (`java` / `javac` 25.0.1 LTS)
- **Node.js & npm:** Node.js 24.x (`v24.18.1`) and npm 11.x (`11.6.4`)
- **Database:** PostgreSQL 18 (fresh database initialized with `schema.sql` and `seed.sql`)

---

## 2. Reproducible Production Build

Run the packaging script from the repository root:

```powershell
.\build-prod.ps1
```

What `build-prod.ps1` does:
1. Installs frontend dependencies cleanly (`npm ci` when `frontend/node_modules` is absent) and builds `frontend/dist` (`npm run build`). Note: on Windows, stop any running Vite dev server before running `npm ci` to avoid file locks on native `.node` binaries.
2. Runs the full backend test suite (`.\mvnw.cmd clean test` against `infraresolve_test`), cleaning stale build artifacts.
3. Copies `frontend/dist/*` into `backend/target/classes/static/` (gitignored Maven build output — never tracked in `backend/src/main/resources/static/`).
4. Packages the executable JAR (`.\mvnw.cmd package -DskipTests`) at:
   - `backend/target/backend-0.0.1-SNAPSHOT.jar`

---

## 3. Starting the Packaged Application

Ensure the target PostgreSQL database is initialized with `backend/src/main/resources/db/schema.sql` and `backend/src/main/resources/db/seed.sql`, then start the JAR with required environment variables:

```powershell
$env:SPRING_PROFILES_ACTIVE = "prod"
$env:PORT = "8080"
$env:DB_URL = "jdbc:postgresql://<db-host>:5432/<db-name>"
$env:DB_USERNAME = "<db-user>"
$env:DB_PASSWORD = "<db-password>"
$env:UPLOAD_DIR = "<persistent-upload-path>"
$env:SESSION_COOKIE_SECURE = "true"
$env:FORWARD_HEADERS_STRATEGY = "none"   # Set to "framework" only behind a trusted TLS proxy
$env:ADMIN_BOOTSTRAP_ENABLED = "false"
$env:ESCALATION_ENABLED = "true"
$env:ESCALATION_INTERVAL_MS = "300000"

java -jar backend\target\backend-0.0.1-SNAPSHOT.jar
```

---

## 4. SPA Routing & Security Behavior

- `SpaForwardController` forwards `GET` requests for valid React Router paths (`/`, `/login`, `/register`, `/profile`, `/student/**`, `/department/**`, `/admin/**`) to `/index.html`.
- `SecurityConfig` permits only those `GET` SPA routes and static frontend assets (`/index.html`, `/favicon.svg`, `/assets/**`).
- `/api/**` routes are **never** forwarded to `index.html`; unauthenticated API calls return `401`, missing CSRF returns `403`, missing static assets return `404`, and authenticated calls to nonexistent `/api/*` paths return JSON `404` via `GlobalExceptionHandler`.

---

## 5. Phase 12B Packaging & Verification Summary

- **Executable JAR:** `backend/target/backend-0.0.1-SNAPSHOT.jar` (`58,191,651` bytes, SHA-256 `D7DC3EC2EB94841A9D0C023464BF5448CCAF1AFC4BFEF86B1D36EC509F7429CB`).
- **JAR Inspection (`jar tf`):** Confirmed `BOOT-INF/classes/static/index.html`, JS/CSS bundles, `favicon.svg`, `application.properties`, `application-prod.properties`, `db/schema.sql`, and `db/seed.sql` are present; confirmed `spring-boot-devtools`, test classes, `application-test.properties`, `.env`, `uploads/`, and `node_modules/` are absent (**`AUD-05` resolved**).
- **Isolated Verification (`infraresolve_prod_verify` on `127.0.0.1:8085`):**
  - Used the local `postgres` account for the temporary `infraresolve_prod_verify` database (actual production must use a dedicated least-privilege database role such as `infraresolve_app`).
  - Missing `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `UPLOAD_DIR` each failed startup as expected.
  - Full `prod` startup succeeded in `12.36` seconds; SPA routes (`/` / `/login` / `/student/dashboard` / `/admin/dashboard`) and JS/CSS assets returned `200`, `/assets/missing-asset.js` returned `404`, `/api/health` returned `200`, protected APIs returned `401`, CSRF-less `POST` returned `403`, and `Set-Cookie` included `Secure; HttpOnly; SameSite=Lax` (live HTTPS and browser cookie behavior await Phase 12D).
- **Remaining Hosting & Security Requirements (`Phase 12C`–`12E`):**
  - Live hosting & fresh production DB setup (`Phase 12C`), TLS/HTTPS & active reverse-proxy rate limiting (`AUD-03`, `Phase 12D`), persistent `UPLOAD_DIR` volume & backups (`AUD-06`, `Phase 12C/12D`), live production smoke testing (`Phase 12E`), and Maven CVE scanning (`AUD-09`, unresolved offline — recommended: **OSV-Scanner** in Phase 12C).
