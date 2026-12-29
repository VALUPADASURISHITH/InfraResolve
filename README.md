# InfraResolve

**Infrastructure Issue Tracking and Resolution System**

InfraResolve is a role-based infrastructure issue tracking and resolution platform designed for colleges and organizations.

---

## Current Development Phase & Implementation Status

**Current Phase:** Phase 9 — Reporter Verification, Complaint Reopening and History

### Implemented (Phases 1–9)
- **Phase 1:** Spring Boot 3.5.16 backend (Java 25, Maven Wrapper), React 19 + Vite 8 frontend with `/api` dev proxy, `GET /api/health`
- **Phase 2:** PostgreSQL 18 schema (`schema.sql`), reference seed data (`seed.sql` for 5 departments and 10 categories), 4 enums, 6 JPA entities, 6 Spring Data JPA repositories, Hibernate `ddl-auto=validate`, isolated `infraresolve_test` persistence tests
- **Phase 3:** Session-based Spring Security authentication (`JSESSIONID`), BCrypt (strength 12), CSRF protection (`X-CSRF-TOKEN`), `/api/auth/*`, `/api/admin/users*`, `/api/admin/departments`, `ActiveUserValidationFilter`, opt-in `AdminBootstrap`
- **Phase 4:** Active category listing (`GET /api/categories`), complaint creation (`POST /api/complaints`), secure local before-photo upload & retrieval (`GET /api/complaints/{id}/photo`), own listing (`GET /api/complaints/my`), details (`GET /api/complaints/{id}`), legacy editing (`PUT /api/complaints/{id}`), history (`GET /api/complaints/{id}/history`), admin listing (`GET /api/admin/complaints`)
- **Phase 5:** Automatic category-to-department assignment (`REPORTED -> ASSIGNED`), `GET /api/department/complaints`, `PUT /api/department/complaints/{id}/acknowledge`, `PUT /api/department/complaints/{id}/expected-resolution`
- **Phase 6:** Privacy-safe complaint discovery (`GET /api/complaints/discover`), Same Issue voting (`POST /api/complaints/{id}/votes`), vote withdrawal (`DELETE /api/complaints/{id}/votes`), voted tracking (`GET /api/complaints/voted`), `voteCount`/`affectedUserCount` on `ComplaintResponse`, `?sort=newest|most-voted`
- **Phase 7:** Complaint resolution (`PUT /api/department/complaints/{id}/resolve`, `multipart/form-data`, `IN_PROGRESS -> RESOLVED`), mandatory `resolutionNote`, after-photo proof (`GET /api/complaints/{id}/after-photo`)
- **Phase 8:**
  - Spring Scheduler (`@EnableScheduling`, fixed delay default `300000 ms`) escalating unacknowledged `REPORTED`/`ASSIGNED` complaints after 48 hours (`ESCALATED` history with `actor = null`)
  - Per-complaint transactions with pessimistic locking (`findByIdForUpdate`) and batch limit of 100
  - Administrator escalated complaints endpoint (`GET /api/admin/complaints/escalated`) with optional `status` and `categoryId` filters

- **Phase 9:**
  - Reporter confirmation (`PUT /api/complaints/{id}/confirm`, `RESOLVED -> CLOSED`, terminal, requires `expectedResolvedAt` to prevent stale confirmations)
  - Reporter reopening (`PUT /api/complaints/{id}/reopen`, `RESOLVED -> REOPENED`, mandatory trimmed `reason` and `expectedResolvedAt`)
  - Reopened acknowledgment (`PUT /api/department/complaints/{id}/acknowledge`, `REOPENED -> IN_PROGRESS`, preserving `firstResponseAt` and `escalatedAt`)
  - Historical repair evidence (`complaint_history.evidence_photo_path`, `GET /api/complaints/{id}/history/{historyId}/photo`, `evidencePhotoUrl` in `ComplaintHistoryResponse`)
- **Phase 10A (Frontend Foundation & UI Design System):**
  - React Router (`react-router-dom`) navigation shell with responsive `DashboardLayout`, `Sidebar`, `Navbar`, and `PageHeader`
  - Light enterprise theme (`theme.css`, `global.css`) and reusable components (`Button`, `Input`, `StatusBadge`, `EscalatedBadge`, `LoadingSpinner`, `ErrorMessage`, `EmptyState`)
  - Reusable Fetch API utility (`src/api/apiClient.js`) supporting relative `/api` URLs, session cookies (`credentials: 'include'`), JSON & `FormData`, and in-memory CSRF token management
- **Phase 10B (Authentication & Role-Based Navigation):**
  - `AuthContext` (`src/context/AuthContext.jsx`) restoring session state on startup via `GET /api/auth/me`, refreshing CSRF tokens on login/logout, and handling `401` session expiration
  - Public routes (`/login`, `/register` for `STUDENT`/`STAFF`) and role-protected routes (`/student/dashboard`, `/department/dashboard`, `/admin/dashboard`) via `ProtectedRoute` and `PublicOnlyRoute`
  - Role-specific `Sidebar` navigation and `Navbar` user/role/department display + logout
- **Phase 10C (Student & Staff Dashboard and Complaint Management):**
  - `complaintApi.js` integrating `/api/categories`, `/api/complaints`, `/api/complaints/my`, `/api/complaints/{id}`, `/api/complaints/discover`, `/api/complaints/{id}/votes`, and `/api/complaints/voted`
  - Functional `StudentDashboardPage` (`/student/dashboard`) with real unfiltered complaint statistics and recent complaints
  - `ReportIssuePage` (`/student/report-issue`) with category dropdown, multipart `FormData` upload, JPEG/PNG preview + removal, and automatic department assignment summary
  - `MyComplaintsPage` (`/student/my-complaints`) with status filtering and `StudentComplaintDetailPage` (`/student/complaints/:id`)
  - `DiscoverIssuesPage` (`/student/discover`) with keyword/location/category filters and privacy-safe `Same Issue` voting / withdrawal, plus `VotedIssuesPage` (`/student/voted-issues`)

- **Phase 10D (Department Official Dashboard & Complaint Resolution):**
  - `departmentApi.js` integrating `GET /api/department/complaints`, `PUT /api/department/complaints/{id}/acknowledge`, `PUT /api/department/complaints/{id}/expected-resolution`, and `PUT /api/department/complaints/{id}/resolve`
  - Functional `DepartmentDashboardPage` (`/department/dashboard`) with real department stats (including active vs. historical escalation counts)
  - `AssignedComplaintsPage` (`/department/complaints`) with status filter and `newest` / `most-voted` sorting
  - `DepartmentComplaintDetailPage` (`/department/complaints/:id`) with authorized before/after photo display and status-restricted actions (`ASSIGNED`/`REOPENED` acknowledge, `IN_PROGRESS` expected date & multipart resolution, `RESOLVED`/`CLOSED` read-only)
  - Manually verified in browser across department login, dashboard statistics, listing/filtering/sorting, acknowledgment, expected resolution date, resolution note, and before/after photo display

- **Phase 10E (Administrator Dashboard & User Management):**
  - `adminApi.js` integrating `/api/admin/complaints`, `/api/admin/complaints/escalated`, `/api/admin/users`, `/api/admin/users/{id}/active`, and `/api/admin/departments`
  - Functional `AdminDashboardPage` (`/admin/dashboard`) with real complaint/user statistics, department-wise summary table, and recent complaints
  - `AdminComplaintsPage` (`/admin/complaints`) with status/category/local-department filters and sorting, `AdminEscalatedComplaintsPage` (`/admin/escalated-complaints`), and read-only `AdminComplaintDetailPage` (`/admin/complaints/:id`)
  - `AdminUsersPage` (`/admin/users`) with user search/filtering, `Create User` form (all 4 roles, conditional department dropdown), and confirmed `Activate`/`Deactivate` with self-deactivation disabled
  - Manually verified in browser across all seven Phase 10E checks: administrator login, dashboard statistics and department summary, all-complaints oversight filtering/sorting, read-only complaint details with before/after photos, escalated complaints monitoring, user creation, and user activation/deactivation with self-deactivation protection

- **Phase 10F (Complaint History, Historical Evidence, Resolution Confirmation & Reopening):**
  - Extended `complaintApi.js` with `GET /api/complaints/{id}/history`, `PUT /api/complaints/{id}/confirm`, and `PUT /api/complaints/{id}/reopen` preserving exact `expectedResolvedAt` timestamp strings (without `Date` conversion)
  - Reusable `ComplaintEvidence`, `ComplaintHistory`, and `PhotoModal` components supporting side-by-side before/after comparison, full-size photo inspection, all `ComplaintAction` types, and historical repair evidence (`/api/complaints/{id}/history/{historyId}/photo`)
  - Complete complaint lifecycle supported end-to-end: `REPORTED` → `ASSIGNED` → `IN_PROGRESS` → `RESOLVED` → (`CLOSED` via reporter confirmation, or `REOPENED` → `IN_PROGRESS` → `RESOLVED` → `CLOSED`), with `afterPhotoUrl` hidden when `REOPENED` while preserving earlier repair photos in `ComplaintHistory`
  - `StudentComplaintDetailPage` with reporter-only `Confirm Resolution` (permanent closure dialog) and `Reopen Complaint` (required trimmed reason `<= 2000` chars) workflows, plus HTTP `409` stale-resolution conflict handling (auto-refreshes details and history, resets outdated dialogs, never auto-retries)
  - Integrated chronological history and evidence into `DepartmentComplaintDetailPage` and read-only `AdminComplaintDetailPage`
  - Manually verified in browser across all 6 Phase 10F tests (45/45 checks passed): reporter history & evidence (7/7), complaint reopening (7/7), department acknowledgment (6/6), second resolution submission (8/8), reporter confirmation & closure (9/9), and read-only administrator history verification (8/8) — Complaint #3 is `CLOSED` with 10 history events and both historical repair photos accessible
  - Remaining testing limitation: frontend UI workflows are verified via manual browser testing, `npm run lint`, and `npm run build` (automated Chrome DevTools browser tests were not executed in this environment)

- **Phase 10G (Final Frontend Integration, Responsive Design & UI Polish):**
  - Added custom `InfraResolve` SVG favicon (`frontend/public/favicon.svg`), route-aware browser page titles (`RouteTitleSync` in `App.jsx`), and removed unused default Vite CSS (`App.css`, `index.css`) and temporary developer-only preview pages/routes
  - Improved responsive wrapping (`min-width: 0`, `overflow-wrap: anywhere` on complaint titles/metadata, tightened mobile lightbox padding) without masking layout overflow via `overflow-x: hidden`
  - Enhanced keyboard accessibility with `:focus-visible` outlines on navigation links, menu/close buttons, and password toggles, focus restoration in `PhotoModal`, and `Escape` / `aria-expanded` / `aria-controls` / focus restoration on the mobile sidebar drawer
  - Added clickable `InfraResolve` branding in `Sidebar` routing to the user's role-specific dashboard, a clickable sidebar profile card, a top `Navbar` displaying the current page title and compact avatar dropdown (`My Profile`, `Logout`), and read-only `ProfilePage` (`/profile`) for all four roles
  - Applied Modern Minimalism + Subtle Glassmorphism visual polish (`#0F172A` sidebar, `#2563EB` primary blue / `#1D4ED8` hover, `#F8FAFC` page background, `#FFFFFF` solid auth cards and cards, `#E2E8F0` borders, `#475569` secondary text, updated status badge palette, clickable student/staff stat cards, `Trending Issues on Campus` dashboard section, `ComplaintProgress` lifecycle indicator, and readable `27 Dec 2026, 3:17 PM` local date formatting)
  - Manually verified in browser across all Phase 10G workflows: login design and profile navigation (`/profile` and navbar avatar dropdown), complete removal of the temporary winter animation, clickable dashboard statistics and complaint filters, Trending Issues and Same Issue voting, `ComplaintProgress` indicator, status colors and readable dates, responsive layouts and keyboard accessibility, sticky `100dvh` sidebar and frosted navbar, and preserved Complaint #3 history and historical photo evidence
  - Known limitations: automated Chrome DevTools browser tests were not executed (UI verified via manual browser testing, `npm run lint`, and `npm run build`); `Trending Issues on Campus` rankings are limited to the discovery API result set (up to 100 active complaints); native HTML `<select>` dropdown rendering in Chrome DevTools mobile emulation is retained

- **Phase 11B (Backend Regression & Database Testing):**
  - Verified strict test database isolation (`infraresolve_test`, Hikari max pool size `3`, `@TempDir` photo storage, `app.escalation.enabled=false` except in dedicated scheduler smoke test)
  - Implemented `AUD-04` SLF4J error logging in `GlobalExceptionHandler` for `FileStorageException` and unexpected `Exception` (logging only a fixed error description and exception class name without raw exception messages, stack traces, or credentials, while preserving HTTP `500` and generic client responses)
  - Added `GlobalExceptionHandlerTest` (3 unit tests) and executed full backend suite (`.\mvnw.cmd clean test`): `16` test classes, `63` tests run, `62` passed, `0` failed, `0` errors, `1` skipped (`FileStorageServiceTest` conditional Windows symlink test)
  - Verified development database (`infraresolve`) and all `7` uploaded photos in `backend/uploads` remained completely unchanged
  - Remaining audit findings deferred to Phase 12 / future improvements: `AUD-01` (env-parameterized `DB_URL` & reverse-proxy forwarded headers), `AUD-02` (optional `@EntityGraph` for N+1 queries), `AUD-03` (reverse-proxy auth rate limiting), `AUD-05` (DevTools exclusion check in production JAR), `AUD-06` (persistent storage & backups), `AUD-07` (100-result discovery limit), `AUD-08` (Windows symlink test skip), `AUD-09` (Maven CVE plugin not configured)

- **Phase 11C (Authentication & Security Testing):**
  - Restarted the persistent Spring Boot development backend on port `8080` so the Phase 11B `GlobalExceptionHandler` logging implementation is active (`ADMIN_BOOTSTRAP_ENABLED=false`, `ESCALATION_ENABLED=true`)
  - Verified authentication, registration mass-assignment resistance, role-based authorization matrix (`STUDENT`, `STAFF`, `DEPARTMENT_OFFICIAL`, `ADMIN`), cross-complaint historical evidence IDOR protection, cross-session/post-logout CSRF rejection, parameterized SQLi resistance, and file upload security
  - Added `SecurityRegressionIntegrationTest` (`3` tests) and executed the full backend suite against `infraresolve_test`: `17` test classes, `66` tests run, `65` passed, `0` failed, `0` errors, `1` skipped (`FileStorageServiceTest` conditional Windows symlink test)
  - Verified development database (`infraresolve`) and all `7` uploaded photos remained unchanged
  - Remaining security limitations / deferred production requirements: authentication rate limiting (`AUD-03`), HTTPS `Secure` cookies & reverse-proxy forwarded headers (`AUD-01`), Maven transitive CVE verification (`AUD-09`), and absence of automated browser/penetration testing

- **Phase 11D (Frontend Integration & Edge-Case Testing — Completed):**
  - **User-Confirmed Manual Browser Verification (`24/24` passed, `0` failed; not automated browser tests):**
    - Group 1 — Authentication & navigation (`6/6`): clean login page without snow, student login, session persistence on refresh, `/admin/dashboard` role redirect, logout, and back-button protection
    - Group 2 — Student dashboard (`6/6`): clickable `Total`, `Active`, `Awaiting Confirmation`, and `Closed` stat cards, Trending Issues display, and empty search results
    - Group 3 — Complaint details & historical evidence (`6/6`): Complaint #3 `CLOSED` status, `ComplaintProgress`, readable dates, all `10` history events, `PhotoModal` open, and `Escape` close with focus restoration
    - Group 4 — Responsive design & accessibility (`6/6`): `360px` mobile, `768px` tablet, and `1440px` desktop layouts, sticky desktop sidebar, mobile drawer open/close, and visible keyboard `Tab` focus
  - **Automated Frontend & Static Verification:** `npm run lint` (`46` files, `0` errors, `0` warnings), `npm run build` (`71` modules, `771ms`, `377.16 kB` JS, `25.12 kB` CSS), `npm audit --omit=dev` (`0` vulnerabilities), `git diff --check` (`0`), `0` hardcoded `localhost` API URLs, `0` unsafe HTML (`dangerouslySetInnerHTML`), `0` sensitive browser storage, `0` snow references, `0` unnecessary `console.*` calls, and `0` confirmed functional/security defects within tested scope
  - **Known Limitations & Deferred Phase 12 Requirements:** Automated browser testing was unavailable; multi-tab logout synchronization, `100`-result discovery limit, deferred N+1 query optimization (`AUD-02`), and conditional Windows symlink test skip (`AUD-08`) remain documented limitations; comprehensive external penetration testing has not been performed; `AUD-01`, `AUD-03`, `AUD-05`, `AUD-06`, and `AUD-09` remain reserved for Phase 12

- **Phase 11E (Final Fixes & Complete Project Verification — Completed):**
  - Verified all originally planned InfraResolve core features are implemented across authentication, complaint management, department operations, 48-hour escalation, reporter verification, chronological history/evidence, administrator management, and frontend UI
  - Executed final backend regression suite (`.\mvnw.cmd clean test` on isolated `infraresolve_test` with temporary upload directories): `17` test classes, `66` tests run, `65` passed, `0` failed, `0` errors, `1` skipped (`FileStorageServiceTest` conditional Windows symlink test), Surefire duration `135.566s`, Maven total `2 minutes 43 seconds`, `BUILD SUCCESS`
  - Executed final frontend checks: `npm run lint` (`46` files, `0` errors, `0` warnings, `133 ms`), `npm run build` (`71` modules, `805 ms`, `377.16 kB` JS, `25.12 kB` CSS), and `npm audit --omit=dev` (`0` vulnerabilities); preserved `24/24` user-confirmed Phase 11D manual browser checks
  - Repository & security scan observations: `0` tracked environment/upload files, `0` matching secret patterns in the performed scans, `0` hardcoded `localhost` frontend API URLs, `0` unsafe HTML (`dangerouslySetInnerHTML`) references, `0` sensitive browser storage references, `0` unnecessary console logging, `0` snow animation references, `0` newly confirmed functional/security defects within tested scope, and unchanged development DB (`infraresolve`) and `7` uploaded photos
  - **Phase 11 Completion Status:** Phase 11A (Complete codebase audit), Phase 11B (Backend regression & database testing, including `AUD-04` safe server error logging), Phase 11C (Authentication, authorization & security testing), Phase 11D (Frontend integration & edge-case testing), and Phase 11E (Final fixes & complete project verification) are **completed**; **Phase 12 (Production Deployment)** is **pending** (not yet deployed)
  - **Remaining Limitations & Phase 12 Requirements:** Automated browser testing was unavailable; comprehensive external penetration testing has not been performed; multi-tab logout synchronization, `100`-result discovery limit, deferred N+1 query optimization (`AUD-02`), and conditional Windows symlink test skip (`AUD-08`) remain documented limitations. Pending Phase 12 requirements: `AUD-01` (production `DB_URL`, HTTPS, secure cookies, trusted reverse-proxy headers), `AUD-03` (login/registration rate limiting), `AUD-05` (production JAR DevTools exclusion check), `AUD-06` (persistent local upload storage and DB/photo backups), `AUD-09` (Maven dependency vulnerability verification), single-origin hosting with SPA fallback excluding `/api/**`, fresh production DB initialization, secure admin bootstrap, production scheduler configuration, public deployment URL, and production smoke testing

- **Phase 12A (Production Configuration & Security — Local Preparation Completed, Not Yet Deployed):**
  - **Implemented Production Configuration:** Added `backend/src/main/resources/application-prod.properties` requiring `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `UPLOAD_DIR` without local fallbacks, enforcing `ddl-auto=validate`, `open-in-view=false`, `UTC`, `sql.init.mode=never`, `SESSION_COOKIE_SECURE=true`, `HttpOnly`, `SameSite=Lax`, `FORWARD_HEADERS_STRATEGY=none`, `ADMIN_BOOTSTRAP_ENABLED=false`, and `ESCALATION_ENABLED=true` (`300000` ms)
  - **Documentation & Proposed Deployment Config:** Created [docs/production-configuration.md](docs/production-configuration.md) covering environment variables, fresh production PostgreSQL initialization (`schema.sql` + `seed.sql`), one-time `AdminBootstrap`, persistent `UPLOAD_DIR` backup/restore procedures, and a proposed Nginx reverse-proxy HTTPS + rate-limiting template (`AUD-03`, not active until live deployment)
  - **Verified Backend Suite:** `.\mvnw.cmd clean test` with `ProductionConfigTest` (`2` new property-level and storage-guard tests): `18` test classes, `68` tests run, `67` passed, `0` failed, `0` errors, `1` skipped (`FileStorageServiceTest` conditional Windows symlink test), Surefire duration `151.329s`, Maven total `3 minutes 3 seconds`, `BUILD SUCCESS`
  - **Remaining Phase 12 Roadmap & Blockers:** `Phase 12C` (hosting selection & fresh DB setup), `Phase 12D` (live deployment with TLS/HTTPS & trusted proxy `AUD-01`, active reverse-proxy rate limiting `AUD-03`, persistent `UPLOAD_DIR` & backups `AUD-06`), `Phase 12E` (live production smoke testing & final docs), and `AUD-09` (Maven transitive CVE verification — unresolved offline)

- **Phase 12B (Production Build & Packaging — Completed Locally; Phases 12C, 12D, and 12E Pending):**
  - Implemented `SpaForwardController` (forwarding valid React Router `GET` routes to `/index.html`), updated `SecurityConfig` to permit only static frontend assets and SPA `GET` routes, added `NoResourceFoundException` JSON `404` handling in `GlobalExceptionHandler`, and added `build-prod.ps1` to package `frontend/dist` inside `backend/target/classes/static`
  - Built and inspected executable `backend/target/backend-0.0.1-SNAPSHOT.jar` (`58,191,651` bytes, SHA-256 `D7DC3EC2EB94841A9D0C023464BF5448CCAF1AFC4BFEF86B1D36EC509F7429CB`): confirmed React assets, `application-prod.properties`, and DB scripts are present while `spring-boot-devtools` (`AUD-05` resolved), test classes, `.env`, `uploads/`, and `node_modules/` are absent
  - Executed backend regression suite (`.\mvnw.cmd clean test` with `SpaRoutingSecurityTest`): `19` test classes, `70` tests run, `69` passed, `0` failed, `0` errors, `1` skipped (`FileStorageServiceTest` conditional Windows symlink test), Surefire `275.848s`, Maven test `5m 10s`, packaging `14.025s`, `BUILD SUCCESS`
  - Verified isolated `prod` profile (`infraresolve_prod_verify` on `127.0.0.1:8085`): missing `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`/`UPLOAD_DIR` failed startup; full startup succeeded in `12.36s` with SPA `200`, missing asset `404`, protected API `401`, no-CSRF `403`, and `Secure; HttpOnly; SameSite=Lax` cookie attributes; temporary DB and upload dir cleaned up afterward
  - Added [docs/production-build.md](docs/production-build.md); `AUD-09` (Maven CVE scan) deferred to Phase 12C.1; `Phase 12C`, `Phase 12D`, and `Phase 12E` remain pending

- **Phase 12C.1 & 12C.1B (Backend Dependency Vulnerability Audit & Remediation — Completed Locally; Hosting Selection & Deployment Pending):**
  - Executed Google OSV-Scanner `v2.8.1` (SHA-256 verified) against the full `71`-component CycloneDX production SBOM (`compile` + `runtime` scopes) and verified `spring-boot-jarmode-tools:3.5.16` (`0` vulnerabilities); initial scan identified `11` affected packages (`31` occurrences / `30` unique advisories)
  - Applied minimal Spring Boot `3.5.16`-compatible overrides in `backend/pom.xml` (`postgresql.version=42.7.12`, `jackson-bom.version=2.21.7`, `tomcat.version=10.1.62`, `log4j2.version=2.25.5`), reducing unique advisories by `70%` (`30` → `9`) and package-level occurrences from `31` → `10` (`0` newly introduced findings)
  - Re-ran full regression (`19` test classes, `70` tests, `69` passed, `0` failed, `1` skipped Windows symlink test), rebuilt `backend/target/backend-0.0.1-SNAPSHOT.jar` (`58,326,702` bytes, SHA-256 `3CC880792AE726664421B88A8F6287BDC531C72C992C145D6D27F1099EAA07CC`), and verified isolated `prod` startup (`127.0.0.1:8085`, `13.07s`)
  - Documented applicability triage for the `9` remaining unique Spring `6.x` advisories in [docs/dependency-security-audit.md](docs/dependency-security-audit.md) (affected upstream classes are not used in InfraResolve execution paths; open-source patches require a future Spring Boot `4.x` upgrade); `AUD-09` remains partially remediated / open for Spring `6.x` baseline acceptance

---

## Documentation

- [docs/database-design.md](docs/database-design.md) — Schema, ER diagram, constraints, and seed data
- [docs/authentication-design.md](docs/authentication-design.md) — Session auth, CSRF, BCrypt, and Postman auth sequence
- [docs/complaint-management-design.md](docs/complaint-management-design.md) — Complaint APIs, photo validation, rollback cleanup
- [docs/department-assignment-design.md](docs/department-assignment-design.md) — Automatic assignment, acknowledgment, expected resolution, concurrency locking
- [docs/same-issue-voting-design.md](docs/same-issue-voting-design.md) — Discovery, Same Issue voting, privacy rules, and vote-based sorting
- [docs/complaint-resolution-design.md](docs/complaint-resolution-design.md) — Complaint resolution, after-photo storage, and post-resolution behavior
- [docs/automatic-escalation-design.md](docs/automatic-escalation-design.md) — 48-hour escalation rules, Spring Scheduler, locking, and admin tracking
- [docs/reporter-verification-design.md](docs/reporter-verification-design.md) — Confirmation, reopening, multiple repair attempts, and historical photo access
- [docs/production-configuration.md](docs/production-configuration.md) — Production environment variables, DB initialization, HTTPS/proxy rate limiting, and storage backup guide
- [docs/production-build.md](docs/production-build.md) — Reproducible frontend+backend JAR packaging, SPA routing, and isolated smoke test results

---

## Environment Variables & Running Locally

Set PostgreSQL credentials securely in PowerShell:

```powershell
$env:DB_USERNAME = "postgres"
$cred = Get-Credential -UserName $env:DB_USERNAME -Message "Enter PostgreSQL password"
$env:DB_PASSWORD = $cred.GetNetworkCredential().Password
# Optional scheduler overrides (defaults: enabled=true, interval-ms=300000)
# $env:ESCALATION_ENABLED = "true"
# $env:ESCALATION_INTERVAL_MS = "300000"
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
