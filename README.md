# InfraResolve

**Infrastructure Issue Tracking and Resolution System**

InfraResolve is a role-based infrastructure issue tracking and resolution platform designed for colleges and organizations.

---

## Current Development Phase & Implementation Status

**Current Phase:** Phase 3 — Authentication and Authorization

### Implemented (Phases 1–3)
- **Phase 1:** Spring Boot 3.5.16 backend (Java 25, Maven Wrapper), React 19 + Vite 8 frontend with `/api` dev proxy, `GET /api/health`
- **Phase 2:** PostgreSQL 18 schema (`schema.sql`), reference seed data (`seed.sql` for 5 departments and 10 categories), 4 enums, 6 JPA entities, 6 Spring Data JPA repositories, Hibernate `ddl-auto=validate`, isolated `infraresolve_test` persistence tests
- **Phase 3:**
  - Spring Security session-based authentication (`JSESSIONID` cookie, 30-minute timeout, in-memory sessions)
  - BCrypt password hashing (strength 12) and `CustomUserDetailsService`
  - CSRF protection (`GET /api/auth/csrf` returning `X-CSRF-TOKEN`)
  - Auth APIs: `POST /api/auth/register` (`STUDENT`/`STAFF`), `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/logout`
  - Admin APIs (`/api/admin/**` requiring `ROLE_ADMIN`): `GET /api/admin/users`, `POST /api/admin/users`, `PUT /api/admin/users/{id}/active`, `GET /api/admin/departments`
  - Immediate session invalidation for deactivated accounts (`ActiveUserValidationFilter`)
  - Explicit opt-in initial admin bootstrap (`AdminBootstrap`, disabled by default)

### Planned (Future Phases — Not Yet Implemented)
- Complaint reporting REST APIs & photo uploads
- "Same Issue" voting business logic
- Automatic department assignment & expected resolution dates
- 48-hour automatic escalation scheduler
- Resolution proof (after-photo) & reporter confirmation/reopening
- Frontend login, registration, and role-based dashboards

---

## Authentication & Security Summary

- **Session-Based Auth:** Uses `HttpSessionSecurityContextRepository` and `JSESSIONID` (`HttpOnly`, `SameSite=Lax`, `Secure=${SESSION_COOKIE_SECURE:false}`). Restarting the backend invalidates in-memory sessions.
- **CSRF Protection:** Enabled globally. State-changing requests (`POST`, `PUT`, `PATCH`, `DELETE`) must include the `X-CSRF-TOKEN` header obtained from `GET /api/auth/csrf` (and re-fetched after login/logout).
- **Documentation:** See [docs/database-design.md](docs/database-design.md) and [docs/authentication-design.md](docs/authentication-design.md) for full details and Postman instructions.

---

## Initial Admin Bootstrap (Optional, Disabled by Default)

`AdminBootstrap` is disabled by default (`ADMIN_BOOTSTRAP_ENABLED=false`). To create the first `ADMIN` account once:

1. Set `ADMIN_BOOTSTRAP_ENABLED=true`, `ADMIN_NAME`, `ADMIN_EMAIL`, and `ADMIN_PASSWORD` in your terminal environment (never hardcode them in files).
2. Start the backend once so the `ADMIN` account is created.
3. Immediately unset the variables (`ADMIN_BOOTSTRAP_ENABLED=false`) before subsequent restarts.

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
