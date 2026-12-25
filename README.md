# InfraResolve

**Infrastructure Issue Tracking and Resolution System**

InfraResolve is a role-based infrastructure issue tracking and resolution platform designed for colleges and organizations.

---

## Real-World Problem Being Solved

In campuses and large organizations, infrastructure problems (such as broken classroom projectors, water leaks, electrical faults, or network outages) are often reported informally through emails, messages, or paper registers. This leads to:

- Duplicate complaints for the same issue
- Lack of visibility into which department is responsible
- Delayed responses with no automatic escalation
- No photographic proof of resolution or reporter confirmation

InfraResolve provides a structured, transparent workflow from issue reporting to verified resolution.

---

## Current Development Phase & Implementation Status

**Current Phase:** Phase 2 — Database Design and Persistence Layer

### Implemented (Phase 1 & Phase 2)
- Monorepo folder structure (`backend/`, `frontend/`, `docs/`)
- Spring Boot 3.5.16 backend with Java 25 and Maven Wrapper (`mvnw` / `mvnw.cmd`)
- Health check REST endpoint (`GET /api/health`) and `MockMvc` test
- React 19 + Vite 8 frontend with landing page, connection check button, and Vite `/api` proxy
- PostgreSQL 18 schema (`backend/src/main/resources/db/schema.sql`) with 6 core tables, constraints, and indexes
- Idempotent reference data seed (`backend/src/main/resources/db/seed.sql`) for 5 departments and 10 categories
- Java enums (`Role`, `ComplaintStatus`, `ComplaintPriority`, `ComplaintAction`)
- JPA entities (`Department`, `User`, `Category`, `Complaint`, `ComplaintVote`, `ComplaintHistory`)
- Spring Data JPA repositories with derived query methods
- Hibernate schema validation (`spring.jpa.hibernate.ddl-auto=validate`)
- Isolated PostgreSQL persistence integration tests (`infraresolve_test`)

### Planned (Future Phases — Not Yet Implemented)
1. Student/staff, department official, and admin authentication & authorization (Spring Security / JWT)
2. Complaint reporting REST APIs with photo upload
3. "Same Issue" voting business rules
4. Automatic department assignment based on category
5. Expected resolution date management
6. Automatic escalation scheduler after 48 hours without response
7. Resolution proof (after-photo) & reporter confirmation/reopening
8. Complete complaint history APIs & frontend dashboards

---

## Database Architecture & Tables

InfraResolve uses six core PostgreSQL tables (see [docs/database-design.md](docs/database-design.md) for full details and ER diagram):

| Table | Purpose | Key Relationships |
|---|---|---|
| `departments` | Responsible maintenance/support departments | Referenced by `users`, `categories`, `complaints` |
| `users` | Students, staff, department officials, admins | Optional FK `department_id -> departments.id` (required for `DEPARTMENT_OFFICIAL`) |
| `categories` | Issue categories mapped to default departments | Required FK `department_id -> departments.id` |
| `complaints` | Reported issues, status, priority, photo paths, timestamps | FKs to `users.id` (`reporter_id`), `categories.id`, `departments.id` |
| `complaint_votes` | "Same Issue" duplicate-prevention votes | FKs to `complaints.id`, `users.id`; unique `(complaint_id, user_id)` |
| `complaint_history` | Append-only timeline of complaint actions | FKs to `complaints.id`, nullable `users.id` (`actor_id` is `NULL` for system actions) |

### Enums (`com.infraresolve.enums`)
- **`Role`**: `STUDENT`, `STAFF`, `DEPARTMENT_OFFICIAL`, `ADMIN`
- **`ComplaintStatus`**: `REPORTED`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`, `REOPENED`
- **`ComplaintPriority`**: `LOW`, `MEDIUM`, `HIGH`
- **`ComplaintAction`**: `REPORTED`, `ASSIGNED`, `ACKNOWLEDGED`, `STATUS_CHANGED`, `EXPECTED_DATE_UPDATED`, `PRIORITY_CHANGED`, `ESCALATED`, `RESOLVED`, `CLOSED`, `REOPENED`

---

## Technology Stack

- **Backend:** Java 25.0.1 LTS, Spring Boot 3.5.16 (Spring Web, Spring Data JPA, Hibernate ORM, Validation, DevTools)
- **Build Tool:** Maven Wrapper (`mvnw.cmd` / `mvnw`, Apache Maven 3.10.2)
- **Database:** PostgreSQL 18
- **Frontend:** React 19 (JavaScript), Vite 8, CSS, Fetch API
- **Version Control:** Git & GitHub

---

## Prerequisites

- **Java JDK 25** (`JAVA_HOME` set to JDK 25 directory)
- **Node.js 24+** and **npm 11+**
- **PostgreSQL 18** (running on `localhost:5432`)
- **Git**

---

## PostgreSQL Setup (Schema, Seed & Test Database)

1. Ensure the `postgresql-x64-18` service is running on `localhost:5432`.
2. Create the development and test databases (if not already present):
   ```sql
   CREATE DATABASE infraresolve;
   CREATE DATABASE infraresolve_test;
   ```
3. Apply the schema once to **both** databases (`infraresolve` and `infraresolve_test`) using **pgAdmin 4** (Query Tool) or `psql`:
   ```powershell
   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -h localhost -p 5432 -U postgres -d infraresolve -f backend/src/main/resources/db/schema.sql
   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -h localhost -p 5432 -U postgres -d infraresolve_test -f backend/src/main/resources/db/schema.sql
   ```
4. Load initial reference data (`5` departments, `10` categories) into `infraresolve` (and optionally `infraresolve_test`):
   ```powershell
   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -h localhost -p 5432 -U postgres -d infraresolve -f backend/src/main/resources/db/seed.sql
   ```

---

## Environment Variable Configuration

Database credentials are never hardcoded. Set them securely in Windows PowerShell before running or testing the backend:

```powershell
$env:DB_USERNAME = "postgres"
$cred = Get-Credential -UserName $env:DB_USERNAME -Message "Enter PostgreSQL password"
$env:DB_PASSWORD = $cred.GetNetworkCredential().Password
```

---

## Running & Testing the Backend (Windows)

```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The backend runs on `http://localhost:8080` and validates entity mappings against PostgreSQL on startup (`spring.jpa.hibernate.ddl-auto=validate`).

---

## Running the Frontend

```powershell
cd frontend
npm install
npm run dev
```

The frontend runs on `http://localhost:5173` and proxies `/api/*` requests to `http://localhost:8080` during local development.

---

## Testing the Health REST API

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Expected response (`200 OK`):
```json
{
  "status": "UP",
  "message": "InfraResolve backend is running"
}
```
