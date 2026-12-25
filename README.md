# InfraResolve

**Infrastructure Issue Tracking and Resolution System**

InfraResolve is a role-based infrastructure issue tracking and resolution platform designed for colleges and organizations.

---

## Current Development Phase & Implementation Status

**Current Phase:** Phase 5 — Automatic Department Assignment

### Implemented (Phases 1–5)
- **Phase 1:** Spring Boot 3.5.16 backend (Java 25, Maven Wrapper), React 19 + Vite 8 frontend with `/api` dev proxy, `GET /api/health`
- **Phase 2:** PostgreSQL 18 schema (`schema.sql`), reference seed data (`seed.sql` for 5 departments and 10 categories), 4 enums, 6 JPA entities, 6 Spring Data JPA repositories, Hibernate `ddl-auto=validate`, isolated `infraresolve_test` persistence tests
- **Phase 3:** Session-based Spring Security authentication (`JSESSIONID`), BCrypt (strength 12), CSRF protection (`X-CSRF-TOKEN`), `/api/auth/*`, `/api/admin/users*`, `/api/admin/departments`, `ActiveUserValidationFilter`, opt-in `AdminBootstrap`
- **Phase 4:** Active category listing (`GET /api/categories`), complaint creation (`POST /api/complaints`, `multipart/form-data`), secure local before-photo upload & retrieval (`GET /api/complaints/{id}/photo`), own complaint listing (`GET /api/complaints/my`), details (`GET /api/complaints/{id}`), legacy `REPORTED` editing (`PUT /api/complaints/{id}`), chronological history (`GET /api/complaints/{id}/history`), and admin complaint listing (`GET /api/admin/complaints`)
- **Phase 5:**
  - Automatic department assignment on complaint creation from `Category -> Department` (`status = ASSIGNED`, `priority = MEDIUM`, `firstResponseAt = null`, 2 initial history entries: `REPORTED` + `ASSIGNED`)
  - Inactive mapped department rejection (`409 Conflict`, no orphan photo)
  - Department official endpoints (`ROLE_DEPARTMENT_OFFICIAL`):
    - `GET /api/department/complaints` (own department, newest first, optional `?status=...`)
    - `PUT /api/department/complaints/{id}/acknowledge` (`ASSIGNED -> IN_PROGRESS`, sets `firstResponseAt`, `ACKNOWLEDGED` history, pessimistic locking)
    - `PUT /api/department/complaints/{id}/expected-resolution` (`IN_PROGRESS` only, `@Future` UTC timestamp, `EXPECTED_DATE_UPDATED` history)

### Planned (Future Phases — Not Yet Implemented)
- "Same Issue" voting & duplicate detection
- 48-hour automatic escalation scheduler
- Resolution proof (after-photo) & reporter confirmation/reopening
- Frontend authentication pages, complaint forms, and dashboards

---

## Documentation

- [docs/database-design.md](docs/database-design.md) — Schema, ER diagram, constraints, and seed data
- [docs/authentication-design.md](docs/authentication-design.md) — Session auth, CSRF, BCrypt, and Postman auth sequence
- [docs/complaint-management-design.md](docs/complaint-management-design.md) — Complaint APIs, photo validation, rollback cleanup
- [docs/department-assignment-design.md](docs/department-assignment-design.md) — Automatic assignment, acknowledgment, expected resolution, and concurrency locking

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
