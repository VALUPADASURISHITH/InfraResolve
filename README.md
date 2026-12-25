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

InfraResolve aims to provide a structured, transparent workflow from issue reporting to verified resolution.

---

## Current Development Phase & Implementation Status

**Current Phase:** Phase 1 — Project Initialization

### Implemented (Phase 1)
- Monorepo folder structure (`backend/` and `frontend/`)
- Spring Boot 3.5.16 backend initialized with Java 25 and Maven Wrapper (`mvnw` / `mvnw.cmd`)
- PostgreSQL 18 datasource configuration via environment variables
- Health check REST endpoint (`GET /api/health`)
- Automated `MockMvc` controller test (`HealthControllerTest`) and Spring context test (`InfraResolveApplicationTests`)
- React 19 + Vite (JavaScript) frontend with a landing page and **Check Backend Connection** button
- Vite development proxy forwarding `/api/*` requests to `http://localhost:8080`

### Planned (Future Phases — Not Yet Implemented)
1. Student/staff, department official, and admin roles (authentication & authorization)
2. Complaint reporting with location, category, and photo upload
3. "Same Issue" voting to reduce duplicate complaints
4. Automatic department assignment based on category
5. Expected resolution date tracking
6. Automatic escalation after 48 hours without response
7. Resolution proof through after-photo upload
8. Reporter confirmation or complaint reopening
9. Complete complaint status history

---

## Technology Stack

- **Backend:** Java 25.0.1 LTS, Spring Boot 3.5.16 (Spring Web, Spring Data JPA, Validation, DevTools)
- **Build Tool:** Maven Wrapper (`mvnw.cmd` / `mvnw`, Apache Maven 3.10.2)
- **Database:** PostgreSQL 18
- **Frontend:** React 19 (JavaScript), Vite 8, CSS, Fetch API
- **Version Control:** Git & GitHub

---

## Layered Monolithic Architecture

The backend follows a clean layered monolithic architecture under `com.infraresolve`:

- `controller` — Handles HTTP requests and returns JSON responses
- `service` — Business logic (planned for upcoming phases)
- `repository` — Database access via Spring Data JPA (planned for upcoming phases)
- `entity` — JPA entities mapped to PostgreSQL tables (planned for upcoming phases)
- `dto` — Request/response data transfer objects (planned for upcoming phases)
- `config` — Application configuration (planned for upcoming phases)
- `exception` — Centralized exception handling (planned for upcoming phases)

---

## Project Folder Structure

```text
InfraResolve/
├── backend/
│   ├── .mvn/wrapper/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/infraresolve/
│   │   │   │   ├── config/
│   │   │   │   ├── controller/
│   │   │   │   │   └── HealthController.java
│   │   │   │   ├── dto/
│   │   │   │   ├── entity/
│   │   │   │   ├── exception/
│   │   │   │   ├── repository/
│   │   │   │   ├── service/
│   │   │   │   └── InfraResolveApplication.java
│   │   │   └── resources/
│   │   │       └── application.properties
│   │   └── test/
│   │       └── java/com/infraresolve/
│   │           ├── controller/
│   │           │   └── HealthControllerTest.java
│   │           └── InfraResolveApplicationTests.java
│   ├── mvnw
│   ├── mvnw.cmd
│   └── pom.xml
├── frontend/
│   ├── src/
│   │   ├── App.css
│   │   ├── App.jsx
│   │   ├── index.css
│   │   └── main.jsx
│   ├── index.html
│   ├── package.json
│   ├── package-lock.json
│   └── vite.config.js
├── .gitignore
└── README.md
```

---

## Prerequisites

- **Java JDK 25** (`JAVA_HOME` set to JDK 25 directory)
- **Node.js 24+** and **npm 11+**
- **PostgreSQL 18** (running on `localhost:5432`)
- **Git**

*(Global Maven installation is not required; use the included Maven Wrapper.)*

---

## PostgreSQL Database Setup

1. Ensure the `postgresql-x64-18` service is running on `localhost:5432`.
2. Create the database if it does not already exist:
   ```sql
   CREATE DATABASE infraresolve;
   ```
3. Do not create tables manually; schema management will be introduced in later phases.

---

## Environment Variable Configuration

Database credentials are never hardcoded in `application.properties`. Set these environment variables in your terminal before running or testing the backend:

In Windows PowerShell (prompting securely without echoing your password):

```powershell
$env:DB_USERNAME = "postgres"
$cred = Get-Credential -UserName $env:DB_USERNAME -Message "Enter PostgreSQL password"
$env:DB_PASSWORD = $cred.GetNetworkCredential().Password
```

---

## Running the Backend (Windows)

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

The backend starts on `http://localhost:8080`.

To run backend tests:

```powershell
cd backend
.\mvnw.cmd test
```

---

## Running the Frontend

```powershell
cd frontend
npm install
npm run dev
```

The frontend starts on `http://localhost:5173`. In local development, Vite proxies `/api/*` requests to `http://localhost:8080`.

---

## Testing the Health REST API

With the backend running on port `8080`:

- **Browser / curl / PowerShell:**
  ```powershell
  Invoke-RestMethod http://localhost:8080/api/health
  ```
- **Expected HTTP Status:** `200 OK`
- **Expected JSON Response:**
  ```json
  {
    "status": "UP",
    "message": "InfraResolve backend is running"
  }
  ```

*(Note: `/api/health` verifies backend availability; it is not a full database health monitoring endpoint.)*

---

## Importing into Spring Tool Suite (STS)

1. Open **Spring Tool Suite (STS)**.
2. Go to **File → Import → Maven → Existing Maven Projects**.
3. Browse to `InfraResolve/backend` and select it.
4. Confirm `pom.xml` is checked and click **Finish**.
5. Ensure STS uses **JDK 25** (`Window → Preferences → Java → Installed JREs`).
6. Set `DB_USERNAME` and `DB_PASSWORD` in the Run Configuration's **Environment** tab before launching `InfraResolveApplication`.
