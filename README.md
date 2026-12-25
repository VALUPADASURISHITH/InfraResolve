# InfraResolve

**Infrastructure Issue Tracking and Resolution System**

InfraResolve is a role-based infrastructure issue tracking and resolution platform designed for colleges and organizations.

---

## Current Development Phase & Implementation Status

**Current Phase:** Phase 4 — Complaint Management

### Implemented (Phases 1–4)
- **Phase 1:** Spring Boot 3.5.16 backend (Java 25, Maven Wrapper), React 19 + Vite 8 frontend with `/api` dev proxy, `GET /api/health`
- **Phase 2:** PostgreSQL 18 schema (`schema.sql`), reference seed data (`seed.sql` for 5 departments and 10 categories), 4 enums, 6 JPA entities, 6 Spring Data JPA repositories, Hibernate `ddl-auto=validate`, isolated `infraresolve_test` persistence tests
- **Phase 3:** Session-based Spring Security authentication (`JSESSIONID`), BCrypt (strength 12), CSRF protection (`X-CSRF-TOKEN`), `/api/auth/*`, `/api/admin/users*`, `/api/admin/departments`, `ActiveUserValidationFilter`, opt-in `AdminBootstrap`
- **Phase 4:**
  - Active category listing (`GET /api/categories`)
  - Complaint creation (`POST /api/complaints`, `multipart/form-data`, `STUDENT` & `STAFF`)
  - Secure local before-photo upload & authorized retrieval (`GET /api/complaints/{id}/photo`)
  - Own complaint listing (`GET /api/complaints/my`), details (`GET /api/complaints/{id}`), and limited editing (`PUT /api/complaints/{id}` while `REPORTED` and unassigned)
  - Initial `REPORTED` history creation & chronological history retrieval (`GET /api/complaints/{id}/history`)
  - Admin complaint listing (`GET /api/admin/complaints`)

### Planned (Future Phases — Not Yet Implemented)
- Automatic department assignment based on category (Phase 5)
- "Same Issue" voting & duplicate detection
- Expected resolution date management & 48-hour automatic escalation
- Resolution proof (after-photo) & reporter confirmation/reopening
- Frontend authentication pages, complaint forms, and dashboards

---

## Photo Upload & Local File Storage Rules

- **Supported Formats:** JPEG (`.jpg`) and PNG (`.png`) verified by `ImageIO` content inspection and re-encoding.
- **Maximum Size:** `5 MiB` (`5 * 1024 * 1024` bytes; `max-request-size=6MB`).
- **Dimension Limits:** Up to `4096 x 4096` pixels and `12,000,000` total pixels.
- **Storage Location:** `app.upload.dir=${UPLOAD_DIR:uploads}` (defaults to `backend/uploads/complaints/before/` when running from `backend/`). Stored files use UUID filenames and are served **only** through `GET /api/complaints/{id}/photo` with object-level authorization.
- **Pagination Note:** `GET /api/complaints/my` and `GET /api/admin/complaints` return full sorted lists (newest first) in this portfolio phase; pagination can be added later.

---

## Documentation

- [docs/database-design.md](docs/database-design.md) — Schema, ER diagram, constraints, and seed data
- [docs/authentication-design.md](docs/authentication-design.md) — Session auth, CSRF, BCrypt, and Postman auth sequence
- [docs/complaint-management-design.md](docs/complaint-management-design.md) — Complaint APIs, photo validation, rollback cleanup, and Postman complaint sequence

---

## Environment Variables & Running Locally

Set PostgreSQL credentials securely in PowerShell:

```powershell
$env:DB_USERNAME = "postgres"
$cred = Get-Credential -UserName $env:DB_USERNAME -Message "Enter PostgreSQL password"
$env:DB_PASSWORD = $cred.GetNetworkCredential().Password
```

### Backend & Tests (`infraresolve_test`)
```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

### Frontend
```powershell
cd frontend
npm install
npm run dev
```
