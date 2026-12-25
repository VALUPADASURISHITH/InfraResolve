# InfraResolve

**Infrastructure Issue Tracking and Resolution System**

InfraResolve is a role-based infrastructure issue tracking and resolution platform designed for colleges and organizations.

---

## Current Development Phase & Implementation Status

**Current Phase:** Phase 7 — Complaint Resolution and After-Photo Proof

### Implemented (Phases 1–7)
- **Phase 1:** Spring Boot 3.5.16 backend (Java 25, Maven Wrapper), React 19 + Vite 8 frontend with `/api` dev proxy, `GET /api/health`
- **Phase 2:** PostgreSQL 18 schema (`schema.sql`), reference seed data (`seed.sql` for 5 departments and 10 categories), 4 enums, 6 JPA entities, 6 Spring Data JPA repositories, Hibernate `ddl-auto=validate`, isolated `infraresolve_test` persistence tests
- **Phase 3:** Session-based Spring Security authentication (`JSESSIONID`), BCrypt (strength 12), CSRF protection (`X-CSRF-TOKEN`), `/api/auth/*`, `/api/admin/users*`, `/api/admin/departments`, `ActiveUserValidationFilter`, opt-in `AdminBootstrap`
- **Phase 4:** Active category listing (`GET /api/categories`), complaint creation (`POST /api/complaints`), secure local before-photo upload & retrieval (`GET /api/complaints/{id}/photo`), own listing (`GET /api/complaints/my`), details (`GET /api/complaints/{id}`), legacy editing (`PUT /api/complaints/{id}`), history (`GET /api/complaints/{id}/history`), admin listing (`GET /api/admin/complaints`)
- **Phase 5:** Automatic category-to-department assignment (`REPORTED -> ASSIGNED`), `GET /api/department/complaints`, `PUT /api/department/complaints/{id}/acknowledge`, `PUT /api/department/complaints/{id}/expected-resolution`
- **Phase 6:** Privacy-safe complaint discovery (`GET /api/complaints/discover`), Same Issue voting (`POST /api/complaints/{id}/votes`), vote withdrawal (`DELETE /api/complaints/{id}/votes`), voted tracking (`GET /api/complaints/voted`), `voteCount`/`affectedUserCount` on `ComplaintResponse`, `?sort=newest|most-voted`
- **Phase 7:**
  - Complaint resolution (`PUT /api/department/complaints/{id}/resolve`, `multipart/form-data`, `IN_PROGRESS -> RESOLVED`)
  - Mandatory `resolutionNote` and JPEG/PNG after-photo stored in `uploads/complaints/after/`
  - Authorized after-photo retrieval (`GET /api/complaints/{id}/after-photo`)
  - `afterPhotoUrl`, `resolutionNote`, and `resolvedAt` in `ComplaintResponse`

### Planned (Future Phases — Not Yet Implemented)
- 48-hour automatic escalation scheduler (Phase 8)
- Reporter confirmation (`CLOSED`) and reopening (`REOPENED`) (Phase 9)
- Frontend authentication pages, complaint forms, and dashboards (Phase 10+)

---

## Documentation

- [docs/database-design.md](docs/database-design.md) — Schema, ER diagram, constraints, and seed data
- [docs/authentication-design.md](docs/authentication-design.md) — Session auth, CSRF, BCrypt, and Postman auth sequence
- [docs/complaint-management-design.md](docs/complaint-management-design.md) — Complaint APIs, photo validation, rollback cleanup
- [docs/department-assignment-design.md](docs/department-assignment-design.md) — Automatic assignment, acknowledgment, expected resolution, concurrency locking
- [docs/same-issue-voting-design.md](docs/same-issue-voting-design.md) — Discovery, Same Issue voting, privacy rules, and vote-based sorting
- [docs/complaint-resolution-design.md](docs/complaint-resolution-design.md) — Complaint resolution, after-photo storage, and post-resolution behavior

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
